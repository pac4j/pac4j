package org.pac4j.oidc.config;

import com.nimbusds.jwt.SignedJWT;
import com.nimbusds.oauth2.sdk.auth.ClientSecretPost;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.store.GuavaStore;
import org.pac4j.oidc.client.OidcClient;
import org.pac4j.oidc.metadata.IOidcOpMetadataResolver;

import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.spec.ECGenParameterSpec;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/**
 * Tests the client secret cache of {@link AppleOidcConfiguration}.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public class AppleOidcConfigurationTests {

    @Test
    public void testUsesBuiltInProviderMetadataWithoutDiscovery() throws Exception {
        val config = configuration();
        config.init();
        val metadata = config.getOpMetadataResolver().load();
        assertEquals("https://appleid.apple.com/auth/token", metadata.getTokenEndpointURI().toString());
    }

    @Test
    public void testTokenEndpointUsesRenewedAppleSecret() throws Exception {
        val config = configuration();
        config.init();
        val resolver = config.getOpMetadataResolver();
        val first = assertInstanceOf(ClientSecretPost.class, resolver.getClientAuthenticationTokenEndpoint());
        assertEquals("first", SignedJWT.parse(first.getClientSecret().getValue()).getHeader().getKeyID());

        config.setPrivateKeyID("second");
        config.getStore().remove(config.getClientId());
        val renewed = assertInstanceOf(ClientSecretPost.class, resolver.getClientAuthenticationTokenEndpoint());
        assertEquals("second", SignedJWT.parse(renewed.getClientSecret().getValue()).getHeader().getKeyID());
    }

    @Test
    public void testReinitRefreshesSecretAndDefaultCacheTimeout() throws Exception {
        val config = configuration();
        config.setOpMetadataResolver(mock(IOidcOpMetadataResolver.class));
        config.init();
        assertEquals("first", SignedJWT.parse(config.getSecret()).getHeader().getKeyID());

        config.setPrivateKeyID("second").setTimeout(Duration.ofMinutes(5));
        config.reinit();
        assertEquals("second", SignedJWT.parse(config.getSecret()).getHeader().getKeyID());
        assertEquals(300, ((GuavaStore<?, ?>) config.getStore()).getTimeout());
    }

    @Test
    public void testReinitKeepsOtherClientsInConfiguredStore() throws Exception {
        val config = configuration();
        config.setOpMetadataResolver(mock(IOidcOpMetadataResolver.class));
        val store = new GuavaStore<String, String>(10, 300, TimeUnit.SECONDS);
        config.setStore(store);
        config.init();
        config.getSecret();
        store.set("other-client", "other-value");

        config.setPrivateKeyID("second");
        config.reinit();
        assertEquals("second", SignedJWT.parse(config.getSecret()).getHeader().getKeyID());
        assertSame(store, config.getStore());
        assertEquals("other-value", store.get("other-client").orElseThrow());
    }

    private AppleOidcConfiguration configuration() throws Exception {
        val generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        val config = new AppleOidcConfiguration();
        config.setPrivateKey((ECPrivateKey) generator.generateKeyPair().getPrivate()).setPrivateKeyID("first").setTeamID("team");
        config.setClientId("client").setOidcClient(mock(OidcClient.class));
        return config;
    }
}
