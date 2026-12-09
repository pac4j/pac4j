package org.pac4j.oauth.profile.foursquare;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.Gender;
import org.pac4j.core.util.serializer.JsonSerializer;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests Foursquare account extraction and profile persistence.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class FoursquareProfileTests {

    private static final String ACCOUNT = """
        {"response":{"user":{"id":"42","gender":"female","bio":"Cyclist","contact":{"email":"sam@example.org"},
         "photo":{"prefix":"https://example.org/","suffix":"/sam.jpg"},
         "friends":{"count":2,"groups":[{"count":2,"items":[
           {"id":"1","firstName":"Camille","photo":{"prefix":"https://example.org/","suffix":"/camille.jpg"}},
           {"id":"2","firstName":"Robin","photo":"https://example.org/robin.jpg"}]}]}}}}
        """;
    private final FoursquareProfileDefinition definition = new FoursquareProfileDefinition();

    @Test
    void extractsFriendGroupItemsWithBothPhotoFormats() {
        val group = definition.extractUserProfile(ACCOUNT).getFriends().getGroups().getFirst();
        assertEquals(2, group.getCount());
        assertEquals(2, group.getFriends().size());
        assertEquals("Camille", group.getFriends().getFirst().getFirstName());
        assertEquals("https://example.org/original/camille.jpg", group.getFriends().getFirst().getPhoto());
        assertEquals("https://example.org/robin.jpg", group.getFriends().getLast().getPhoto());
    }

    @Test
    void allowsAbsentContactAndPhoto() {
        val profile = definition.extractUserProfile("""
            {"response":{"user":{"id":"42"}}}
            """);
        assertAll(() -> assertNull(profile.getEmail()), () -> assertNull(profile.getPictureUrl()));
    }

    @Test
    void returnsNoPictureUrlForAnIncompletePhoto() {
        val profile = definition.extractUserProfile("""
            {"response":{"user":{"id":"42","photo":{"prefix":"https://example.org/"}}}}
            """);
        assertNull(profile.getPhoto().getPhotoUrl());
        assertNull(profile.getPictureUrl());
    }

    @Test
    void restoresTypedAttributesFromJson() throws Exception {
        val profile = definition.extractUserProfile(ACCOUNT);
        val serializer = new JsonSerializer(FoursquareProfile.class);
        val json = serializer.serializeToString(profile);
        assertFalse(serializer.getObjectMapper().readTree(json).get("attributes").get("photo").has("photoUrl"));
        val restored = (FoursquareProfile) serializer.deserializeFromString(json);
        assertAll(
            () -> assertEquals("sam@example.org", restored.getEmail()),
            () -> assertEquals(URI.create("https://example.org/original/sam.jpg"), restored.getPictureUrl()),
            () -> assertEquals(Gender.FEMALE, restored.getGender()),
            () -> assertEquals("Robin", restored.getFriends().getGroups().getFirst().getFriends().getLast().getFirstName()));
    }

    @Test
    void preservesTheJacksonProfileAndPhotoFormats() throws Exception {
        val profile = definition.extractUserProfile(ACCOUNT);
        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(profile);
        val root = mapper.readTree(json);
        assertEquals("Cyclist", root.get("bio").textValue());
        val photo = root.get("photo");
        assertEquals("https://example.org/original/sam.jpg", photo.get("photoUrl").textValue());
        val restored = mapper.readValue(json, FoursquareProfile.class);
        assertEquals("Cyclist", restored.getBio());
        assertEquals("sam@example.org", restored.getContact().getEmail());
        assertEquals(profile.getPhoto().getPhotoUrl(), mapper.treeToValue(photo, FoursquareUserPhoto.class).getPhotoUrl());
        val group = root.get("friends").get("groups").get(0);
        assertEquals("Camille", mapper.treeToValue(group, FoursquareUserFriendGroup.class).getFriends().getFirst().getFirstName());
    }
}
