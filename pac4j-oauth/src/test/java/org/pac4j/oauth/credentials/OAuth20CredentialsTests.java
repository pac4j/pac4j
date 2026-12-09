package org.pac4j.oauth.credentials;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.scribejava.core.model.OAuth2AccessToken;
import lombok.val;
import org.apache.commons.lang3.SerializationUtils;
import org.junit.jupiter.api.Test;
import org.pac4j.core.util.serializer.JsonSerializer;
import org.pac4j.test.util.TestsConstants;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This class tests the {@link OAuth20Credentials} class.
 *
 * @author Misagh Moayyed
 * @since 6.0.5
 */
public final class OAuth20CredentialsTests implements TestsConstants {

    @Test
    public void testOAuth20Credentials() {
        val realAccessToken = new OAuth2AccessToken(UUID.randomUUID().toString(), "{'access_token': 'abc'}");
        val credentials = new OAuth20Credentials(UUID.randomUUID().toString());
        credentials.setAccessToken(OAuth20Credentials.OAuth20AccessToken.from(realAccessToken));
        val credentials2 = SerializationUtils.roundtrip(credentials);
        assertEquals(credentials2, credentials);
    }

    @Test
    void missingAccessTokenBeforeExchange() {
        assertNull(new OAuth20Credentials("sample-code").toAccessToken());
    }

    @Test
    void convertsTokenCreatedWithoutRawResponse() {
        val token = new OAuth2AccessToken("sample-token", "Bearer", 3600, "sample-refresh", "profile", null);
        val credentials = new OAuth20Credentials("sample-code");
        credentials.setAccessToken(OAuth20Credentials.OAuth20AccessToken.from(token));
        val restored = credentials.toAccessToken();
        assertEquals(token, restored);
        assertThrows(IllegalStateException.class, restored::getRawResponse);
    }

    @Test
    void roundtripsTokenThroughJson() throws Exception {
        val token = new OAuth2AccessToken("sample-token", "Bearer", 3600, "sample-refresh", "profile", "sample-response");
        val credentials = new OAuth20Credentials("sample-code");
        credentials.setAccessToken(OAuth20Credentials.OAuth20AccessToken.from(token));

        val serializer = new JsonSerializer(OAuth20Credentials.class);
        val projectCopy = (OAuth20Credentials) serializer.deserializeFromString(serializer.serializeToString(credentials));
        assertEquals(token, projectCopy.toAccessToken());
        assertEquals(token.getRawResponse(), projectCopy.toAccessToken().getRawResponse());

        val mapper = new ObjectMapper();
        val copy = mapper.readValue(mapper.writeValueAsString(credentials), OAuth20Credentials.class);
        assertEquals(token, copy.toAccessToken());
        assertEquals(token.getRawResponse(), copy.toAccessToken().getRawResponse());
    }

    @Test
    void formatsCredentialsForDiagnostics() {
        assertEquals("OAuth20Credentials()", new OAuth20Credentials("sample-code").toString());
    }
}
