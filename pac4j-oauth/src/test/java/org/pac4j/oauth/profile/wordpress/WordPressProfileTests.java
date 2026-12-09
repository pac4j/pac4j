package org.pac4j.oauth.profile.wordpress;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.util.serializer.JsonSerializer;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests persistence of WordPress profiles and their metadata links.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class WordPressProfileTests {

    private final WordPressProfile profile = new WordPressProfileDefinition().extractUserProfile("""
        {"ID":42,"primary_blog":123,"avatar_URL":"https://example.org/avatar","profile_URL":"https://example.org/profile",
         "meta":{"links":{"self":"https://example.org/me","help":"https://example.org/help","site":"https://example.org/site"}}}
        """);

    @Test
    void restoresUrisAndMetadataLinksAfterJsonPersistence() {
        val serializer = new JsonSerializer(WordPressProfile.class);
        val restored = (WordPressProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertAll(() -> assertEquals(URI.create("https://example.org/avatar"), restored.getPictureUrl()),
            () -> assertEquals(URI.create("https://example.org/profile"), restored.getProfileUrl()),
            () -> {
                val links = restored.getLinks();
                assertEquals("https://example.org/me", links.getSelf());
                assertEquals("https://example.org/help", links.getHelp());
                assertEquals("https://example.org/site", links.getSite());
            });
    }

    @Test
    void roundTripsDerivedPropertiesWithJackson() throws Exception {
        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(profile);
        val tree = mapper.readTree(json);
        assertEquals(123, tree.get("primaryBlog").intValue());
        assertEquals("https://example.org/me", tree.get("links").get("self").textValue());

        val restored = mapper.readValue(json, WordPressProfile.class);
        assertEquals(profile.getPrimaryBlog(), restored.getPrimaryBlog());
        assertEquals(profile.getLinks().getSelf(), restored.getLinks().getSelf());
    }
}
