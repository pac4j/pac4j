package org.pac4j.scribe.service;

import com.github.scribejava.core.builder.ServiceBuilder;
import com.github.scribejava.core.httpclient.HttpClient;
import com.github.scribejava.core.model.OAuthRequest;
import com.github.scribejava.core.model.Parameter;
import com.github.scribejava.core.model.Response;
import com.github.scribejava.core.model.Verb;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.pac4j.scribe.builder.api.WechatApi20;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests the WeChat requests delivered to ScribeJava's HTTP client.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class WechatServiceTests {

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void sendsOnlyTheSignedProfileRequest(final boolean async) throws Exception {
        val http = mock(HttpClient.class);
        val service = new ServiceBuilder("app").apiSecret("secret").httpClient(http).build(WechatApi20.instance());
        val request = new OAuthRequest(Verb.GET, "https://api.weixin.qq.com/sns/userinfo?openid=account");
        service.signRequest("sample", request);
        val url = request.getCompleteUrl();

        if (async) {
            service.execute(request, null, Response::getBody);
            verify(http).executeAsync(any(), anyMap(), eq(Verb.GET), eq(url), any(byte[].class), isNull(), any());
        } else {
            service.execute(request);
            verify(http).execute(any(), anyMap(), eq(Verb.GET), eq(url), any(byte[].class));
        }
        assertEquals(url, request.getCompleteUrl());
    }

    @Test
    void keepsApplicationCredentialsOnTokenExchanges() throws Exception {
        val http = mock(HttpClient.class);
        val response = new Response(200, "OK", Map.of(), "{\"access_token\":\"sample\",\"openid\":\"account\"}");
        when(http.execute(any(), anyMap(), eq(Verb.GET), anyString(), any(byte[].class))).thenReturn(response);
        val service = new ServiceBuilder("app").apiSecret("secret").httpClient(http).build(WechatApi20.instance());
        service.getAccessToken("sample-code");
        service.refreshAccessToken("sample-refresh");

        val urls = ArgumentCaptor.forClass(String.class);
        verify(http, times(2)).execute(any(), anyMap(), eq(Verb.GET), urls.capture(), any(byte[].class));
        for (val url : urls.getAllValues()) {
            val params = new OAuthRequest(Verb.GET, url).getQueryStringParams();
            assertTrue(params.contains(new Parameter("appid", "app")));
            assertTrue(params.contains(new Parameter("secret", "secret")));
        }
    }
}
