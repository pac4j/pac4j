package org.pac4j.oidc.config;

import lombok.*;
import lombok.experimental.Accessors;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.util.HttpUtils;
import org.pac4j.oidc.metadata.AzureAdOpMetadataResolver;
import org.pac4j.oidc.metadata.OidcOpMetadataResolver;
import org.pac4j.oidc.util.OidcConstants;

/**
 * Microsoft Azure AD v2 OpenID Connect configuration.
 *
 * @author Charley Wu
 * @since 5.0.0
 */
@ToString(callSuper = true)
@Getter
@Setter
@Accessors(chain = true)
@AllArgsConstructor
public class AzureAd2OidcConfiguration extends OidcConfiguration {

    /** AzureAd tenant **/
    private String tenant;

    /**
     * <p>Constructor for AzureAd2OidcConfiguration.</p>
     */
    public AzureAd2OidcConfiguration() {
    }

    /** {@inheritDoc} */
    @Override
    protected void internalInit(final boolean forceReinit) {
        if (StringUtils.isBlank(getTenant())){
            // default value
            setTenant("common");
        }

        super.internalInit(forceReinit);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected OidcOpMetadataResolver createNewOpMetadataResolver(){
        val resolver = new AzureAdOpMetadataResolver(this);
        resolver.init();
        return resolver;
    }

    @Override
    public String getDiscoveryURI() {
        val configuredURI = super.getDiscoveryURI();
        if (StringUtils.isNotBlank(configuredURI)) {
            return configuredURI;
        }
        return "https://login.microsoftonline.com/" + getTenant() + "/v2.0/.well-known/openid-configuration";
    }

    /**
     * <p>makeOauth2TokenRequest.</p>
     *
     * @param refreshToken a {@link String} object
     * @return a {@link String} object
     */
    public String makeOauth2TokenRequest(String refreshToken) {
        var scope = this.getScope();
        if (StringUtils.isBlank(scope)){
            // default values
            scope = "openid profile email";
        }
        val payload = HttpUtils.encodeQueryParam("client_id",this.getClientId())
            + "&" + HttpUtils.encodeQueryParam(OidcConstants.CLIENT_SECRET, this.getSecret())
            + "&" + HttpUtils.encodeQueryParam("grant_type","refresh_token")
            + "&" + HttpUtils.encodeQueryParam("refresh_token",refreshToken)
            + "&" + HttpUtils.encodeQueryParam("tenant", this.getTenant())
            + "&" + HttpUtils.encodeQueryParam("scope", scope);

        return payload;
    }
}
