package org.pac4j.ldap.profile.service;

import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.ldaptive.ConnectionFactory;
import org.ldaptive.LdapException;
import org.ldaptive.ResultCode;
import org.ldaptive.auth.Authenticator;
import org.pac4j.core.credentials.UsernamePasswordCredentials;
import org.pac4j.core.exception.BadCredentialsException;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.profile.service.AbstractProfileService;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.core.util.serializer.JsonSerializer;
import org.pac4j.ldap.profile.LdapProfile;
import org.pac4j.test.util.TestsConstants;
import org.pac4j.test.util.TestsHelper;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the {@link LdapProfileService}.
 *
 * @author Jerome Leleu
 * @since 1.8.0
 */
public final class LdapProfileServiceTests implements TestsConstants {

    private static final String LDAP_ID = "ldapid";
    private static final String LDAP_LINKED_ID = "ldapLinkedId";
    private static final String LDAP_PASS = "ldapPass";
    private static final String LDAP_PASS2 = "ldapPass2";
    private static final String LDAP_USER = "ldapUser";
    private static final String LDAP_USER2 = "ldapUser2";

    private LdapServer ldapServer;

    private Authenticator authenticator;

    private ConnectionFactory connectionFactory;

    @BeforeEach
    public void setUp() {
        ldapServer = new LdapServer();
        ldapServer.start();
        val client = new LdapClient(ldapServer.getPort());
        authenticator = client.getAuthenticator();
        connectionFactory = client.getConnectionFactory();
    }

    @AfterEach
    public void tearDown() {
        ldapServer.stop();
    }

    @Test
    public void testNullAuthenticator() {
        val ldapProfileService = new LdapProfileService(connectionFactory, null, LdapServer.BASE_PEOPLE_DN);
        TestsHelper.expectException(ldapProfileService::init, TechnicalException.class, "ldapAuthenticator cannot be null");
    }

    @Test
    public void testNullConnectionFactory() {
        val ldapProfileService = new LdapProfileService(null, authenticator, LdapServer.BASE_PEOPLE_DN);
        TestsHelper.expectException(ldapProfileService::init, TechnicalException.class, "connectionFactory cannot be null");
    }

    @Test
    public void testBlankUsersDn() {
        val ldapProfileService = new LdapProfileService(connectionFactory, authenticator, Pac4jConstants.EMPTY_STRING);
        TestsHelper.expectException(ldapProfileService::init, TechnicalException.class, "usersDn cannot be blank");
    }


    @Test
    public void authentFailed() {
        val ldapProfileService = new LdapProfileService(connectionFactory, authenticator, LdapServer.BASE_PEOPLE_DN);
        val credentials = new UsernamePasswordCredentials(BAD_USERNAME, PASSWORD);
        assertThrows(BadCredentialsException.class, () -> ldapProfileService.validate(null, credentials));
    }

    @Test
    public void rejectsBlankCredentials() {
        val ldapProfileService = new LdapProfileService(connectionFactory, authenticator, LdapServer.BASE_PEOPLE_DN);
        for (val blank : new String[] {null, Pac4jConstants.EMPTY_STRING}) {
            assertThrows(BadCredentialsException.class,
                () -> ldapProfileService.validate(null, new UsernamePasswordCredentials(blank, PASSWORD)));
            assertThrows(BadCredentialsException.class,
                () -> ldapProfileService.validate(null, new UsernamePasswordCredentials(GOOD_USERNAME, blank)));
        }
    }

    @Test
    public void testLegacyEntryWithoutSerializedProfile() {
        val service = new LdapProfileService(connectionFactory, authenticator, LdapServer.BASE_PEOPLE_DN);
        val credentials = new UsernamePasswordCredentials(GOOD_USERNAME, PASSWORD);
        TestsHelper.expectException(() -> service.validate(null, credentials), TechnicalException.class,
            "Missing serializedprofile. Migrate legacy profiles before upgrading to v7.");
    }

    @Test
    public void testEntryIdEscapesDnSpecialCharacters() {
        val ldapProfileService = new LdapProfileService(connectionFactory, authenticator, LdapServer.BASE_PEOPLE_DN);
        ldapProfileService.setIdAttribute(LdapServer.CN);

        val entryId = ldapProfileService.getEntryId(Map.of(LdapServer.CN, "admin,ou=system"));
        assertEquals("cn=admin\\,ou\\=system," + LdapServer.BASE_PEOPLE_DN, entryId);
        assertFalse(entryId.contains("cn=admin,ou=system,"));
    }

