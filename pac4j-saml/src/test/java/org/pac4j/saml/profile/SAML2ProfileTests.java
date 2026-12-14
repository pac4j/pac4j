package org.pac4j.saml.profile;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import lombok.val;
import org.apache.commons.lang3.SerializationUtils;
import org.junit.jupiter.api.Test;
import org.pac4j.core.util.serializer.JsonSerializer;
import org.pac4j.saml.credentials.authenticator.SAML2Authenticator;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the SAML profile's authentication conditions across serialization.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public class SAML2ProfileTests {

    private static final Instant START = Instant.parse("2025-03-01T10:15:30.123456789Z");
    private static final Instant END = Instant.parse("2025-03-01T11:15:30.987654321Z");

    @Test
    public void preservesConditionsWithTheTypedJsonSerializer() {
        val serializer = new JsonSerializer(SAML2Profile.class);
        val restored = (SAML2Profile) serializer.deserializeFromString(serializer.serializeToString(profile()));
        assertRestored(restored);
    }

    @Test
    public void readsAndWritesSnakeCaseAuthenticationAttributes() throws Exception {
        val mapper = new JsonSerializer(SAML2Profile.class).getObjectMapper()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        val json = """
            {
              "class": "org.pac4j.saml.profile.SAML2Profile",
              "authentication_attributes": {"notBefore": "2025-03-01T10:15:30.123456789Z", "rating": 2.5}
            }
            """;
        val restored = mapper.readValue(json, SAML2Profile.class);
        assertEquals(START, restored.getNotBefore());
        assertEquals(2.5, restored.getAuthenticationAttribute("rating"));

        val written = mapper.readTree(mapper.writeValueAsString(restored));
        assertTrue(written.has("authentication_attributes"));
        assertFalse(written.has("authenticationAttributes"));
    }

    @Test
    public void preservesConditionsWithJsonTypeInformation() {
        val profiles = new LinkedHashMap<String, SAML2Profile>();
        profiles.put("saml", profile());
        val serializer = new JsonSerializer();
        val restored = (Map<?, ?>) serializer.deserializeFromString(serializer.serializeToString(profiles));
        assertNotNull(restored);
        assertRestored((SAML2Profile) restored.get("saml"));
    }

    private static SAML2Profile profile() {
        val profile = (SAML2Profile) new SAML2ProfileDefinition().newProfile();
        profile.setNotBefore(START);
        profile.setNotOnOrAfter(END);
        profile.setAuthnContexts(new ArrayList<>(List.of("example-context")));
        profile.addAuthenticationAttribute("rating", 2.5);
        profile.addAuthenticationAttribute("application", new LinkedHashMap<>(Map.of("notBefore", "next visit")));
        return profile;
    }

    private static void assertRestored(final SAML2Profile restored) {
        assertNotNull(restored);
        assertAll(
            () -> assertEquals(START, restored.getNotBefore()),
            () -> assertEquals(END, restored.getNotOnOrAfter()),
            () -> assertEquals(List.of("example-context"), restored.getAuthnContexts()),
            () -> assertEquals(2.5, restored.getAuthenticationAttribute("rating")),
            () -> assertEquals(Map.of("notBefore", "next visit"), restored.getAuthenticationAttribute("application"))
        );
    }

    @Test
    public void readsZonedConditionsFromExistingJavaSessions() {
        val profile = new SAML2Profile();
        profile.addAuthenticationAttribute(SAML2Authenticator.SAML_CONDITION_NOT_BEFORE_ATTRIBUTE,
            ZonedDateTime.ofInstant(START, ZoneOffset.UTC));
        profile.addAuthenticationAttribute(SAML2Authenticator.SAML_CONDITION_NOT_ON_OR_AFTER_ATTRIBUTE,
            ZonedDateTime.ofInstant(END, ZoneOffset.UTC));
        val restored = SerializationUtils.clone(profile);
        assertAll(
            () -> assertEquals(START, restored.getNotBefore()),
            () -> assertEquals(END, restored.getNotOnOrAfter())
        );
    }
}
