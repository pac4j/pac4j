package org.pac4j.oauth.profile.google2;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.profile.Gender;
import org.pac4j.core.util.serializer.JsonSerializer;

import java.net.URI;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests persistence of profiles extracted from Google OAuth user information.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class Google2ProfileTests {

    @ParameterizedTest
    @ValueSource(strings = {"fr-CA", "zh-Hant-TW", "sl-rozaj"})
    void restoresTypedProfileAttributes(final String languageTag) {
        val profile = new Google2ProfileDefinition().extractUserProfile("""
            {"sub":"42","locale":"LANGUAGE","gender":"female","picture":"https://example.org/avatar","profile":"https://example.org/sam"}
            """.replace("LANGUAGE", languageTag));
        val serializer = new JsonSerializer(Google2Profile.class);
        val restored = (Google2Profile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertAll(
            () -> assertEquals(URI.create("https://example.org/avatar"), restored.getPictureUrl()),
            () -> assertEquals(URI.create("https://example.org/sam"), restored.getProfileUrl()),
            () -> assertEquals(Gender.FEMALE, restored.getGender()),
            () -> assertEquals(Locale.forLanguageTag(languageTag), restored.getLocale()));
    }

    @Test
    void preservesAnUnrecognizedLocaleAsAnAttribute() {
        val profile = new Google2ProfileDefinition().extractUserProfile("""
            {"sub":"42","locale":"1_2_3"}
            """);
        assertEquals("1_2_3", profile.getAttribute(Google2ProfileDefinition.LOCALE));
        assertNull(profile.getLocale());
    }

    @Test
    void roundTripsEmailVerificationWithJackson() throws Exception {
        val profile = new Google2ProfileDefinition().extractUserProfile("""
            {"sub":"42","email":"sam@example.org","email_verified":false}
            """);
        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(profile);
        assertFalse(mapper.readTree(json).get("emailVerified").booleanValue());
        val restored = mapper.readValue(json, Google2Profile.class);
        assertEquals("42", restored.getId());
        assertEquals("sam@example.org", restored.getEmail());
        assertEquals(Boolean.FALSE, restored.getEmailVerified());
    }
}
