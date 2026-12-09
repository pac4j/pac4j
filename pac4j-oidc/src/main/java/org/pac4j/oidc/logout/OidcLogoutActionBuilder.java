package org.pac4j.oidc.logout;

import com.nimbusds.oauth2.sdk.util.URIUtils;
import com.nimbusds.oauth2.sdk.util.URLUtils;
import com.nimbusds.openid.connect.sdk.LogoutRequest;
import lombok.Getter;
import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.exception.http.ForbiddenAction;
import org.pac4j.core.exception.http.RedirectionAction;
import org.pac4j.core.http.ajax.AjaxRequestResolver;
import org.pac4j.core.http.ajax.DefaultAjaxRequestResolver;
import org.pac4j.core.logout.LogoutActionBuilder;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.core.util.HttpActionHelper;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.oidc.config.OidcConfiguration;
import org.pac4j.oidc.exceptions.OidcException;
import org.pac4j.oidc.profile.OidcProfile;
import org.pac4j.oidc.util.OidcConstants;
import org.pac4j.oidc.util.OidcProtocolMessages;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Optional;

/**
 * Logout action builder for OpenID Connect.
 *
 * @author Jerome Leleu
 * @since 2.0.0
 */
public class OidcLogoutActionBuilder implements LogoutActionBuilder {

    protected OidcConfiguration configuration;

    @Getter
    private AjaxRequestResolver ajaxRequestResolver = new DefaultAjaxRequestResolver();

    /**
     * <p>Constructor for OidcLogoutActionBuilder.</p>
     *
     * @param configuration a {@link OidcConfiguration} object
     */
    public OidcLogoutActionBuilder(final OidcConfiguration configuration) {
        CommonHelper.assertNotNull("configuration", configuration);
        this.configuration = configuration;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<RedirectionAction> getLogoutAction(final CallContext ctx, final UserProfile currentProfile, final String targetUrl) {
        if (!(currentProfile instanceof OidcProfile profile)) {
            return Optional.empty();
        }
        val logoutUrl = configuration.findLogoutUrl();
        if (StringUtils.isBlank(logoutUrl)) {
            return Optional.empty();
        }

        final String endSessionUrl;
        try {
            val endpoint = new URI(logoutUrl);
            val redirectUri = StringUtils.isNotBlank(targetUrl) ? new URI(targetUrl) : null;
            endSessionUrl = buildEndSessionUrl(endpoint, profile, redirectUri);
        } catch (final URISyntaxException e) {
            throw new OidcException(e);
        }

        val webContext = ctx.webContext();
        if (ajaxRequestResolver.isAjax(ctx)) {
            ctx.sessionStore().set(webContext, Pac4jConstants.REQUESTED_URL, null);
            webContext.setResponseHeader(HttpConstants.LOCATION_HEADER, endSessionUrl);
            throw new ForbiddenAction();
        }

        OidcProtocolMessages.sentToBrowser("logout URL: " + endSessionUrl);
        return Optional.of(HttpActionHelper.buildRedirectUrlAction(webContext, endSessionUrl));
    }

    private String buildEndSessionUrl(final URI endpoint, final OidcProfile profile, final URI redirectUri) {
        val logoutRequest = new LogoutRequest(endpoint, profile.getIdToken(), redirectUri, null);
        // Parse the raw endpoint query so an encoded separator remains part of its parameter value.
        val params = URLUtils.parseParameters(endpoint.getRawQuery());
        params.putAll(logoutRequest.toParameters());
        if (params.containsKey("post_logout_redirect_uri") && !params.containsKey("id_token_hint")) {
            val clientId = configuration.getClientId();
            if (StringUtils.isNotBlank(clientId)) {
                params.putIfAbsent(OidcConstants.CLIENT_ID, List.of(clientId));
            }
        }
        val query = URLUtils.serializeParameters(params);
        return URIUtils.getBaseURI(endpoint) + (query.isEmpty() ? Pac4jConstants.EMPTY_STRING : "?" + query);
    }

    /**
     * <p>Setter for the field <code>ajaxRequestResolver</code>.</p>
     *
     * @param ajaxRequestResolver a {@link AjaxRequestResolver} object
     */
    public void setAjaxRequestResolver(final AjaxRequestResolver ajaxRequestResolver) {
        CommonHelper.assertNotNull("ajaxRequestResolver", ajaxRequestResolver);
        this.ajaxRequestResolver = ajaxRequestResolver;
    }
}
