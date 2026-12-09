package org.pac4j.oauth.credentials.extractor;

import com.github.scribejava.core.model.OAuth1RequestToken;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.oauth.client.OAuth10Client;
import org.pac4j.oauth.client.OAuth20Client;
import org.pac4j.oauth.config.OAuth10Configuration;
import org.pac4j.oauth.config.OAuth20Configuration;
import org.pac4j.oauth.credentials.OAuth10Credentials;
import org.pac4j.oauth.credentials.OAuth20Credentials;
import org.pac4j.oauth.exception.OAuthCredentialsException;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests extraction of the decoded parameters supplied by an OAuth callback.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
final class OAuthCredentialsExtractorTests {

    private final MockWebContext web = MockWebContext.create();
    private final MockSessionStore session = new MockSessionStore();
    private final CallContext ctx = new CallContext(web, session);

    @Test
    void preservesOAuth1TokenAndVerifier() {
        val client = new OAuth10Client();
        val config = client.getConfiguration();
        val request = new OAuth1RequestToken("part+two%2Fthree", "sample");
        session.set(web, config.getRequestTokenSessionAttributeName(client.getName()), request);
        web.addRequestParameter(OAuth10Configuration.OAUTH_TOKEN, request.getToken())
            .addRequestParameter(OAuth10Configuration.OAUTH_VERIFIER, "check%2B+end");

        val extractor = new OAuth10CredentialsExtractor(config, client);
        val credentials = (OAuth10Credentials) extractor.extract(ctx).orElseThrow();
        assertSame(request, credentials.getRequestToken());
        assertAll(() -> assertEquals(request.getToken(), credentials.getToken()),
            () -> assertEquals("check%2B+end", credentials.getVerifier()));
    }

    @Test
    void preservesOAuth2CodeAndConsumesState() {
        val client = new OAuth20Client();
        val config = client.getConfiguration().setWithState(true);
        session.set(web, client.getStateSessionAttributeName(), "sample-state");
        web.addRequestParameter(OAuth20Configuration.STATE_REQUEST_PARAMETER, "sample-state")
            .addRequestParameter(OAuth20Configuration.OAUTH_CODE, "part+two%2Fthree");

        val extractor = new OAuth20CredentialsExtractor(config, client);
        val credentials = (OAuth20Credentials) extractor.extract(ctx).orElseThrow();
        assertEquals("part+two%2Fthree", credentials.getCode());
        assertTrue(session.get(web, client.getStateSessionAttributeName()).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {OAuth10Configuration.OAUTH_TOKEN, OAuth10Configuration.OAUTH_VERIFIER})
    void emptyOAuth1ParameterHasNoCredentials(String emptyParameter) {
        web.addRequestParameter(OAuth10Configuration.OAUTH_TOKEN, "token")
            .addRequestParameter(OAuth10Configuration.OAUTH_VERIFIER, "verifier")
            .addRequestParameter(emptyParameter, Pac4jConstants.EMPTY_STRING);
        val client = new OAuth10Client();
        assertTrue(new OAuth10CredentialsExtractor(client.getConfiguration(), client).extract(ctx).isEmpty());
    }

    @Test
    void emptyOAuth2CodeHasNoCredentials() {
        web.addRequestParameter(OAuth20Configuration.OAUTH_CODE, Pac4jConstants.EMPTY_STRING);
        val client = new OAuth20Client();
        assertTrue(new OAuth20CredentialsExtractor(client.getConfiguration(), client).extract(ctx).isEmpty());
    }

    @Test
    void preservesProviderErrorParameters() {
        val client = new OAuth20Client();
        val extractor = new OAuth20CredentialsExtractor(client.getConfiguration(), client);
        web.addRequestParameter(OAuthCredentialsException.ERROR, "temporarily_unavailable")
            .addRequestParameter(OAuthCredentialsException.ERROR_DESCRIPTION, "Scheduled maintenance");
        val error = assertThrows(OAuthCredentialsException.class, () -> extractor.extract(ctx));
        assertEquals("temporarily_unavailable", error.getError());
        assertEquals("Scheduled maintenance", error.getErrorDescription());
    }
}
