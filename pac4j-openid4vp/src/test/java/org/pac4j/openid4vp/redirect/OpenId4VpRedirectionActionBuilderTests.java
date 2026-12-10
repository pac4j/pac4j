package org.pac4j.openid4vp.redirect;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pac4j.core.config.properties.JwksProperties;

import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.http.FoundAction;
import org.pac4j.core.exception.http.OkAction;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.openid4vp.client.OpenId4VpClient;
import org.pac4j.openid4vp.config.ClientIdPrefix;
import org.pac4j.openid4vp.config.OpenId4VpConfiguration;
import org.pac4j.openid4vp.config.RequestUriMethod;
import org.pac4j.openid4vp.transaction.VpTransaction;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.pac4j.openid4vp.util.OpenId4VpConstants.*;

/**
 * Tests the transaction opened when a presentation starts, and the URL handed over to invoke a wallet.
 *
 * @author Jerome LELEU
 * @since 6.6.0
 */
class OpenId4VpRedirectionActionBuilderTests {

    private static final String CALLBACK_URL = "https://app.example.org/callback";
    private static final String CLIENT = "https://app.example.org/callback";
    private static final String DCQL = "{\"credentials\":[{\"id\":\"pid\",\"format\":\"dc+sd-jwt\","
        + "\"meta\":{\"vct_values\":[\"urn:eudi:pid:1\"]}}]}";

    @TempDir
    private java.nio.file.Path directory;

    private OpenId4VpClient client;
    private OpenId4VpConfiguration configuration;

    @BeforeEach
    void setUp() throws Exception {
        configuration = new OpenId4VpConfiguration();
        configuration.setJwks(new JwksProperties(directory.resolve("keys.jwks").toString()).setKid("key-1"));
        configuration.setClientId(CLIENT);
        configuration.setClientIdPrefix(ClientIdPrefix.DECENTRALIZED_IDENTIFIER);
        configuration.setDcqlQuery(DCQL);

        client = new OpenId4VpClient(configuration);
        client.setName("EudiWallet");
        client.setCallbackUrl(CALLBACK_URL);
    }

    private VpTransaction openTransaction() {
        val ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
        val action = assertInstanceOf(FoundAction.class, client.getRedirectionAction(ctx).get());
        // the wallet is invoked with the custom scheme, carrying the verifier and where to fetch the request
        assertTrue(action.getLocation().startsWith("openid4vp://"));
        assertTrue(action.getLocation().contains(CLIENT_ID + "="));
        assertTrue(action.getLocation().contains(REQUEST_URI + "="));
        assertTrue(action.getLocation().contains(REQUEST_URI_METHOD + "=" + REQUEST_URI_METHOD_POST));

        val transactionId = ctx.sessionStore().get(ctx.webContext(), SESSION_TRANSACTION_ID).get().toString();
        return configuration.getTransactionStore().get(transactionId).get();
    }

    @Test
    void testSessionWriteFailureRemovesPendingTransaction() {
        configuration.setTransactionIdGenerator(ctx -> "new-presentation");
        val ctx = new CallContext(MockWebContext.create(), new MockSessionStore(Map.of()));

        assertThrows(UnsupportedOperationException.class, () -> client.getRedirectionAction(ctx));
        assertTrue(configuration.getTransactionStore().get("new-presentation").isEmpty());
    }

    @Test
    void testBrowserCallbackUrlIsAbsentByDefault() {
        assertFalse(configuration.isUseRedirectUri());
        assertNull(openTransactionWithSavedRequest("https://app.example.org/protected").getBrowserCallbackUrl());
    }

    @Test
    void testBrowserCallbackUrlIsCapturedWhenRedirectsAreEnabled() {
        configuration.setUseRedirectUri(true);
        val url = "https://app.example.org/protected?language=fr&view=details";
        assertBrowserCallbackUrl(openTransactionWithSavedRequest(url).copyForWalletResponse());
    }

    @Test
    void testBrowserCallbackUrlDoesNotRequireASavedUrl() {
        configuration.setUseRedirectUri(true);
        assertBrowserCallbackUrl(openTransactionWithSavedRequest(null));
        assertBrowserCallbackUrl(openTransactionWithSavedRequest(new OkAction("<form></form>")));
        assertBrowserCallbackUrl(openTransactionWithSavedRequest(" "));
    }

    private void assertBrowserCallbackUrl(final VpTransaction transaction) {
        assertEquals(client.computeFinalCallbackUrl(MockWebContext.create()), transaction.getBrowserCallbackUrl());
        assertFalse(transaction.getBrowserCallbackUrl().contains(VP_TRANSACTION_ID));
    }

    private VpTransaction openTransactionWithSavedRequest(final Object savedRequest) {
        val ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
        ctx.sessionStore().set(ctx.webContext(), Pac4jConstants.REQUESTED_URL, savedRequest);
        client.getRedirectionAction(ctx);
        assertEquals(savedRequest, ctx.sessionStore().get(ctx.webContext(), Pac4jConstants.REQUESTED_URL).orElse(null));
        val transactionId = (String) ctx.sessionStore().get(ctx.webContext(), SESSION_TRANSACTION_ID).orElseThrow();
        return configuration.getTransactionStore().get(transactionId).orElseThrow();
    }

    @Test
    void testTheRequestUriMethodIsNotAnnouncedForAGet() {
        configuration.setRequestUriMethod(RequestUriMethod.GET);
        val ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
        val action = assertInstanceOf(FoundAction.class, client.getRedirectionAction(ctx).get());
        assertTrue(action.getLocation().contains(REQUEST_URI + "="));
        assertFalse(action.getLocation().contains(REQUEST_URI_METHOD));
    }

    @Test
    void testEachTransactionHasItsOwnKeyAndNonce() {
        val first = openTransaction();
        val second = openTransaction();

        assertTrue(!first.getNonce().equals(second.getNonce()));
        assertTrue(!first.getEncryptionKey().equals(second.getEncryptionKey()));
    }

    @Test
    void testEachTransactionHasItsOwnState() {
        val first = openTransaction();
        val second = openTransaction();

        // at least 128 bits of entropy, in URL safe characters
        assertTrue(first.getState().matches("[0-9a-f]{64}"));
        assertNotEquals(first.getState(), second.getState());
    }
}
