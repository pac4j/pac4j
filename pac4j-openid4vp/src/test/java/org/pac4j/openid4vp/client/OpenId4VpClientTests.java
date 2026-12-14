package org.pac4j.openid4vp.client;

import com.nimbusds.jose.jwk.JWKSet;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.config.properties.JwksProperties;

import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.exception.http.HttpAction;
import org.pac4j.core.http.ajax.AjaxRequestResolver;
import org.pac4j.core.http.ajax.DefaultAjaxRequestResolver;
import org.pac4j.core.redirect.RedirectionActionBuilder;
import org.pac4j.core.util.JwkHelper;

import org.pac4j.openid4vp.config.ClientIdPrefix;
import org.pac4j.openid4vp.config.OpenId4VpConfiguration;
import org.pac4j.openid4vp.profile.IssuerAndClaimProfileIdResolver;
import org.pac4j.openid4vp.profile.ProfileIdResolver;
import org.pac4j.test.util.TestsHelper;
import org.springframework.core.io.InputStreamResource;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link OpenId4VpClient}, and along the way documents what a valid configuration is made of.
 *
 * @author Jerome LELEU
 * @since 6.6.0
 */
class OpenId4VpClientTests {

    private static final String CALLBACK_URL = "https://app.example.org/callback";

    @TempDir
    private java.nio.file.Path directory;

    /**
     * The smallest configuration which passes the initialization. The client identifier prefix is set to
     * {@code redirect_uri} to keep a relying party certificate chain out of this test.
     */
    private OpenId4VpConfiguration validConfiguration() throws Exception {
        val configuration = new OpenId4VpConfiguration();
        // no JWKS at that path yet: an ES256 key is created and saved there
        configuration.setJwks(new JwksProperties(directory.resolve("keys.jwks").toString()).setKid("key-1"));
        configuration.setClientId("verifier.example.org");
        configuration.setClientIdPrefix(ClientIdPrefix.DECENTRALIZED_IDENTIFIER);
        configuration.setDcqlQuery("{\"credentials\":[{\"id\":\"pid\",\"format\":\"dc+sd-jwt\","
            + "\"meta\":{\"vct_values\":[\"urn:eudi:pid:1\"]}}]}");
        return configuration;
    }

    private OpenId4VpClient validClient() throws Exception {
        val client = new OpenId4VpClient(validConfiguration());
        client.setCallbackUrl(CALLBACK_URL);
        return client;
    }

    @Test
    void testTheProfileIsIdentifiedByTheIssuerAndSubByDefault() throws Exception {
        val client = validClient();
        client.init();
        assertInstanceOf(IssuerAndClaimProfileIdResolver.class, client.getConfiguration().getProfileIdResolver());
        assertEquals("sub", ((IssuerAndClaimProfileIdResolver) client.getConfiguration().getProfileIdResolver()).getClaim());
    }

    @Test
    void testClientCanRevalidateAConfigurationWithASingleUseJwks() throws Exception {
        val client = validClient();
        val configuration = client.getConfiguration();
        val key = JwkHelper.generateKey(OpenId4VpConfiguration.DEFAULT_SIGNING_ALGORITHM, "key-1");
        val bytes = new JWKSet(key).toString(false).getBytes(StandardCharsets.UTF_8);
        configuration.getJwks().setResource(new InputStreamResource(new ByteArrayInputStream(bytes)));
        configuration.init();

        client.init();

        assertEquals(2, configuration.getNbAttempts());
        assertEquals(key.toPublicJWK(), configuration.getRequestObjectSigningKey().toPublicJWK());
    }

