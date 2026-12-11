package org.pac4j.scribe.service;

import java.io.IOException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

import org.pac4j.scribe.builder.api.WechatApi20;

import com.github.scribejava.core.builder.api.DefaultApi20;
import com.github.scribejava.core.httpclient.HttpClient;
import com.github.scribejava.core.httpclient.HttpClientConfig;
import com.github.scribejava.core.model.OAuth2AccessToken;
import com.github.scribejava.core.model.OAuthAsyncRequestCallback;
import com.github.scribejava.core.model.OAuthRequest;
import com.github.scribejava.core.oauth.OAuth20Service;

/**
 * Adds WeChat's application parameters to token requests.
 *
 * @author zhangzhenli
 * @since 3.1.0
 */
public class WechatService extends OAuth20Service {

    /**
     * Default constructor
     *
     * @param api    OAuth2.0 api information
     * @param apiKey the API key
     * @param apiSecret the API secret
     * @param callback the callback URL
     * @param scope the scope
     * @param responseType the response type
     * @param userAgent the user agent
     * @param httpClientConfig the HTTP client configuration
     * @param httpClient  the HTTP client
     */
    public WechatService(DefaultApi20 api, String apiKey, String apiSecret, String callback, String scope,
            String responseType, String userAgent, HttpClientConfig httpClientConfig, HttpClient httpClient) {
        super(api, apiKey, apiSecret, callback, scope, responseType, null, userAgent, httpClientConfig, httpClient);
    }

    /** {@inheritDoc} */
    @Override
    protected OAuth2AccessToken sendAccessTokenRequestSync(final OAuthRequest request)
        throws IOException, InterruptedException, ExecutionException {
        addClientAuthentication(request);
        return super.sendAccessTokenRequestSync(request);
    }

    /** {@inheritDoc} */
    @Override
    protected Future<OAuth2AccessToken> sendAccessTokenRequestAsync(final OAuthRequest request,
                                                                   final OAuthAsyncRequestCallback<OAuth2AccessToken> callback) {
        addClientAuthentication(request);
        return super.sendAccessTokenRequestAsync(request, callback);
    }

    private void addClientAuthentication(final OAuthRequest request) {
        request.addParameter(WechatApi20.APPID, getApiKey());
        request.addParameter(WechatApi20.SECRET, getApiSecret());
    }
}
