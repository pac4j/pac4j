package org.pac4j.oauth.profile.github;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.util.serializer.JsonSerializer;

import java.net.URI;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests persistence of attributes extracted from GitHub accounts.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class GitHubProfileTests {

    private static final String ACCOUNT = """
        {"id":42,"login":"sam","company":"Example","avatar_url":"https://example.org/avatar","html_url":"https://example.org/sam",
         "created_at":"2020-03-01T10:00:00Z","updated_at":"2024-06-02T18:45:00Z",
         "plan":{"name":"team","space":1000,"collaborators":2,"private_repos":10}}
        """;

    @Test
    void restoresTypedAttributesFromJson() {
        val profile = new GitHubProfileDefinition().extractUserProfile(ACCOUNT);
        val serializer = new JsonSerializer(GitHubProfile.class);
        val restored = (GitHubProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertAll(
            () -> assertEquals(URI.create("https://example.org/avatar"), restored.getPictureUrl()),
            () -> assertEquals(URI.create("https://example.org/sam"), restored.getProfileUrl()),
            () -> assertEquals(Instant.parse("2020-03-01T10:00:00Z"), restored.getCreatedAt().toInstant()),
            () -> assertEquals(Instant.parse("2024-06-02T18:45:00Z"), restored.getUpdatedAt().toInstant()),
            () -> assertEquals("team", restored.getPlan().getName()),
            () -> assertEquals(10, restored.getPlan().getPrivateRepos()));
        assertSame(profile.getAttribute(GitHubProfileDefinition.PLAN), profile.getPlan());
    }

    @Test
    void roundTripsComputedPropertiesWithJackson() throws Exception {
        val profile = new GitHubProfileDefinition().extractUserProfile(ACCOUNT);
        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(profile);
        val root = mapper.readTree(json);
        assertEquals("Example", root.get("company").textValue());
        assertEquals(10, root.get("plan").get("private_repos").intValue());
        val restored = mapper.readValue(json, GitHubProfile.class);
        assertEquals("42", restored.getId());
        assertEquals("sam", restored.getUsername());
        assertEquals("Example", restored.getCompany());
        assertEquals(profile.getPlan().getSpace(), restored.getPlan().getSpace());
    }
}
