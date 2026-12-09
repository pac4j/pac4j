package org.pac4j.oauth.profile.figshare;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.val;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests extraction and persistence of Figshare account profiles.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class FigShareProfileTests {

    @Test
    void extractsTheAccountIdByDefaultAndHonorsAnExplicitIdField() {
        val definition = new FigShareProfileDefinition();
        val body = """
            {"id":42,"alternate":"account-42"}
            """;
        assertEquals("42", definition.extractUserProfile(body).getId());
        definition.setProfileId("alternate");
        assertEquals("account-42", definition.extractUserProfile(body).getId());
        definition.setProfileId(null);
        assertNull(definition.extractUserProfile(body).getId());
    }

    @Test
    void roundTripsTheLastNameWithJackson() throws Exception {
        val definition = new FigShareProfileDefinition();
        definition.setProfileId("id");
        val profile = definition.extractUserProfile("""
            {"id":42,"first_name":"Sam","last_name":"Lee"}
            """);
        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(profile);
        assertEquals("Lee", mapper.readTree(json).get("lastName").textValue());

        val restored = mapper.readValue(json, FigShareProfile.class);
        assertEquals("42", restored.getId());
        assertEquals("Sam", restored.getFirstName());
        assertEquals("Lee", restored.getLastName());
        assertEquals("Lee", restored.getFamilyName());
    }
}
