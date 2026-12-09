package org.pac4j.oidc.metadata;

import static org.junit.jupiter.api.Assertions.*;

import com.nimbusds.oauth2.sdk.auth.ClientAuthenticationMethod;
import com.nimbusds.openid.connect.sdk.op.OIDCProviderMetadata;
import lombok.val;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.pac4j.oidc.config.OidcConfiguration;


/**
 * @author Mathias Loesch
 * @since 6.0.4
 */
public class StaticOidcOpMetadataResolverTest extends OidcOpMetadataResolverTestBase {

    @Test
    public void shouldServeInjectedMetadataAtFirstAccessWithoutDiscovery() throws URISyntaxException {
        val config = getOidcConfiguration(null, null);
        val metadata = getOidcProviderMetadata(List.of(ClientAuthenticationMethod.CLIENT_SECRET_POST));
        val resolver = new StaticOidcOpMetadataResolver(config, metadata);
        config.setOpMetadataResolver(resolver);
        assertSame(metadata, config.getOpMetadataResolver().load());
    }

    @Test
    public void shouldInitializeComponentsOnFirstAccess() throws URISyntaxException {
        val config = getOidcConfiguration(null, null);
        val method = ClientAuthenticationMethod.CLIENT_SECRET_POST;
        val metadata = getOidcProviderMetadata(List.of(method));
        assertAll(
            () -> assertNotNull(new StaticOidcOpMetadataResolver(config, metadata).getTokenValidator()),
            () -> assertEquals(method,
                new StaticOidcOpMetadataResolver(config, metadata).getClientAuthenticationTokenEndpoint().getMethod()),
            () -> assertEquals(method,
                new StaticOidcOpMetadataResolver(config, metadata).getClientAuthenticationPAREndpoint().getMethod()));
    }

    @Test
    public void shouldAllowNullDiscoveryURI() throws URISyntaxException {
        OidcConfiguration oidcConfiguration = getOidcConfiguration(Set.of(ClientAuthenticationMethod.CLIENT_SECRET_POST), null);

        StaticOidcOpMetadataResolver staticMetadataResolver = getStaticMetadataResolver(oidcConfiguration,
            List.of(ClientAuthenticationMethod.CLIENT_SECRET_POST));

        OIDCProviderMetadata expectedMetadata = getOidcProviderMetadata(List.of(ClientAuthenticationMethod.CLIENT_SECRET_POST));
        assertEquals(staticMetadataResolver.load().toString(), expectedMetadata.toString());

    }
}
