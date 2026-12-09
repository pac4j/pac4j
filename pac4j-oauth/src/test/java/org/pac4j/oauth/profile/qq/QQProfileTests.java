package org.pac4j.oauth.profile.qq;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.Gender;
import org.pac4j.core.util.serializer.JsonSerializer;

import java.net.URI;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests QQ profile extraction, optional attributes and JSON persistence.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class QQProfileTests {

    private final QQProfileDefinition definition = new QQProfileDefinition();

    @Test
    void extractsIntoTheConfiguredProfile() {
        val profile = new QQProfile();
        definition.setProfileFactory(params -> profile);
        val extracted = definition.extractUserProfile("""
            {"ret":"0","nickname":"Sam","year":"1990"}
            """);
        assertSame(profile, extracted);
        assertEquals("Sam", extracted.getDisplayName());
        assertInstanceOf(Date.class, extracted.getAttribute(QQProfileDefinition.YEAR));
    }

    @Test
    void readsGenderAndPictureAfterJsonPersistence() {
        val profile = definition.extractUserProfile("""
            {"ret":0,"gender":"女","figureurl_qq_1":"https://example.org/40","figureurl_qq_2":"https://example.org/100"}
            """);
        profile.setId("sample-id");
        val serializer = new JsonSerializer(QQProfile.class);
        val restored = (QQProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertAll(() -> assertEquals(Gender.FEMALE, restored.getGender()),
            () -> assertEquals(URI.create("https://example.org/100"), restored.getPictureUrl()));
        assertNull(new QQProfile().getGender());
    }

    @Test
    void usesTheSmallPictureWhenTheLargeOneIsUnavailable() {
        val profile = definition.extractUserProfile("""
            {"ret":0,"figureurl_qq_1":"https://example.org/40"}
            """);
        val emptyPicture = definition.extractUserProfile("""
            {"ret":0,"figureurl_qq_1":"https://example.org/40","figureurl_qq_2":""}
            """);
        val expected = URI.create("https://example.org/40");
        assertAll(() -> assertEquals(expected, profile.getPictureUrl()), () -> assertEquals(expected, emptyPicture.getPictureUrl()));
    }

    @Test
    void formatsTheAvailableLocationFields() {
        assertAll(() -> assertNull(definition.extractUserProfile("{\"ret\":0}").getLocation()),
            () -> assertEquals("江苏", definition.extractUserProfile("{\"ret\":0,\"province\":\"江苏\"}").getLocation()),
            () -> assertEquals("南京", definition.extractUserProfile("{\"ret\":0,\"city\":\"南京\"}").getLocation()),
            () -> assertEquals("江苏 南京", definition.extractUserProfile("""
                {"ret":0,"province":"江苏","city":"南京"}
                """).getLocation()));
    }
}
