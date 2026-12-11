package org.pac4j.scribe.extractors;

import com.github.scribejava.core.exceptions.OAuthException;
import com.github.scribejava.core.model.OAuth2AccessToken;
import com.github.scribejava.core.model.Response;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.scribe.model.WechatToken;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the WeChat identifiers in a token endpoint response.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class WechatJsonExtractorTest {

    @Test
    void acceptsAnOpenIdWithoutAUnionId() throws IOException {
        val json = """
            {"access_token":"sample","openid":"account","scope":"snsapi_base","expires_in":7200}
            """;
        val token = assertInstanceOf(WechatToken.class, extract(json));
        assertEquals("account", token.getOpenid());
        assertNull(token.getUnionid());
        assertEquals(json, token.getRawResponse());
        assertEquals(7200, token.getExpiresIn());
    }

    @Test
    void readsAnOptionalUnionId() throws IOException {
        val json = """
            {"access_token":"sample","openid":"account","unionid":"union"}
            """;
        assertEquals("union", assertInstanceOf(WechatToken.class, extract(json)).getUnionid());
        assertNull(assertInstanceOf(WechatToken.class, extract(json.replace("\"union\"", "null"))).getUnionid());
    }

    @Test
    void requiresAnOpenId() {
        val json = """
            {"access_token":"sample","openid":null,"unionid":"union"}
            """;
        val error = assertThrows(OAuthException.class, () -> extract(json));
        assertTrue(error.getMessage().contains("OpenID"));
        assertFalse(error.getMessage().contains("sample"));
    }

    private static OAuth2AccessToken extract(final String json) throws IOException {
        return WechatJsonExtractor.instance().extract(new Response(200, "OK", Map.of(), json));
    }
}
