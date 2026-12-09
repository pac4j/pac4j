package org.pac4j.oauth.credentials.authenticator;

import com.github.scribejava.core.model.OAuth1RequestToken;
import com.github.scribejava.core.oauth.OAuth10aService;
import com.github.scribejava.core.oauth.OAuth20Service;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.HttpCommunicationException;
import org.pac4j.oauth.client.OAuth10Client;
import org.pac4j.oauth.client.OAuth20Client;
import org.pac4j.oauth.config.OAuth10Configuration;
import org.pac4j.oauth.config.OAuth20Configuration;
import org.pac4j.oauth.credentials.OAuth10Credentials;
import org.pac4j.oauth.credentials.OAuth20Credentials;
import org.pac4j.oauth.exception.OAuthCredentialsException;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests token exchange errors from the OAuth 1.0 and 2.0 authenticators.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
final class OAuthAuthenticatorTests {

    private final CallContext context = new CallContext(MockWebContext.create(), new MockSessionStore());

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void preservesInterruption(int version) throws Exception {
        val interruption = new InterruptedException("Exchange interrupted");
        val exchange = exchangeWithFailure(version, interruption);
        try {
            val error = assertThrows(HttpCommunicationException.class, exchange);
            assertTrue(Thread.currentThread().isInterrupted());
            assertSame(interruption, error.getCause());
        } finally {
            Thread.interrupted();
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void preservesTransportFailure(int version) throws Exception {
        val failure = new IOException("Connection closed");
        val error = assertThrows(HttpCommunicationException.class, exchangeWithFailure(version, failure));
        assertSame(failure, error.getCause());
        assertFalse(Thread.currentThread().isInterrupted());
    }

    private Executable exchangeWithFailure(int version, Exception failure) throws Exception {
        if (version == 1) {
            val client = new OAuth10Client();
            val configuration = mock(OAuth10Configuration.class);
            val service = mock(OAuth10aService.class);
            val request = new OAuth1RequestToken("request", "sample");
            val credentials = new OAuth10Credentials(request, "request", "verifier");
            when(configuration.buildService(context, client)).thenReturn(service);
            when(service.getAccessToken(request, "verifier")).thenThrow(failure);
            return () -> new OAuth10Authenticator(configuration, client).validate(context, credentials);
        }
        val client = new OAuth20Client();
        val configuration = mock(OAuth20Configuration.class);
        val service = mock(OAuth20Service.class);
        when(configuration.buildService(context, client)).thenReturn(service);
        when(service.getAccessToken("code")).thenThrow(failure);
        return () -> new OAuth20Authenticator(configuration, client).validate(context, new OAuth20Credentials("code"));
    }

    @Test
    void reportsMismatchedRequestToken() {
        val authenticator = new OAuth10Authenticator(new OAuth10Configuration(), new OAuth10Client());
        val request = new OAuth1RequestToken("first", "sample");
        val credentials = new OAuth10Credentials(request, "second", "verifier");
        val error = assertThrows(OAuthCredentialsException.class, () -> authenticator.validate(context, credentials));
        assertEquals("Received token does not match the saved request token", error.getMessage());
    }
}