    @Test
    void testFreshConfigurationIsInitializedOnceAndRefreshedOnExplicitReinit() throws Exception {
        val client = validClient();
        val configuration = client.getConfiguration();

        client.init();
        client.init();
        assertEquals(1, configuration.getNbAttempts());

        client.reinit();
        assertEquals(2, configuration.getNbAttempts());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void testAQueryWhichCannotReturnTheIdentifierFailsAtInitialization(boolean alreadyInitialized) throws Exception {
        val configuration = validConfiguration();
        configuration.setDcqlQuery("{\"credentials\":[{\"id\":\"pid\",\"format\":\"dc+sd-jwt\","
            + "\"meta\":{\"vct_values\":[\"urn:eudi:pid:1\"]},\"claims\":[{\"path\":[\"given_name\"]}]}]}");
        if (alreadyInitialized) {
            configuration.init();
        }
        val client = new OpenId4VpClient(configuration);
        client.setCallbackUrl(CALLBACK_URL);
        TestsHelper.expectException(client::init, TechnicalException.class,
            "no SD-JWT VC credential query of the DCQL query can return the claim sub used as profile identifier: "
                + "request it, or configure another profileIdResolver");

        // an identifier which does not come from the query
        configuration.setProfileIdResolver(credentials -> "user");
        client.init(true);
    }

    @Test
    void testAClientWithoutDefaultResolverRequiresOne() throws Exception {
        // as the EUDI wallet client does: no PID attribute is assumed to be a stable identifier
        val configuration = validConfiguration();
        val client = new OpenId4VpClient(configuration) {
            @Override
            protected ProfileIdResolver defaultProfileIdResolver() {
                return null;
            }
        };
        client.setCallbackUrl(CALLBACK_URL);
        TestsHelper.expectException(client::init, TechnicalException.class,
            "no profileIdResolver is configured to identify the user: set one, such as ProfileIdResolver.issuerAndClaim "
                + "with a stable claim requested in the DCQL query");

        configuration.setProfileIdResolver(ProfileIdResolver.issuerAndClaim("sub"));
        client.init(true);
    }

    @Test
    void testTheDefaultResolverReturnsTheWalletUrl() throws Exception {
        val client = validClient();
        client.init();

        val resolver = assertInstanceOf(DefaultAjaxRequestResolver.class, client.getAjaxRequestResolver());
        assertTrue(resolver.isAddRedirectionUrlAsHeader(),
            "without it the redirection action builder is never called and no transaction is ever opened");
    }

    @Test
    void testTheDefaultResolverMustReturnTheWalletUrl() throws Exception {
        val client = validClient();
        client.setAjaxRequestResolver(new DefaultAjaxRequestResolver());

        TestsHelper.expectException(client::init, TechnicalException.class,
            "the addRedirectionUrlAsHeader property of the DefaultAjaxRequestResolver must be true: the wallet URL must be "
                + "returned to the application and the redirection action builder must run to open the transaction");
    }

    @Test
    void testACustomResolverIsAccepted() throws Exception {
        val client = validClient();
        // the check must not forbid another way of handing the wallet URL over, such as a JSON body
        client.setAjaxRequestResolver(new AjaxRequestResolver() {
            @Override
            public boolean isAjax(final CallContext ctx) {
                return false;
            }

            @Override
            public HttpAction buildAjaxResponse(final CallContext ctx, final RedirectionActionBuilder builder) {
                return null;
            }
        });

        client.init();
    }

    @Test
    void testTheX509PrefixNeedsAKeyCarryingACertificateChain() throws Exception {
        val client = validClient();
        // a key created in a JWKS carries no certificate: the x509_san_dns prefix cannot be honoured
        client.getConfiguration().setClientIdPrefix(ClientIdPrefix.X509_SAN_DNS);

        TestsHelper.expectException(client::init, TechnicalException.class,
            "the signing key must carry a certificate chain for the x509_san_dns client identifier prefix: "
                + "load it from a keystore, or from a JWKS holding a x5c member");
    }

    @Test
    void testEveryQueriedFormatNeedsAVerifier() throws Exception {
        val client = validClient();
        // the default SD-JWT VC verifier gone, the query still asks for one
        client.getConfiguration().getCredentialVerifiers().clear();

        TestsHelper.expectException(client::init, TechnicalException.class,
            "credentialVerifier for the format dc+sd-jwt of the credential query pid cannot be null");
    }
}
