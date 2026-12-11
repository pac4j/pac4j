package org.pac4j.sql.profile.service;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import lombok.val;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.pac4j.core.credentials.UsernamePasswordCredentials;
import org.pac4j.core.exception.AccountNotFoundException;
import org.pac4j.core.exception.BadCredentialsException;
import org.pac4j.core.exception.MultipleAccountsFoundException;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.profile.service.AbstractProfileService;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.core.util.serializer.JsonSerializer;
import org.pac4j.sql.profile.DbProfile;
import org.pac4j.test.util.TestsConstants;
import org.pac4j.test.util.TestsHelper;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the {@link DbProfileService}.
 *
 * @author Jerome Leleu
 * @since 1.8.0
 */
public final class DbProfileServiceTests implements TestsConstants {

    private static final int DB_ID = 100000000;
    private static final String DB_LINKED_ID = "dbLinkedId";
    private static final String DB_PASS = "dbPass";
    private static final String DB_USER = "dbUser";
    private static final String DB_USER2 = "dbUser2";

    private static DataSource ds;

    @BeforeAll
    public static void startDatabase() throws SQLException {
        ds = new DbServer().start();
    }

    @Test
    public void testNullPasswordEncoder() {
        val dbProfileService = new DbProfileService(ds);
        TestsHelper.expectException(() -> dbProfileService.validate(null, null), TechnicalException.class,
            "passwordEncoder cannot be null");
    }

    @Test
    public void testNullDataSource() {
        val dbProfileService = new DbProfileService(null);
        dbProfileService.setPasswordEncoder(DbServer.PASSWORD_ENCODER);
        TestsHelper.expectException(() -> dbProfileService.validate(null, null),
            TechnicalException.class, "dataSource cannot be null");
    }

    private void login(final String username, final String password) {
        val dbProfileService = new DbProfileService(ds, DbServer.PASSWORD_ENCODER);

        val credentials = new UsernamePasswordCredentials(username, password);
        dbProfileService.validate(null, credentials);
    }

    @Test
    public void testLegacyEntryWithoutSerializedProfile() {
        TestsHelper.expectException(() -> login(GOOD_USERNAME, PASSWORD), TechnicalException.class,
            "Missing serializedprofile. Migrate legacy profiles before upgrading to v7.");
    }

    @Test
    public void testMultipleUsername() {
        TestsHelper.expectException(() -> login(MULTIPLE_USERNAME, PASSWORD),
            MultipleAccountsFoundException.class, "Too many accounts found for: misagh");
    }

    @Test
    public void testBadUsername() {
        TestsHelper.expectException(() -> login(BAD_USERNAME, PASSWORD), AccountNotFoundException.class,
            "No account found for: michael");
    }

    @Test
    public void testBadPassword() {
        TestsHelper.expectException(() -> login(GOOD_USERNAME, PASSWORD + "bad"),
            BadCredentialsException.class, "Bad credentials for: jle");
    }

    @Test
    public void testRemoveByIdDoesNotExecuteDeleteStatementInId() throws SQLException {
        val deleteAll = "DELETE FROM deletion_test_users";
        val id = "jerome's account; " + deleteAll;
        try (val connection = ds.getConnection(); val statement = connection.createStatement()) {
            statement.executeUpdate("create table deletion_test_users (id varchar(100) primary key)");
            statement.executeUpdate("insert into deletion_test_users values ('alice'), ('jerome')");

            // Confirm H2 executes a second statement in trusted SQL, then restore both users.
            connection.setAutoCommit(false);
            try (val control = connection.prepareStatement("delete from deletion_test_users where id = ?; " + deleteAll)) {
                control.setString(1, "jerome");
                control.execute();
                assertTrue(remainingUserIds(statement).isEmpty());
            } finally {
                connection.rollback();
                connection.setAutoCommit(true);
            }

            val service = new DbProfileService(ds, DbServer.PASSWORD_ENCODER);
            service.setUsersTable("deletion_test_users");
            service.removeById(id);

            assertEquals(List.of("alice", "jerome"), remainingUserIds(statement));
        }
    }

    private List<String> remainingUserIds(final Statement statement) throws SQLException {
        try (val rows = statement.executeQuery("select id from deletion_test_users order by id")) {
            val ids = new ArrayList<String>();
            while (rows.next()) {
                ids.add(rows.getString(1));
            }
            return ids;
        }
    }

    @Test
    public void testCreateUpdateFindDelete() throws SQLException {
        val profile = new DbProfile();
        profile.setId(Pac4jConstants.EMPTY_STRING + DB_ID);
        profile.setLinkedId(DB_LINKED_ID);
        profile.addAttribute(USERNAME, DB_USER);
        val dbProfileService = new DbProfileService(ds);
        dbProfileService.setPasswordEncoder(DbServer.PASSWORD_ENCODER);
        // create
        dbProfileService.create(profile, DB_PASS);
        // check credentials
        val credentials = new UsernamePasswordCredentials(DB_USER, DB_PASS);
        dbProfileService.validate(null, credentials);
        val profile1 = credentials.getUserProfile();
        assertNotNull(profile1);
        // check data
        assertStoredProfile(DB_USER);
        // findById
        val profile2 = dbProfileService.findById(Pac4jConstants.EMPTY_STRING + DB_ID);
        assertEquals(Pac4jConstants.EMPTY_STRING + DB_ID, profile2.getId());
        assertEquals(DB_LINKED_ID, profile2.getLinkedId());
        assertEquals(DB_USER, profile2.getUsername());
        assertEquals(1, profile2.getAttributes().size());
        // update
        profile.addAttribute(USERNAME, DB_USER2);
        dbProfileService.update(profile, null);
        assertStoredProfile(DB_USER2);
        // remove
        dbProfileService.remove(profile);
        assertNull(dbProfileService.findById(profile.getId()));
    }

