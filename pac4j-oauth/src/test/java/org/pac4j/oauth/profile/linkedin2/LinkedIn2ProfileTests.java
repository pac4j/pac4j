package org.pac4j.oauth.profile.linkedin2;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.util.serializer.JsonSerializer;
import org.pac4j.oauth.profile.JsonHelper;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests LinkedIn profile projections and persistence.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class LinkedIn2ProfileTests {

    private static final String PROFILE = """
        {"id":"42","localizedFirstName":"Sam","localizedLastName":"Lee","profilePicture":{
          "displayImage~":{"elements":[{"identifiers":[{"identifier":"https://example.org/photo"}]}]}}}
        """;
    static final String EMAILS = """
        {"elements":[{"handle~":{"emailAddress":"sam@example.org"}}]}
        """;

    @Test
    void readsPictureAndEmailAfterJsonPersistence() throws Exception {
        val profile = profileWithEmail();
        val serializer = new JsonSerializer(LinkedIn2Profile.class);
        val restored = (LinkedIn2Profile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertAll(() -> assertEquals(URI.create("https://example.org/photo"), restored.getPictureUrl()),
            () -> assertEquals("sam@example.org", restored.getEmail()));
    }

    @Test
    void roundTripsTheDerivedPropertiesWithJackson() throws Exception {
        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(profileWithEmail());
        assertEquals("Sam", mapper.readTree(json).get("localizedFirstName").textValue());
        val restored = mapper.readValue(json, LinkedIn2Profile.class);
        assertEquals("Sam Lee", restored.getDisplayName());
        assertEquals("sam@example.org", restored.getEmail());
        assertEquals(URI.create("https://example.org/photo"), restored.getPictureUrl());
    }

    @Test
    void buildsTheDisplayNameFromTheProjectedFields() {
        val definition = new LinkedIn2ProfileDefinition();
        assertAll(() -> assertNull(definition.extractUserProfile("{\"id\":\"42\"}").getDisplayName()),
            () -> assertEquals("Sam", definition.extractUserProfile("{\"id\":\"42\",\"localizedFirstName\":\"Sam\"}").getDisplayName()),
            () -> assertEquals("Lee", definition.extractUserProfile("{\"id\":\"42\",\"localizedLastName\":\"Lee\"}").getDisplayName()));
    }

    @Test
    void readsOptionalEmailAndPictureArrays() throws Exception {
        val profile = new LinkedIn2ProfileDefinition().extractUserProfile("""
            {"id":"42","profilePicture":{"displayImage~":{}}}
            """);
        val emails = JsonHelper.getMapper().readValue("{}", LinkedIn2ProfileEmails.class);
        profile.addAttribute(LinkedIn2ProfileDefinition.PROFILE_EMAILS, emails);
        assertAll(() -> assertNull(profile.getEmail()), () -> assertNull(profile.getPictureUrl()),
            () -> assertNotNull(emails.toString()), () -> assertNotNull(profile.getProfilePicture().toString()));
    }

    private static LinkedIn2Profile profileWithEmail() throws Exception {
        val profile = new LinkedIn2ProfileDefinition().extractUserProfile(PROFILE);
        profile.addAttribute(LinkedIn2ProfileDefinition.PROFILE_EMAILS,
            JsonHelper.getMapper().readValue(EMAILS, LinkedIn2ProfileEmails.class));
        return profile;
    }
}
