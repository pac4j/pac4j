package org.pac4j.oauth.profile.vk;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.scribejava.apis.VkontakteApi;
import com.github.scribejava.core.model.OAuthRequest;
import com.github.scribejava.core.model.Parameter;
import com.github.scribejava.core.model.Verb;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.profile.Gender;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.core.util.serializer.JsonSerializer;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests VK user information requests and profile persistence.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class VkProfileTests {

    private final VkProfileDefinition definition = new VkProfileDefinition();

    @Test
    void requestsTheConfiguredFieldsWithTheApiVersion() {
        val fields = "sex,photo_max";
        val config = new VkConfiguration(fields);
        val params = new OAuthRequest(Verb.GET, definition.getProfileUrl(null, config)).getQueryStringParams();
        assertAll(() -> assertTrue(params.contains(new Parameter("v", VkontakteApi.VERSION))),
            () -> assertTrue(params.contains(new Parameter("fields", fields))),
            () -> assertEquals(VkConfiguration.DEFAULT_SCOPE, config.getScope()));
    }

    @Test
    void readsCurrentAndHistoricalUserIds() {
        assertEquals("42", definition.extractUserProfile("{\"response\":[{\"id\":42}]}").getId());
        assertEquals("43", definition.extractUserProfile("{\"response\":[{\"uid\":43}]}").getId());
    }

    @Test
    void reportsAnUnavailableUserResponse() {
        assertAll(() -> assertThrows(TechnicalException.class, () -> definition.extractUserProfile("""
            {"error":{"error_code":6,"error_msg":"Too many requests per second"}}
            """)),
            () -> assertThrows(TechnicalException.class, () -> definition.extractUserProfile("{\"response\":[]}")));
    }

    @Test
    void exposesOnlyTheAvailableNamesAndPhoto() {
        val firstName = definition.extractUserProfile("""
            {"response":[{"uid":42,"first_name":" Sam "}]}
            """);
        val lastName = definition.extractUserProfile("""
            {"response":[{"uid":42,"last_name":"Lee","photo_max":"https://example.org/photo"}]}
            """);
        val noNames = definition.extractUserProfile("{\"response\":[{\"uid\":42}]}");
        assertAll(() -> assertEquals("Sam", firstName.getDisplayName()), () -> assertEquals("Lee", lastName.getDisplayName()),
            () -> assertNull(noNames.getDisplayName()), () -> assertNull(firstName.getPictureUrl()),
            () -> assertEquals(URI.create("https://example.org/photo"), lastName.getPictureUrl()));
    }

    @Test
    void readsGenderAndBirthDateAfterJsonPersistence() {
        val profile = definition.extractUserProfile("""
            {"response":[{"uid":42,"sex":1,"bdate":"12.03.1992"}]}
            """);
        val serializer = new JsonSerializer(VkProfile.class);
        val restored = (VkProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertNotNull(profile.getBirthDate());
        assertAll(() -> assertEquals(profile.getBirthDate(), restored.getBirthDate()),
            () -> assertEquals(Gender.FEMALE, restored.getGender()),
            () -> assertEquals(Gender.UNSPECIFIED, new VkProfile().getGender()));
    }

    @Test
    void roundTripsTheDerivedPropertiesWithJackson() throws Exception {
        val profile = definition.extractUserProfile("""
            {"response":[{"uid":42,"first_name":"Sam","last_name":"Lee","photo_max":"https://example.org/photo","online":1}]}
            """);
        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(profile);
        assertEquals("Lee", mapper.readTree(json).get("lastName").textValue());
        val restored = mapper.readValue(json, VkProfile.class);
        assertEquals("Sam Lee", restored.getDisplayName());
        assertTrue(restored.isOnline());
        assertNull(restored.getLocale());
        assertNull(restored.getLocation());
        assertEquals(Pac4jConstants.EMPTY_STRING, restored.getEmail());
    }
}
