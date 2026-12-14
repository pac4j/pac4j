package org.pac4j.scribe.builder.api;

import com.github.scribejava.core.builder.ServiceBuilder;
import com.github.scribejava.core.builder.api.DefaultApi20;
import com.github.scribejava.core.httpclient.HttpClient;
import com.github.scribejava.core.model.OAuthRequest;
import com.github.scribejava.core.model.Parameter;
import com.github.scribejava.core.model.Response;
import com.github.scribejava.core.model.Verb;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.mockito.ArgumentCaptor;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests the authorization URLs and token requests built by provider-specific Scribe APIs.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class ProviderApi20Tests {

    private static final String CALLBACK = "https://app.example/callback/client_id";

    @Test
    void stravaUsesTheApprovalPromptParameter() {
        val url = new StravaApi20("force").getAuthorizationUrl("code", "app", CALLBACK, null, null, null);
        assertEquals(List.of("force"), values(url, "approval_prompt"));
    }

    @Test
    void stravaPreservesTheApprovalPromptFromAdditionalParameters() {
        val params = Map.of("approval_prompt", "force");
        val url = new StravaApi20("auto").getAuthorizationUrl("code", "app", CALLBACK, null, null, params);
        assertEquals(List.of("force"), values(url, "approval_prompt"));
    }

    @Test
    void stravaAcceptsReadOnlyAdditionalParameters() {
        val params = Map.of("locale", "en");
        val strava = new StravaApi20("auto").getAuthorizationUrl("code", "app", CALLBACK, null, null, params);
        assertEquals(List.of("en"), values(strava, "locale"));
    }

    @Test
    void paypalAcceptsReadOnlyAdditionalParameters() {
        val params = Map.of("locale", "en");
        val paypal = new PayPalApi20().getAuthorizationUrl("code", "app", CALLBACK, null, null, params);
        assertEquals(List.of("en"), values(paypal, "locale"));
        assertFalse(values(paypal, "nonce").getFirst().isEmpty());
    }

    @Test
    void wechatPreservesTheValuesAndNamesOfOtherParameters() {
        val url = WechatApi20.instance().getAuthorizationUrl("code", "client_id_demo", CALLBACK, "snsapi_base",
            "state_client_id", Map.of("client_id_hint", "client_id"));
        assertAll(
            () -> assertEquals(List.of("client_id_demo"), values(url, "appid")),
            () -> assertEquals(List.of(CALLBACK), values(url, "redirect_uri")),
            () -> assertEquals(List.of("state_client_id"), values(url, "state")),
            () -> assertEquals(List.of("client_id"), values(url, "client_id_hint")));
    }

    @Test
    @ResourceLock(Resources.LOCALE)
    void wechatSelectsQrLoginIndependentOfLocale() {
        val previous = Locale.getDefault();
        val display = Locale.getDefault(Locale.Category.DISPLAY);
        val format = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"));
            val url = WechatApi20.instance().getAuthorizationUrl("code", "app", CALLBACK, "snsapi_login", null, null);
            assertEquals("/connect/qrconnect", URI.create(url).getPath());
        } finally {
            Locale.setDefault(previous);
            Locale.setDefault(Locale.Category.DISPLAY, display);
            Locale.setDefault(Locale.Category.FORMAT, format);
        }
    }

    @Test
    void qqSendsOnlyTheGrantBeingRequested() throws Exception {
        checkTokenRequests(QQApi20.instance(), "access_token=sample");
    }

    @Test
    void wechatSendsOnlyTheGrantBeingRequested() throws Exception {
        checkTokenRequests(WechatApi20.instance(), "{\"access_token\":\"sample\",\"openid\":\"account\",\"unionid\":\"user\"}");
    }

    private static void checkTokenRequests(final DefaultApi20 api, final String response) throws Exception {
        val http = mock(HttpClient.class);
        when(http.execute(any(), anyMap(), eq(Verb.GET), anyString(), any(byte[].class)))
            .thenReturn(new Response(200, "OK", Map.of(), response));
        val service = new ServiceBuilder("app").apiSecret("secret").httpClient(http).build(api);
        service.getAccessToken("sample-code");
        service.refreshAccessToken("sample-refresh");
        val urls = ArgumentCaptor.forClass(String.class);
        verify(http, times(2)).execute(any(), anyMap(), eq(Verb.GET), urls.capture(), any(byte[].class));
        val exchange = urls.getAllValues().getFirst();
        val refresh = urls.getAllValues().getLast();
        assertAll(
            () -> assertEquals(List.of("authorization_code"), values(exchange, "grant_type")),
            () -> assertEquals(List.of("refresh_token"), values(refresh, "grant_type")));
    }

    private static List<String> values(final String url, final String name) {
        return new OAuthRequest(Verb.GET, url).getQueryStringParams().getParams().stream()
            .filter(parameter -> name.equals(parameter.getKey())).map(Parameter::getValue).toList();
    }
}
