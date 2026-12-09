package org.pac4j.oauth.profile.facebook;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.Gender;
import org.pac4j.core.util.serializer.JsonSerializer;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests Facebook account data extraction and JSON persistence.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class FacebookProfileTests {

    private static final String ACCOUNT = """
        {"id":"account","locale":"fr_CA","gender":"female","birthday":"03/10/1979","updated_time":"2023-02-01T10:00:00+0000",
         "relationship_status":"Married","link":"https://example.org/account","picture":{"data":{"url":"https://example.org/photo"}},
         "location":{"name":"Montréal"},"friends":{"data":[{"name":"Sam"}]}}
        """;
    private final FacebookProfileDefinition definition = new FacebookProfileDefinition();

    @Test
    void readsMusicListensAndAlbumFields() {
        val profile = definition.extractUserProfile("""
            {"id":"account","music.listens":{"data":[{"start_time":"2012-09-25T12:52:07+0000","no_feed_story":true,
             "data":{"song":{"title":"Song"},"musician":{"title":"Musician"},"radio_station":{"title":"Station"}}}]},
             "albums":{"data":[{"can_upload":true,"cover_photo":"cover"}]}}
            """);
        val album = profile.getAlbums().getFirst();
        assertAll(() -> assertTrue(album.getCanUpload()), () -> assertEquals("cover", album.getCoverPhoto()), () -> {
            val listen = profile.getMusicListens().getFirst();
            assertEquals(Instant.parse("2012-09-25T12:52:07Z"), listen.getStartTime().toInstant());
            assertTrue(listen.getNoFeedStory());
            assertEquals("Song", listen.getSong().getTitle());
            assertEquals("Musician", listen.getMusician().getTitle());
            assertEquals("Station", listen.getRadioStation().getTitle());
        });
    }

    @Test
    void retainsTypedAttributesAfterJsonPersistence() {
        val profile = definition.extractUserProfile(ACCOUNT);
        profile.addAttribute("custom", Map.of("colors", List.of("blue")));
        val serializer = new JsonSerializer(FacebookProfile.class);
        val restored = (FacebookProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertAll(
            () -> assertEquals(profile.getBirthday(), restored.getBirthday()),
            () -> assertEquals(profile.getUpdateTime(), restored.getUpdateTime()),
            () -> assertEquals(Locale.CANADA_FRENCH, restored.getLocale()),
            () -> assertEquals(Gender.FEMALE, restored.getGender()),
            () -> assertEquals(FacebookRelationshipStatus.MARRIED, restored.getRelationshipStatus()),
            () -> assertEquals(URI.create("https://example.org/account"), restored.getProfileUrl()),
            () -> assertEquals(URI.create("https://example.org/photo"), restored.getPictureUrl()),
            () -> assertEquals("Montréal", restored.getLocation()),
            () -> assertEquals("Sam", restored.getFriends().getFirst().getName()),
            () -> assertEquals(profile.getAttribute("custom"), restored.getAttribute("custom")));
    }

    @Test
    void roundTripsDerivedPropertiesWithJackson() throws Exception {
        val profile = definition.extractUserProfile(ACCOUNT);
        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(profile);
        assertEquals("MARRIED", mapper.readTree(json).get("relationshipStatus").textValue());
        val restored = mapper.readValue(json, FacebookProfile.class);
        assertEquals(profile.getBirthday(), restored.getBirthday());
        assertEquals(profile.getPictureUrl(), restored.getPictureUrl());
        assertEquals("Sam", restored.getFriends().getFirst().getName());
    }

    @Test
    void pictureWithoutAUrlHasNoPictureUrl() {
        val profile = definition.extractUserProfile("""
            {"id":"account","picture":{"data":{"is_silhouette":true}}}
            """);
        assertTrue(profile.getPicture().getSilhouette());
        assertNull(profile.getPictureUrl());
    }
}