    @Test
    public void testDeleteByIdEscapesDnSpecialCharacters() {
        val ldapProfileService = new LdapProfileService(connectionFactory, authenticator, LdapServer.BASE_DN);
        ldapProfileService.setIdAttribute(LdapServer.CN);
        try {
            ldapProfileService.removeById(GOOD_USERNAME + ",ou=people");
            fail("A TechnicalException should have been thrown");
        } catch (final TechnicalException e) {
            assertNotNull(e.getMessage());
            assertTrue(e.getMessage().contains("NO_SUCH_OBJECT") || e.getMessage().contains("No Such Object"));
            assertNotNull(e.getCause());
        }
    }

    @Test
    public void testReadTreatsMalformedFilterPayloadAsLiteral() {
        val ldapProfileService = new LdapProfileService(connectionFactory, authenticator, LdapServer.BASE_PEOPLE_DN);
        ldapProfileService.setIdAttribute(LdapServer.CN);
        val results = assertDoesNotThrow(() -> getData(ldapProfileService, "*)(cn=*))(|(cn=*"));
        assertEquals(0, results.size());
    }

    @Test
    public void testReadEscapesWildcardFilterPayload() {
        val ldapProfileService = new LdapProfileService(connectionFactory, authenticator, LdapServer.BASE_PEOPLE_DN);
        ldapProfileService.setIdAttribute(LdapServer.CN);

        val results = getData(ldapProfileService, "*");
        assertEquals(0, results.size());
    }

    @Test
    public void testCreateUpdateFindDelete() {
        val profile = new LdapProfile();
        profile.setId(LDAP_ID);
        profile.setLinkedId(LDAP_LINKED_ID);
        profile.addAttribute(USERNAME, LDAP_USER);
        val ldapProfileService = new LdapProfileService(connectionFactory, authenticator, LdapServer.BASE_PEOPLE_DN);
        ldapProfileService.setIdAttribute(LdapServer.CN);
        ldapProfileService.setUsernameAttribute(LdapServer.SN);
        ldapProfileService.setPasswordAttribute("userPassword");
        // create
        ldapProfileService.create(profile, LDAP_PASS);
        // check credentials
        val credentials = new UsernamePasswordCredentials(LDAP_ID, LDAP_PASS);
        ldapProfileService.validate(null, credentials);
        val profile1 = credentials.getUserProfile();
        assertNotNull(profile1);
        // check data
        val results = getData(ldapProfileService, LDAP_ID);
        assertEquals(1, results.size());
        val result = results.get(0);
        assertEquals(4, result.size());
        assertEquals(LDAP_ID, result.get(LdapServer.CN));
        assertEquals(LDAP_LINKED_ID, result.get(AbstractProfileService.LINKEDID));
        assertNotNull(result.get(AbstractProfileService.SERIALIZED_PROFILE));
        assertEquals(LDAP_USER, result.get(LdapServer.SN));
        // findById
        val profile2 = ldapProfileService.findById(LDAP_ID);
        assertEquals(LDAP_ID, profile2.getId());
        assertEquals(LDAP_LINKED_ID, profile2.getLinkedId());
        assertEquals(LDAP_USER, profile2.getUsername());
        assertEquals(1, profile2.getAttributes().size());
        // update
        profile.addAttribute(USERNAME, LDAP_USER2);
        ldapProfileService.update(profile, LDAP_PASS2);
        val results2 = getData(ldapProfileService, LDAP_ID);
        assertEquals(1, results2.size());
        val result2 = results2.get(0);
        assertEquals(4, result2.size());
        assertEquals(LDAP_ID, result2.get(LdapServer.CN));
        assertEquals(LDAP_LINKED_ID, result2.get(AbstractProfileService.LINKEDID));
        assertNotNull(result2.get(AbstractProfileService.SERIALIZED_PROFILE));
        assertEquals(LDAP_USER2, result2.get(LdapServer.SN));
        // check credentials
        val credentials2 = new UsernamePasswordCredentials(LDAP_ID, LDAP_PASS2);
        ldapProfileService.validate(null, credentials2);
        val profile3 = credentials2.getUserProfile();
        assertEquals(LDAP_USER2, profile3.getUsername());
        // remove
        ldapProfileService.remove(profile);
        val results3 = getData(ldapProfileService, LDAP_ID);
        assertEquals(0, results3.size());
    }

