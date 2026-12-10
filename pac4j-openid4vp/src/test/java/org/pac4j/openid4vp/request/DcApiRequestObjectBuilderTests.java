package org.pac4j.openid4vp.request;

import com.nimbusds.jwt.SignedJWT;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.config.properties.JwksProperties;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.exception.http.OkAction;
import org.pac4j.openid4vp.client.OpenId4VpDcApiClient;
import org.pac4j.openid4vp.config.ClientIdPrefix;
import org.pac4j.openid4vp.config.OpenId4VpDcApiConfiguration;
import org.pac4j.openid4vp.transaction.VpTransaction;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;
import org.pac4j.test.util.TestsHelper;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.pac4j.openid4vp.util.OpenId4VpConstants.*;

/**
 * Tests the request object handed to the digital credentials API: the same signed object as the one a wallet
 * fetches by URL, save for the claims tied to the way the wallet is reached.
 *
 * @author Jerome LELEU
 * @since 6.6.0
 */
class DcApiRequestObjectBuilderTests {

    private static final String CALLBACK_URL = "https://app.example.org/callback";
    private static final String ORIGIN = "https://app.example.org";

    @TempDir
    private Path directory;

    private OpenId4VpDcApiConfiguration configuration;
    private OpenId4VpDcApiClient client;

    @BeforeEach
    void setUp() {
        configuration = new OpenId4VpDcApiConfiguration();
        configuration.setClientId("app.example.org")
            .setClientIdPrefix(ClientIdPrefix.DECENTRALIZED_IDENTIFIER)
            .setDcqlQuery("{\"credentials\":[{\"id\":\"pid\",\"format\":\"dc+sd-jwt\",\"meta\":{\"vct_values\":[\"urn:eudi:pid:1\"]}}]}")
            .setJwks(new JwksProperties(directory.resolve("keys.jwks").toString()).setKid("key-1"));
        configuration.setExpectedOrigins(List.of(ORIGIN));

        client = new OpenId4VpDcApiClient(configuration);
        client.setName("Wallet");
        client.setCallbackUrl(CALLBACK_URL);
    }

    private SignedJWT handOver() throws Exception {
        val ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
        val action = assertInstanceOf(OkAction.class, client.getRedirectionAction(ctx).get());

        // the page receives the JSON the API expects, the signed request object in its "request" member
        val content = action.getContent();
        assertTrue(content.startsWith("{\"" + REQUEST + "\":\""));
        return SignedJWT.parse(content.substring(content.indexOf(':') + 2, content.length() - 2));
    }

    @Test
    void testSessionWriteFailureRemovesPendingTransaction() {
        configuration.setTransactionIdGenerator(ctx -> "new-presentation");
        val ctx = new CallContext(MockWebContext.create(), new MockSessionStore(Map.of()));

        assertThrows(UnsupportedOperationException.class, () -> client.getRedirectionAction(ctx));
        assertTrue(configuration.getTransactionStore().get("new-presentation").isEmpty());
    }

    @Test
    void testAGivenRequestObjectBuilderSurvivesTheInitialization() throws Exception {
        // the extension point to add parameters to the request: an application binding the presentation to
        // a transaction of its own hands over its builder before the initialization, and must find it after
        val builder = new DcApiRequestObjectBuilder(client) {
            @Override
            protected void addBindingParameters(final CallContext ctx, final VpTransaction transaction,
                                                final Map<String, Object> parameters) {
                super.addBindingParameters(ctx, transaction, parameters);
                parameters.put("transaction_data", List.of("a-transaction"));
            }
        };
        client.setRequestObjectBuilder(builder);

        val claims = handOver().getJWTClaimsSet();
        assertSame(builder, client.getRequestObjectBuilder());
        assertEquals(List.of("a-transaction"), claims.getClaim("transaction_data"));
        assertNotNull(claims.getClaim(EXPECTED_ORIGINS));
    }

    @Test
    @SuppressWarnings("unchecked")
    void testTheEncryptedModePublishesAKeyToEncryptTo() throws Exception {
        // the default mode of this binding is dc_api.jwt, "The Verifier MUST use the Response Mode dc_api.jwt" says HAIP:
        // the wallet needs a key to encrypt to, and the algorithms the verifier accepts
        val metadata = handOver().getJWTClaimsSet().getJSONObjectClaim(CLIENT_METADATA);
        val keys = (List<Map<String, Object>>) ((Map<String, Object>) metadata.get(JWKS)).get(KEYS);
        assertEquals(1, keys.size());
        assertEquals("EC", keys.get(0).get("kty"));
        assertEquals("ECDH-ES", keys.get(0).get("alg"));
        assertNull(keys.get(0).get("d"));
        assertEquals(List.of("A128GCM", "A256GCM"), metadata.get(ENCRYPTED_RESPONSE_ENC_VALUES_SUPPORTED));
    }

    @Test
    void testTheRequestIsTheSameSignedObject() throws Exception {
        val requestObject = handOver();

        assertEquals(REQUEST_OBJECT_TYPE, requestObject.getHeader().getType().toString());
        val claims = requestObject.getJWTClaimsSet();
        assertEquals(RESPONSE_TYPE_VP_TOKEN, claims.getStringClaim(RESPONSE_TYPE));
        assertNotNull(claims.getStringClaim(NONCE));
        // "The Digital Credentials API uses internal mechanisms to maintain the binding": no state
        assertNull(claims.getClaim(STATE));
        assertNotNull(claims.getJSONObjectClaim(DCQL_QUERY));
        assertNotNull(claims.getJSONObjectClaim(CLIENT_METADATA));
    }

    @Test
    void testTheClaimsTiedToThisBinding() throws Exception {
        val claims = handOver().getJWTClaimsSet();

        // the answer comes back through the browser, so there is nowhere to post it
        assertNull(claims.getStringClaim(RESPONSE_URI));
        assertEquals("dc_api.jwt", claims.getStringClaim(RESPONSE_MODE));
        assertEquals(List.of(ORIGIN), claims.getStringListClaim(EXPECTED_ORIGINS));
        // a signed request must tell the wallet who is asking
        assertEquals(ClientIdPrefix.DECENTRALIZED_IDENTIFIER.getValue() + ":app.example.org", claims.getStringClaim(CLIENT_ID));
    }

    @Test
    void testTheExpectedOriginsAreMandatory() {
        configuration.setExpectedOrigins(List.of());

        TestsHelper.expectException(client::init, TechnicalException.class,
            "expectedOrigins cannot be empty: a signed request sent over the digital credentials API must tell the wallet "
                + "which origins it may come from");
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(1)", "FtP://files.example.org/reports"})
    void testAnUnsafeOriginIsRefused(final String origin) {
        configuration.setExpectedOrigins(List.of(origin));

        TestsHelper.expectException(client::init, TechnicalException.class,
            "unsafe scheme for an expected origin: " + origin);
    }
}
