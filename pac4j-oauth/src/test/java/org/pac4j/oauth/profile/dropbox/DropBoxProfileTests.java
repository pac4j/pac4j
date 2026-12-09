package org.pac4j.oauth.profile.dropbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.util.serializer.JsonSerializer;

import java.net.URI;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests Dropbox account attributes and their persistence.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class DropBoxProfileTests {

    private static final String ACCOUNT = """
        {"account_id":"dbid:account", "locale":"fr-CA", "country":"US", "email_verified":true,
         "profile_photo_url":"https://example.org/photo", "referral_link":"https://example.org/referral",
         "name":{"given_name":"Camille", "familiar_name":"Camille L.", "surname":"Lavoie", "display_name":"Camille Lavoie"}}
        """;

    @Test
    void extractsAccountAttributes() {
        val profile = new DropBoxProfileDefinition().extractUserProfile(ACCOUNT);
        assertAll(
            () -> assertEquals("Camille", profile.getFirstName()),
            () -> assertEquals("Lavoie", profile.getFamilyName()),
            () -> assertEquals("Camille Lavoie", profile.getDisplayName()),
            () -> assertEquals(Locale.CANADA_FRENCH, profile.getLocale()),
            () -> assertEquals(URI.create("https://example.org/photo"), profile.getPictureUrl())
        );
    }

    @Test
    void keepsTypedAttributesAfterJsonPersistence() {
        val profile = new DropBoxProfileDefinition().extractUserProfile(ACCOUNT);
        val serializer = new JsonSerializer(DropBoxProfile.class);
        val restored = (DropBoxProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertAll(
            () -> assertEquals(Locale.CANADA_FRENCH, restored.getLocale()),
            () -> assertEquals(URI.create("https://example.org/photo"), restored.getPictureUrl()),
            () -> assertEquals(URI.create("https://example.org/referral"), restored.getProfileUrl())
        );
    }

    @Test
    void keepsFallbacksForOlderProfiles() {
        val profile = new DropBoxProfileDefinition().extractUserProfile("""
            {"account_id":"dbid:account","country":"FR","name":{"familiar_name":"Camille"}}
            """);
        val serializer = new JsonSerializer(DropBoxProfile.class);
        val restored = (DropBoxProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertEquals(Locale.FRENCH, restored.getLocale());
        assertEquals("Camille", restored.getFirstName());
        assertNull(restored.getPictureUrl());
    }

    @Test
    void roundTripsEmailVerificationWithJackson() throws Exception {
        val profile = new DropBoxProfileDefinition().extractUserProfile(ACCOUNT);
        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(profile);
        assertTrue(mapper.readTree(json).get("emailVerified").booleanValue());
        assertTrue(mapper.readValue(json, DropBoxProfile.class).getEmailVerified());
    }
}
