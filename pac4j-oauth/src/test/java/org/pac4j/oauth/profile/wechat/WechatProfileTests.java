package org.pac4j.oauth.profile.wechat;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.Gender;
import org.pac4j.core.util.serializer.JsonSerializer;

import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the WeChat user information response and its persisted profile.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class WechatProfileTests {

    private final WechatProfileDefinition definition = new WechatProfileDefinition();

    @Test
    void extractsPrivilegesIntoTheConfiguredProfile() {
        val profile = new WechatProfile();
        definition.setProfileFactory(params -> profile);
        val extracted = definition.extractUserProfile("""
            {"openid":"sample-id","privilege":["chinaunicom","sample"]}
            """);
        assertAll(() -> assertSame(profile, extracted),
            () -> assertEquals(List.of("chinaunicom", "sample"), extracted.getAttribute("privilege")));
    }

    @Test
    void readsGenderAndPictureAfterJsonPersistence() {
        val profile = definition.extractUserProfile("""
            {"openid":"sample-id","sex":2,"headimgurl":"https://example.org/avatar"}
            """);
        profile.setId("sample-id");
        val serializer = new JsonSerializer(WechatProfile.class);
        val restored = (WechatProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertAll(() -> assertEquals(Gender.FEMALE, restored.getGender()),
            () -> assertEquals(URI.create("https://example.org/avatar"), restored.getPictureUrl()));
    }

    @Test
    void exposesOnlyTheAvailableLocationAndPicture() {
        val base = definition.extractUserProfile("{\"errcode\":0,\"errmsg\":\"ok\"}");
        val partial = definition.extractUserProfile("""
            {"openid":"sample-id","city":"Nanjing","country":"CN","headimgurl":""}
            """);
        val full = definition.extractUserProfile("""
            {"openid":"sample-id","city":"Nanjing","province":"Jiangsu","country":"CN"}
            """);
        assertAll(() -> assertNull(base.getLocation()), () -> assertEquals("Nanjing,CN", partial.getLocation()),
            () -> assertEquals("Nanjing,Jiangsu,CN", full.getLocation()), () -> assertNull(partial.getPictureUrl()),
            () -> assertNull(base.getGender()));
    }
}
