package org.pac4j.oauth.redirect;

import com.github.scribejava.core.exceptions.OAuthException;
import com.github.scribejava.core.model.OAuth1RequestToken;
import com.github.scribejava.core.oauth.OAuth10aService;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.HttpCommunicationException;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.exception.http.WithLocationAction;
import org.pac4j.oauth.client.OAuth10Client;
import org.pac4j.oauth.client.PayPalClient;
import org.pac4j.oauth.config.OAuth10Configuration;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests request token handling and the construction of OAuth authorization redirects.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class OAuthRedirectionActionBuilderTests {

    private final CallContext ctx = new CallContext(MockWebContext.create(), new MockSessionStore());

    @Test
    void preservesInterruptionWhileFetchingTheRequestToken() throws Exception {
        val client = new OAuth10Client();
        val config = mock(OAuth10Configuration.class);
        val service = mock(OAuth10aService.class);
        when(config.buildService(ctx, client)).thenReturn(service);
        val interruption = new InterruptedException("Request interrupted");
        when(service.getRequestToken()).thenThrow(interruption);
        val builder = new OAuth10RedirectionActionBuilder(config, client);
        try {
            val error = assertThrows(HttpCommunicationException.class, () -> builder.getRedirectionAction(ctx));
            assertAll(() -> assertSame(interruption, error.getCause()),
                () -> assertTrue(Thread.currentThread().isInterrupted()));
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void keepsThePreviousRequestTokenWhenBuildingTheNextRedirectFails() throws Exception {
        val client = new OAuth10Client();
        val config = spy(new OAuth10Configuration());
        val service = mock(OAuth10aService.class);
        doReturn(service).when(config).buildService(ctx, client);
        val first = new OAuth1RequestToken("first", "sample");
        val second = new OAuth1RequestToken("second", "sample");
        when(service.getRequestToken()).thenReturn(first, second);
        when(service.getAuthorizationUrl(first)).thenReturn("https://example.org/authorize");
        when(service.getAuthorizationUrl(second)).thenThrow(new OAuthException("No authorization URL"));
        val builder = new OAuth10RedirectionActionBuilder(config, client);
        assertTrue(builder.getRedirectionAction(ctx).isPresent());
        assertThrows(TechnicalException.class, () -> builder.getRedirectionAction(ctx));
        val key = config.getRequestTokenSessionAttributeName(client.getName());
        assertSame(first, ctx.sessionStore().get(ctx.webContext(), key).orElseThrow());
    }

    @Test
    void keepsThePreviousStateWhenResolvingTheNextCallbackFails() {
        val client = payPalClient();
        val config = client.getConfiguration();
        config.setStateGenerator(context -> "first");
        assertTrue(client.getRedirectionAction(ctx).isPresent());
        config.setStateGenerator(context -> "second");
        client.setUrlResolver((url, context) -> null);
        assertThrows(TechnicalException.class, () -> client.getRedirectionAction(ctx));
        assertEquals("first", ctx.sessionStore().get(ctx.webContext(), client.getStateSessionAttributeName()).orElseThrow());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void givesPayPalItsOwnParametersForEachRedirect(final boolean immutable) {
        val client = payPalClient();
        val original = Map.of("locale", "fr_FR");
        val custom = immutable ? original : new LinkedHashMap<>(original);
        client.getConfiguration().setCustomParams(custom);
        val action = (WithLocationAction) client.getRedirectionAction(ctx).orElseThrow();
        assertTrue(action.getLocation().contains("locale=fr_FR"));
        assertTrue(action.getLocation().contains("nonce="));
        assertEquals(original, custom);
    }

    private PayPalClient payPalClient() {
        val client = new PayPalClient("key", "secret");
        client.setCallbackUrl("https://example.org/callback");
        client.getConfiguration().setWithState(true);
        return client;
    }
}
