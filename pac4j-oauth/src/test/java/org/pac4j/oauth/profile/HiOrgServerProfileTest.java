package org.pac4j.oauth.profile;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.oauth.profile.hiorgserver.HiOrgServerProfile;
import org.pac4j.oauth.profile.hiorgserver.HiOrgServerProfileDefinition;
import org.slf4j.LoggerFactory;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This class tests the {@link HiOrgServerProfile} class.
 *
 * @author Martin Böhmer
 * @since 3.2.0
 */
public class HiOrgServerProfileTest {

    private final HiOrgServerProfileDefinition definition = new HiOrgServerProfileDefinition();

    @Test
    @ResourceLock(Resources.LOCALE)
    void buildsTheSameAccountIdentifierWithATurkishDefaultLocale() {
        val previous = Locale.getDefault();
        val display = Locale.getDefault(Locale.Category.DISPLAY);
        val format = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"));
            val profile = definition.extractUserProfile("""
                {"user_id":42,"username":"IRIS","orga":"NORD"}
                """);
            val typed = HiOrgServerProfile.class.getName() + Pac4jConstants.TYPED_ID_SEPARATOR + "iris@nord";
            assertEquals("iris@nord", profile.getAlternativeId());
            assertEquals(typed, profile.getTypedAlternativeId());
            assertEquals("iris@nord", profile.getAttribute(HiOrgServerProfileDefinition.ALTERNATIVE_ID));
            assertEquals(typed, profile.getAttribute(HiOrgServerProfileDefinition.TYPED_ALTERNATIVE_ID));
        } finally {
            Locale.setDefault(previous);
            Locale.setDefault(Locale.Category.DISPLAY, display);
            Locale.setDefault(Locale.Category.FORMAT, format);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"user_id\":42,\"username\":\"Sam\"}", "{\"user_id\":42,\"orga\":\"Nord\"}"})
    void omitsIncompleteAlternativeIdentifiers(final String body) {
        val profile = definition.extractUserProfile(body);
        assertEquals("42", profile.getId());
        assertAll(() -> assertNull(profile.getAlternativeId()), () -> assertNull(profile.getTypedAlternativeId()),
            () -> assertFalse(profile.containsAttribute(HiOrgServerProfileDefinition.ALTERNATIVE_ID)),
            () -> assertFalse(profile.containsAttribute(HiOrgServerProfileDefinition.TYPED_ALTERNATIVE_ID)));
    }

    @Test
    void defaultsToNonLeaderWhenTheFlagIsAbsent() {
        assertFalse(definition.extractUserProfile("{\"user_id\":42}").isLeader());
    }

    @Test
    void roundTripsComputedFieldsWithJackson() throws Exception {
        val profile = definition.extractUserProfile("""
            {"user_id":42,"username":"Sam","orga":"Nord","organisation":"North Office","gruppe":5,"leitung":true}
            """);
        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(profile);
        assertEquals("sam@nord", mapper.readTree(json).get("alternativeId").textValue());
        val restored = mapper.readValue(json, HiOrgServerProfile.class);
        assertEquals(profile.getRoles(), restored.getRoles());
        assertEquals(5, restored.getRolesAsInteger());
        assertEquals("North Office", restored.getOrganisationName());
        assertEquals("sam@nord", restored.getAlternativeId());
        assertTrue(restored.isLeader());
    }

    @Test
    void avoidsLoggingTheCompleteProviderResponse() {
        val logger = (Logger) LoggerFactory.getLogger(HiOrgServerProfileDefinition.class);
        val previousLevel = logger.getLevel();
        val previousAdditive = logger.isAdditive();
        val events = new ListAppender<ILoggingEvent>();
        events.start();
        logger.addAppender(events);
        logger.setLevel(Level.DEBUG);
        logger.setAdditive(false);
        try {
            val profile = definition.extractUserProfile("""
                {"user_id":42,"extra":"sample-provider-detail"}
                """);
            assertEquals("42", profile.getId());
            assertTrue(events.list.stream().noneMatch(event -> event.getFormattedMessage().contains("sample-provider-detail")));
        } finally {
            logger.detachAppender(events);
            logger.setLevel(previousLevel);
            logger.setAdditive(previousAdditive);
            events.stop();
        }
    }

    @Test
    public void testGetRoles() {
        var rolesAsInt = 1 + 2 + 4 + 8 + 16 + 32 + 64 + 128 + 256 + 512 + 1024;
        var body = "{ \"" + HiOrgServerProfileDefinition.USER_ID + "\": 12345, \""
                + HiOrgServerProfileDefinition.ROLES + "\": " + rolesAsInt + " }";
        val profileDefinition = new HiOrgServerProfileDefinition();
        val profile = profileDefinition.extractUserProfile(body);
        val roles = profile.getRoles();
        assertEquals(rolesAsInt, profile.getRolesAsInteger());
        for (var i = 0; i <= 10; i++) {
            var groupId = (int) Math.pow(2, i);
            var groupIdAsString = String.valueOf(groupId);
            assertTrue(roles.contains(groupIdAsString));
            assertTrue(profile.hasRole(groupId));
        }
    }

}
