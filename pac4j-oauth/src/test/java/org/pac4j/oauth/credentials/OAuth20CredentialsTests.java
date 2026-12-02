package org.pac4j.oauth.credentials;

import com.github.scribejava.core.model.OAuth2AccessToken;
import lombok.val;
import org.apache.commons.lang3.SerializationUtils;
import org.junit.jupiter.api.Test;
import org.pac4j.test.util.TestsConstants;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
}
