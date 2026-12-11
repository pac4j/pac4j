package org.pac4j.scribe.model;

import com.github.scribejava.core.model.OAuth2AccessToken;
import lombok.val;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the provider-specific extensions to ScribeJava access tokens.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class ProviderTokenTests {

    @Test
    void distinguishesWechatTokensIssuedToTheSameAccount() {
        val first = new WechatToken("first", "Bearer", 3600, null, "snsapi_base", null, "account", null);
        val second = new WechatToken("second", "Bearer", 3600, null, "snsapi_base", null, "account", null);
        val copy = new WechatToken("first", "Bearer", 3600, null, "snsapi_base", "response", "account", null);
        val otherAccount = new WechatToken("first", "Bearer", 3600, null, "snsapi_base", null, "other-account", null);

        assertEquals(first, copy);
        assertEquals(first.hashCode(), copy.hashCode());
        assertEquals(3, new HashSet<>(List.of(first, second, copy, otherAccount)).size());
    }

    @Test
    void comparesWeiboTokensByOAuthFieldsAndUid() {
        val source = new OAuth2AccessToken("sample");
        val token = new WeiboToken(source, "123");
        val copy = new WeiboToken(new OAuth2AccessToken("sample"), "123");

        assertEquals(token, copy);
        assertEquals(token.hashCode(), copy.hashCode());
        assertNotEquals(token, new WeiboToken(source, "456"));
        assertNotEquals(token, new WeiboToken(new OAuth2AccessToken("renewed"), "123"));
    }

    @Test
    void wrapsWeiboAccessTokenCreatedWithoutARawResponse() {
        val token = new WeiboToken(new OAuth2AccessToken("sample"), "123");
        assertEquals("sample", token.getAccessToken());
        assertEquals("123", token.getUid());
        assertThrows(IllegalStateException.class, token::getRawResponse);
    }

    @Test
    void preservesWeiboAccessTokenFieldsAndRawResponse() {
        val source = new OAuth2AccessToken("sample", "Bearer", 7200, "renewal", "email", "response");
        val token = new WeiboToken(source, "123");
        assertEquals(source.getAccessToken(), token.getAccessToken());
        assertEquals(source.getTokenType(), token.getTokenType());
        assertEquals(source.getExpiresIn(), token.getExpiresIn());
        assertEquals(source.getRefreshToken(), token.getRefreshToken());
        assertEquals(source.getScope(), token.getScope());
        assertEquals(source.getRawResponse(), token.getRawResponse());
    }
}
