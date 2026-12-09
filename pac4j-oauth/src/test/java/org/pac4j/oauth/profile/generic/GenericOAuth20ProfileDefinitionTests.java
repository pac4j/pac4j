package org.pac4j.oauth.profile.generic;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.converter.Converters;
import org.pac4j.oauth.profile.OAuth20Profile;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests generic OAuth profile creation and JSON attribute mapping.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class GenericOAuth20ProfileDefinitionTests {

    @Test
    void defaultsToIdAndHonorsAnExplicitIdPath() {
        val definition = new GenericOAuth20ProfileDefinition();
        definition.setFirstNodePath("user");
        val body = """
            {"user":{"id":42,"account":{"key":"other"}}}
            """;
        assertEquals("42", definition.extractUserProfile(body).getId());
        definition.setProfileId("account.key");
        assertEquals("other", definition.extractUserProfile(body).getId());
    }

    @Test
    void populatesTheProfileReturnedByTheConfiguredFactory() {
        val definition = new GenericOAuth20ProfileDefinition();
        definition.setProfileId("id");
        val custom = new OAuth20Profile();
        definition.setProfileFactory(parameters -> custom);
        assertSame(custom, definition.extractUserProfile("""
            {"id":"42","email":"sam@example.org"}
            """));
        assertEquals("42", custom.getId());
        assertEquals("sam@example.org", custom.getEmail());
    }

    @Test
    void usesOnlyTheExplicitPathForAMappedAttribute() {
        val definition = new GenericOAuth20ProfileDefinition();
        definition.setProfileId("id");
        definition.profileAttribute("email", "contact.email", Converters.STRING);
        val profile = definition.extractUserProfile("""
            {"id":"42","email":"other@example.org","first_name":"Sam","contact":{}}
            """);
        assertNull(profile.getEmail());
        assertEquals("Sam", profile.getFirstName());
    }

    @Test
    void avoidsMergingValuesFromDifferentPaths() {
        val definition = new GenericOAuth20ProfileDefinition();
        definition.setProfileId("id");
        definition.getSecondaryAttributes().add("interests");
        definition.profileAttribute("interests", "account.interests", value -> List.of(value));
        val profile = definition.extractUserProfile("""
            {"id":"42","interests":"music","account":{"interests":"hiking"}}
            """);
        assertEquals(List.of("hiking"), profile.getAttribute("interests"));
    }
}
