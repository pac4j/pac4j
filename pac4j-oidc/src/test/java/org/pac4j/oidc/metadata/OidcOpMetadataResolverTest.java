package org.pac4j.oidc.metadata;

import com.nimbusds.oauth2.sdk.auth.ClientAuthentication;
import com.nimbusds.oauth2.sdk.auth.ClientAuthenticationMethod;
import com.nimbusds.oauth2.sdk.auth.JWTAuthentication;
import com.nimbusds.oauth2.sdk.id.JWTID;
import com.nimbusds.openid.connect.sdk.op.OIDCProviderMetadata;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pac4j.core.config.properties.JwksProperties;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.oidc.config.OidcConfiguration;
import org.pac4j.oidc.config.method.ClientSecretJwtClientAuthnMethodConfig;
import org.pac4j.oidc.config.method.PrivateKeyJwtClientAuthnMethodConfig;
import org.pac4j.test.web.WebServer;

import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * @author Mathias Loesch
 * @since 6.0.0
 */
public class OidcOpMetadataResolverTest extends OidcOpMetadataResolverTestBase {

    @Test
    public void shouldUseConfiguredTimeoutsForTheMetadataChangeCheck() throws Exception {
        var releaseResponse = new CountDownLatch(1);
        var server = new WebServer(0) {
            @Override
            public Response serve(final IHTTPSession session) {
                try {
                    releaseResponse.await(5, TimeUnit.SECONDS);
                } catch (final InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return newFixedLengthResponse("done");
            }
        };
        var executor = Executors.newSingleThreadExecutor();
        server.start();
        try {
            var config = getOidcConfiguration(null, "http://localhost:" + server.getListeningPort() + "/discovery");
            config.setReadTimeout(100);
            var resolver = new OidcOpMetadataResolver(config);
            assertTrue(executor.submit(resolver::hasChanged).get(2, TimeUnit.SECONDS));
        } finally {
            releaseResponse.countDown();
            executor.shutdownNow();
            server.stop();
        }
    }

    @Test
    public void shouldKeepPreviousConfigurationWhenValidatorCreationFails() throws URISyntaxException {
        var configuration = getOidcConfiguration(null, null);
        var initial = getOidcProviderMetadata(List.of(ClientAuthenticationMethod.CLIENT_SECRET_BASIC));
        var replacement = getOidcProviderMetadata(List.of(ClientAuthenticationMethod.CLIENT_SECRET_POST));
        replacement.setIDTokenJWSAlgs(List.of());
        var responses = new ArrayDeque<>(List.of(initial, replacement));
        var resolver = new OidcOpMetadataResolver(configuration) {
            @Override
            protected OIDCProviderMetadata retrieveMetadata() {
                return responses.remove();
            }
        };
        resolver.init();
        var validator = resolver.getTokenValidator();

        assertThrows(TechnicalException.class, resolver::reinit);
        assertAll(
            () -> assertSame(initial, resolver.load()),
            () -> assertSame(validator, resolver.getTokenValidator()),
            () -> assertEquals(ClientAuthenticationMethod.CLIENT_SECRET_BASIC, resolver.getClientAuthenticationTokenEndpoint().getMethod()),
            () -> assertEquals(ClientAuthenticationMethod.CLIENT_SECRET_BASIC, resolver.getClientAuthenticationPAREndpoint().getMethod()));
    }

    @Test
    public void shouldUseFirstServerSupportedAuthMethod() throws URISyntaxException {
        OidcConfiguration configuration = getOidcConfiguration(null, "test");

        OidcOpMetadataResolver metadataResolver = getStaticMetadataResolver(configuration,
            List.of(ClientAuthenticationMethod.CLIENT_SECRET_POST, ClientAuthenticationMethod.CLIENT_SECRET_BASIC));

        assertEquals(ClientAuthenticationMethod.CLIENT_SECRET_POST, metadataResolver.getClientAuthenticationTokenEndpoint().getMethod());
    }

    @Test
    public void shouldRespectClientSupportedAuthMethod() throws URISyntaxException {
        OidcConfiguration configuration = getOidcConfiguration(Set.of(ClientAuthenticationMethod.CLIENT_SECRET_BASIC), "test");

        OidcOpMetadataResolver metadataResolver = getStaticMetadataResolver(configuration,
            List.of(ClientAuthenticationMethod.PRIVATE_KEY_JWT, ClientAuthenticationMethod.CLIENT_SECRET_BASIC));

        assertEquals(ClientAuthenticationMethod.CLIENT_SECRET_BASIC, metadataResolver.getClientAuthenticationTokenEndpoint().getMethod());
    }

    @Test
    public void shouldFailInCaseOfNoCommonAuthMethod() throws URISyntaxException {
        OidcConfiguration oidcConfiguration = getOidcConfiguration(Set.of(ClientAuthenticationMethod.CLIENT_SECRET_BASIC), "test");

        try {
            getStaticMetadataResolver(oidcConfiguration, List.of(ClientAuthenticationMethod.CLIENT_SECRET_POST));
            fail("TechnicalException expected");
        } catch (TechnicalException e) {
            assertEquals("None of the Token endpoint provider metadata authentication methods are supported: [client_secret_post]",
                e.getMessage());
        }
    }

    @Test
    public void testExpiredPrivateKeyJwtIsRenewed(@TempDir Path tempDir) throws Exception {

        OidcConfiguration configuration = getOidcConfiguration(Set.of(ClientAuthenticationMethod.PRIVATE_KEY_JWT), "test");

        var jwks = new JwksProperties(tempDir.resolve("client-auth.jwks").toString());
        var privateKeyJwtConfig = new PrivateKeyJwtClientAuthnMethodConfig(jwks);
        // Sets validity to 2 seconds
        privateKeyJwtConfig.setValidity(2L);

        // Disable clock skew for faster test
        privateKeyJwtConfig.setKeyClockSkew(0);
        configuration.setPrivateKeyJwtClientAuthnMethodConfig(privateKeyJwtConfig);

        OidcOpMetadataResolver metadataResolver = getStaticMetadataResolverWithTokenEndPoint(configuration,
            List.of(ClientAuthenticationMethod.PRIVATE_KEY_JWT));

        ClientAuthentication authentication = metadataResolver.getClientAuthenticationTokenEndpoint();
        var tokenId = assertTokenEndpointAudience(authentication);
        var parId = assertTokenEndpointAudience(metadataResolver.getClientAuthenticationPAREndpoint());
        ClientAuthentication authenticationBeforeExp = metadataResolver.getClientAuthenticationTokenEndpoint();
        // Gets client auth 2 times, must be the same
        assertEquals(authentication, authenticationBeforeExp);

        Thread.sleep(2200);
        ClientAuthentication authenticationAfterExp = metadataResolver.getClientAuthenticationTokenEndpoint();
        assertNotEquals(tokenId, assertTokenEndpointAudience(authenticationAfterExp));
        assertNotEquals(parId, assertTokenEndpointAudience(metadataResolver.getClientAuthenticationPAREndpoint()));
        // After Expiration the token must be recreated
        assertNotEquals(authentication, authenticationAfterExp);
        Thread.sleep(500);
        // After smaller timeout the token should be the same
        ClientAuthentication authenticationAfterExp2 = metadataResolver.getClientAuthenticationTokenEndpoint();
        assertEquals(authenticationAfterExp, authenticationAfterExp2);
    }

    @Test
    public void shouldCreateFreshClientSecretAssertionsForTheTokenEndpoint() throws URISyntaxException {
        var configuration = getOidcConfiguration(Set.of(ClientAuthenticationMethod.CLIENT_SECRET_JWT), null);
        configuration.setSecret("12345678901234567890123456789012");
        configuration.setClientSecretJwtClientAuthnMethodConfig(new ClientSecretJwtClientAuthnMethodConfig());
        var resolver = getStaticMetadataResolverWithTokenEndPoint(configuration, List.of(ClientAuthenticationMethod.CLIENT_SECRET_JWT));

        var tokenId = assertTokenEndpointAudience(resolver.getClientAuthenticationTokenEndpoint());
        var parId = assertTokenEndpointAudience(resolver.getClientAuthenticationPAREndpoint());
        assertNotEquals(tokenId, assertTokenEndpointAudience(resolver.getClientAuthenticationTokenEndpoint()));
        assertNotEquals(parId, assertTokenEndpointAudience(resolver.getClientAuthenticationPAREndpoint()));
    }

    private JWTID assertTokenEndpointAudience(final ClientAuthentication authentication) {
        var jwt = assertInstanceOf(JWTAuthentication.class, authentication);
        assertEquals(ISSUER + "/token", jwt.getClientAssertion().getPayload().toJSONObject().get("aud"));
        return jwt.getJWTAuthenticationClaimsSet().getJWTID();
    }
}