    private void assertStoredProfile(final String username) throws SQLException {
        val query = "select linkedid, serializedprofile, password, username from users where id = ?";
        try (val connection = ds.getConnection(); val statement = connection.prepareStatement(query)) {
            statement.setInt(1, DB_ID);
            try (val results = statement.executeQuery()) {
                if (!results.next()) {
                    fail("Missing profile row for ID " + DB_ID);
                }
                assertEquals(DB_LINKED_ID, results.getString(AbstractProfileService.LINKEDID));
                assertNotNull(results.getString(AbstractProfileService.SERIALIZED_PROFILE));
                assertTrue(DbServer.PASSWORD_ENCODER.matches(DB_PASS, results.getString(PASSWORD)));
                assertEquals(username, results.getString(USERNAME));
            }
        }
    }

    @Test
    void keepsConfiguredSerializerWhenCreatingAndReadingProfiles() throws Exception {
        val service = new DbProfileService(ds, DbServer.PASSWORD_ENCODER);
        val serializer = new JsonSerializer(DbProfile.class);
        serializer.getObjectMapper().setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        service.setSerializer(serializer);
        val profile = new DbProfile();
        profile.setId("100000001");
        profile.setLinkedId("custom-format");
        profile.addAttribute(USERNAME, "serializer-user");
        service.create(profile, DB_PASS);
        val query = "select serializedprofile from users where id = ?";
        try (val connection = ds.getConnection(); val select = connection.prepareStatement(query)) {
            select.setString(1, profile.getId());
            try (val rows = select.executeQuery()) {
                if (!rows.next()) {
                    fail("Missing profile row for ID " + profile.getId());
                }
                val stored = serializer.getObjectMapper().readTree(rows.getString(1));
                assertEquals(profile.getLinkedId(), stored.path("linked_id").textValue());
            }
        }
        service.reinit();
        assertSame(serializer, service.getSerializer());
        assertEquals(profile.getUsername(), service.findById(profile.getId()).getUsername());
    }

    @Test
    void readsProfilesStoredInAClob() throws SQLException {
        try (val connection = ds.getConnection(); val statement = connection.createStatement()) {
            statement.executeUpdate("create table clob_accounts (id varchar(100) primary key, username varchar(100), "
                + "password varchar(300), linkedid varchar(100), serializedprofile clob)");
            val service = new DbProfileService(ds, DbServer.PASSWORD_ENCODER);
            service.setUsersTable("clob_accounts");
            val profile = new DbProfile();
            profile.setId("clob-user");
            profile.addAttribute(USERNAME, DB_USER);
            service.create(profile, DB_PASS);
            assertEquals(DB_USER, service.findById(profile.getId()).getUsername());
        }
    }

    @Test
    void authenticatesWithADelimitedPasswordColumn() throws SQLException {
        try (val connection = ds.getConnection(); val statement = connection.createStatement()) {
            statement.executeUpdate("create table quoted_accounts (id varchar(100) primary key, username varchar(100), "
                + "\"Access Key\" varchar(300), linkedid varchar(100), serializedprofile varchar(6000))");
            val service = new DbProfileService(ds, DbServer.PASSWORD_ENCODER);
            service.setUsersTable("quoted_accounts");
            service.setPasswordAttribute("\"Access Key\"");
            val profile = new DbProfile();
            profile.setId("quoted-user");
            profile.addAttribute(USERNAME, DB_USER);
            service.create(profile, DB_PASS);
            val credentials = new UsernamePasswordCredentials(DB_USER, DB_PASS);
            service.validate(null, credentials);
            assertEquals(profile.getId(), credentials.getUserProfile().getId());
            val row = service.read(List.of(service.getPasswordAttribute()), "id", profile.getId()).getFirst();
            assertTrue(row.containsKey("Access Key"));
        }
    }

    @Test
    public void testCustomTableAndColumns() throws SQLException {
        try (val connection = ds.getConnection(); val statement = connection.createStatement()) {
            statement.executeUpdate("create table accounts (userId varchar(100) primary key, "
                + ALT_USER_ATT + " varchar(100), " + ALT_PASS_ATT + " varchar(300), "
                + "linkedid varchar(100), serializedprofile varchar(6000))");
            val service = new DbProfileService(ds, DbServer.PASSWORD_ENCODER);
            service.setUsersTable("accounts");
            service.setIdAttribute("userId");
            service.setUsernameAttribute(ALT_USER_ATT);
            service.setPasswordAttribute(ALT_PASS_ATT);
            val profile = new DbProfile();
            profile.setId("user'1");
            profile.setLinkedId(DB_LINKED_ID);
            profile.addAttribute(USERNAME, DB_USER);
            service.create(profile, DB_PASS);
            profile.addAttribute(USERNAME, "O'Brien");
            service.update(profile, null);

            val credentials = new UsernamePasswordCredentials("O'Brien", DB_PASS);
            service.validate(null, credentials);
            assertEquals(profile.getId(), credentials.getUserProfile().getId());
            assertEquals(profile.getId(), service.findByLinkedId(DB_LINKED_ID).getId());
            service.remove(profile);
            assertNull(service.findById(profile.getId()));
        }
    }
}