    @Test
    void testReadsMixedCaseLdapAttributes() {
        val service = new LdapProfileService(connectionFactory, authenticator, LdapServer.BASE_PEOPLE_DN);
        service.setIdAttribute("CN");
        val attributes = new HashMap<String, Object>();
        attributes.put("CN", LDAP_ID);
        attributes.put("linkedId", LDAP_LINKED_ID);
        attributes.put("serializedProfile", new JsonSerializer(LdapProfile.class).serializeToString(new LdapProfile()));
        service.insert(attributes);

        service.setIdAttribute("cn");
        val profile = service.findById(LDAP_ID);
        assertEquals(LDAP_ID, profile.getId());
        assertEquals(LDAP_LINKED_ID, profile.getLinkedId());
    }

    @Test
    void testKeepsConfiguredSerializer() {
        val service = new LdapProfileService(connectionFactory, authenticator, LdapServer.BASE_PEOPLE_DN);
        val serializer = new JsonSerializer(LdapProfile.class);
        service.setSerializer(serializer);
        service.init();
        assertSame(serializer, service.getSerializer());
        service.reinit();
        assertSame(serializer, service.getSerializer());
    }

    @Test
    void testDistinguishesMissingProfileFromMissingSearchBase() {
        val service = new LdapProfileService(connectionFactory, authenticator, LdapServer.BASE_PEOPLE_DN);
        assertNull(service.findById(LDAP_ID));

        service.setUsersDn("ou=archive," + LdapServer.BASE_DN);
        val error = assertThrows(TechnicalException.class, () -> service.findById(LDAP_ID));
        val cause = assertInstanceOf(LdapException.class, error.getCause());
        assertEquals(ResultCode.NO_SUCH_OBJECT, cause.getResultCode());
    }

    @Test
    void testUpdatesProfileWhenSchemaDoesNotDefineLinkedId() {
        ldapServer.setUndefinedAttribute(AbstractProfileService.LINKEDID);
        val service = new LdapProfileService(connectionFactory, authenticator, LdapServer.BASE_PEOPLE_DN);
        service.setIdAttribute(LdapServer.CN);
        service.setUsernameAttribute(LdapServer.SN);
        val profile = new LdapProfile();
        profile.setId(GOOD_USERNAME);
        profile.addAttribute(USERNAME, LDAP_USER2);

        service.update(profile, null);
        assertEquals(LDAP_USER2, service.findById(GOOD_USERNAME).getUsername());

        profile.setLinkedId(LDAP_LINKED_ID);
        val error = assertThrows(TechnicalException.class, () -> service.update(profile, null));
        assertEquals(ResultCode.UNDEFINED_ATTRIBUTE_TYPE, assertInstanceOf(LdapException.class, error.getCause()).getResultCode());
    }

    @Test
    void testClearsLinkedIdWithoutChangingPassword() {
        val service = new LdapProfileService(connectionFactory, authenticator, LdapServer.BASE_PEOPLE_DN);
        service.setIdAttribute(LdapServer.CN);
        service.setUsernameAttribute(LdapServer.SN);
        service.setPasswordAttribute("userPassword");
        val profile = new LdapProfile();
        profile.setId(LDAP_ID);
        profile.setLinkedId(LDAP_LINKED_ID);
        profile.addAttribute(USERNAME, LDAP_USER);
        service.create(profile, LDAP_PASS);

        profile.setLinkedId(null);
        service.update(profile, null);
        assertNull(service.findById(LDAP_ID).getLinkedId());
        assertNull(service.findByLinkedId(LDAP_LINKED_ID));
        service.update(profile, null);
        assertTrue(service.validate(null, new UsernamePasswordCredentials(LDAP_ID, LDAP_PASS)).isPresent());
    }

    private List<Map<String, Object>> getData(final LdapProfileService ldapProfileService, final String id) {
        return ldapProfileService.read(Arrays.asList(LdapServer.CN, LdapServer.SN, "id", "username", "linkedid", "password",
            "serializedprofile"), LdapServer.CN, id);
    }
}
