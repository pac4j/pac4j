package org.pac4j.scribe.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.github.scribejava.core.builder.api.DefaultApi20;
import com.github.scribejava.core.httpclient.HttpClient;
import com.github.scribejava.core.httpclient.HttpClientConfig;
import com.github.scribejava.core.model.OAuthConstants;
import com.github.scribejava.core.model.OAuthRequest;
import com.github.scribejava.core.oauth.AccessTokenRequestParams;
import com.github.scribejava.core.oauth.OAuth20Service;
import com.github.scribejava.core.oauth2.clientauthentication.HttpBasicAuthenticationScheme;
import com.github.scribejava.core.oauth2.clientauthentication.RequestBodyAuthenticationScheme;
import com.github.scribejava.core.pkce.PKCE;
import lombok.val;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.oauth.profile.JsonHelper;

import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Specific OAuth 2 service for Cronofy to send the parameters as a JSON body for the access token.
 *
 * @author Jerome LELEU
 * @since 5.3.1
 */
public class CronofyService extends OAuth20Service {

    /**
     * <p>Constructor for CronofyService.</p>
     *
     * @param api a {@link DefaultApi20} object
     * @param apiKey a {@link String} object
     * @param apiSecret a {@link String} object
     * @param callback a {@link String} object
     * @param defaultScope a {@link String} object
     * @param responseType a {@link String} object
     * @param debugStream a {@link OutputStream} object
     * @param userAgent a {@link String} object
     * @param httpClientConfig a {@link HttpClientConfig} object
     * @param httpClient a {@link HttpClient} object
     */
    public CronofyService(final DefaultApi20 api, final String apiKey, final String apiSecret, final String callback,
                          final String defaultScope, final String responseType, final OutputStream debugStream,
                          final String userAgent, final HttpClientConfig httpClientConfig, final HttpClient httpClient) {
        super(api, apiKey, apiSecret, callback, defaultScope, responseType, debugStream, userAgent, httpClientConfig, httpClient);
    }

    /** {@inheritDoc} */
    @Override
    protected OAuthRequest createAccessTokenRequest(final AccessTokenRequestParams params) {
        val api = getApi();
        val request = new OAuthRequest(api.getAccessTokenVerb(), api.getAccessTokenEndpoint());

        final Map<String, String> map = new HashMap<>();
        map.put(OAuthConstants.CLIENT_ID, getApiKey());
        map.put(OAuthConstants.CLIENT_SECRET, getApiSecret());
        map.put(OAuthConstants.GRANT_TYPE, OAuthConstants.AUTHORIZATION_CODE);
        map.put(OAuthConstants.CODE, params.getCode());
        map.put(OAuthConstants.REDIRECT_URI, getCallback());
        if (params.getPkceCodeVerifier() != null) {
            map.put(PKCE.PKCE_CODE_VERIFIER_PARAM, params.getPkceCodeVerifier());
        }
        final String json;
        try {
            json = JsonHelper.getMapper().writeValueAsString(map);
        } catch (final JsonProcessingException e) {
            throw new TechnicalException(e);
        }
        request.setPayload(json);

        request.addHeader("Content-Type", "application/json; charset=utf-8");

        logRequestWithParams("access token", request);
        return request;
    }

    /** {@inheritDoc} */
    @Override
    protected OAuthRequest createRefreshTokenRequest(final String refreshToken, final String scope) {
        val request = super.createRefreshTokenRequest(refreshToken, scope);
        if (getApi().getClientAuthentication() == HttpBasicAuthenticationScheme.instance()) {
            request.getHeaders().remove(OAuthConstants.HEADER);
            RequestBodyAuthenticationScheme.instance().addClientAuthentication(request, getApiKey(), getApiSecret());
        }
        return request;
    }
}
