package org.pac4j.scribe.extractors;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.scribejava.core.model.Response;
import lombok.val;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.pac4j.scribe.model.WeiboToken;

import com.github.scribejava.core.exceptions.OAuthException;

import java.io.IOException;
import java.util.Map;


/**
 * Weibo token extra test.
 * <p>More info at: <a href="http://open.weibo.com/wiki/Oauth2/access_token">Oauth2/access token</a></p>
 * <p>
 */
public class WeiboJsonExtractorTest {

    private final WeiboJsonExtractor extractor = WeiboJsonExtractor.instance();

    private final ObjectMapper mapper = new ObjectMapper();

    private String responseOk = " {\n" +
        "       \"access_token\": \"ACCESS_TOKEN\",\n" +
        "       \"expires_in\": 1234,\n" +
        "       \"remind_in\":\"798114\",\n" +
        "       \"uid\":\"12341234\"\n" +
        " }";
    private String responseError = " {\n" +
        "       \"access_token\": \"ACCESS_TOKEN\",\n" +
        "       \"expires_in\": 1234,\n" +
        "       \"remind_in\":\"798114\"\n" +
        " }";

    @Test
    void readsANumericUidWithoutLosingPrecision() throws IOException {
        val json = """
            {"access_token":"sample","uid":9007199254740993}
            """;
        val token = assertInstanceOf(WeiboToken.class, extractor.extract(new Response(200, "OK", Map.of(), json)));
        assertEquals("9007199254740993", token.getUid());
    }

    @Test
    void rejectsANullUid() {
        val response = new Response(200, "OK", Map.of(), """
            {"access_token":"sample","uid":null}
            """);
        assertThrows(OAuthException.class, () -> extractor.extract(response));
    }

    @Test
    public void createTokenHasUid() throws IOException {
        var accessToken = extractor.createToken("ACCESS_TOKEN", null,
            123, null, null, mapper.readTree(responseOk), responseOk);
        assertEquals("ACCESS_TOKEN", accessToken.getAccessToken());
        assertTrue(accessToken instanceof WeiboToken);
        if (accessToken instanceof WeiboToken) {
            assertEquals("12341234", ((WeiboToken) accessToken).getUid());
        }
    }

    @Test
    public void createTokenWithOutUid() throws IOException {
        val error = assertThrows(OAuthException.class, () -> extractor.extract(new Response(200, "OK", Map.of(), responseError)));
        assertTrue(error.getMessage().contains("UID"));
        assertFalse(error.getMessage().contains("ACCESS_TOKEN"));
    }
}
