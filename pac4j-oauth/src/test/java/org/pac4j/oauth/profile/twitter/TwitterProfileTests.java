package org.pac4j.oauth.profile.twitter;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.util.serializer.JsonSerializer;

import java.net.URI;
import java.time.Instant;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the extraction and JSON persistence of Twitter account profiles.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class TwitterProfileTests {

    private static final String ACCOUNT = """
        {"id":42,"screen_name":"sam","email":"sam@example.org","verified":false,"created_at":"Fri Feb 10 11:10:24 +0000 2012",
         "profile_image_url":"http://example.org/avatar","profile_image_url_https":"https://example.org/avatar",
         "profile_background_image_url":"http://example.org/background",
         "profile_background_image_url_https":"https://example.org/background","url":"https://example.org/site",
         "profile_background_color":"A1C2E3","profile_link_color":"010203","profile_sidebar_border_color":"CF0000",
         "profile_sidebar_fill_color":"00A100","profile_text_color":"0000F2"}
        """;

    @Test
    void readsUrlsAndCreationDateAfterJsonPersistence() {
        val profile = restoreAccount();
        assertAll(() -> assertEquals(URI.create("http://example.org/avatar"), profile.getPictureUrl()),
            () -> assertEquals(URI.create("https://example.org/avatar"), profile.getProfileImageUrlHttps()),
            () -> assertEquals(URI.create("http://example.org/background"), profile.getProfileBackgroundImageUrl()),
            () -> assertEquals(URI.create("https://example.org/background"), profile.getProfileBackgroundImageUrlHttps()),
            () -> assertEquals(URI.create("https://example.org/site"), profile.getProfileUrl()),
            () -> assertEquals(Date.from(Instant.parse("2012-02-10T11:10:24Z")), profile.getCreatedAt()));
    }

    @Test
    void exposesAnHttpsOnlyAvatar() {
        val profile = new TwitterProfileDefinition().extractUserProfile("""
            {"id":42,"profile_image_url":null,"profile_image_url_https":"https://example.org/avatar"}
            """);
        assertEquals(URI.create("https://example.org/avatar"), profile.getPictureUrl());
    }

    @Test
    void readsEachColorAfterJsonPersistence() {
        val profile = restoreAccount();
        assertAll(() -> assertEquals("A1C2E3", profile.getProfileBackgroundColor().toString()),
            () -> assertEquals("010203", profile.getProfileLinkColor().toString()),
            () -> assertEquals("CF0000", profile.getProfileSidebarBorderColor().toString()),
            () -> assertEquals("00A100", profile.getProfileSidebarFillColor().toString()),
            () -> assertEquals("0000F2", profile.getProfileTextColor().toString()));
    }

    @Test
    void roundTripsTheDerivedPropertiesWithJackson() throws Exception {
        val profile = new TwitterProfileDefinition().extractUserProfile(ACCOUNT);
        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(profile);
        val tree = mapper.readTree(json);
        assertFalse(tree.get("verified").booleanValue());
        assertEquals(161, tree.at("/profileBackgroundColor/red").intValue());
        val restored = mapper.readValue(json, TwitterProfile.class);
        assertEquals("sam", restored.getUsername());
        assertEquals("sam@example.org", restored.getEmail());
        assertEquals("A1C2E3", restored.getProfileBackgroundColor().toString());
    }

    private static TwitterProfile restoreAccount() {
        val profile = new TwitterProfileDefinition().extractUserProfile(ACCOUNT);
        val serializer = new JsonSerializer(TwitterProfile.class);
        return (TwitterProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
    }
}
