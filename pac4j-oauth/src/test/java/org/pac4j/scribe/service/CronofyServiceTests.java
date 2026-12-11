package org.pac4j.scribe.service;

import com.github.scribejava.core.builder.ServiceBuilder;
import com.github.scribejava.core.httpclient.HttpClient;
import com.github.scribejava.core.model.Parameter;
import com.github.scribejava.core.model.ParameterList;
import com.github.scribejava.core.model.Response;
import com.github.scribejava.core.model.Verb;
import com.github.scribejava.core.oauth.AccessTokenRequestParams;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.pac4j.oauth.profile.JsonHelper;
import org.pac4j.scribe.builder.api.CronofyApi20;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests the Cronofy code exchange and refresh requests built by ScribeJava.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class CronofyServiceTests {

    @Test
    void includesTheRequestedPkceVerifierInTheJsonExchange() {
        val api = new CronofyApi20(null);
        val service = (CronofyService) new ServiceBuilder("app").apiSecret("secret").callback("https://app.example/callback")
            .defaultScope("read_free_busy").httpClient(mock(HttpClient.class)).build(api);
        val plain = service.createAccessTokenRequest(AccessTokenRequestParams.create("sample-code"));
        val verified = service.createAccessTokenRequest(AccessTokenRequestParams.create("sample-code").pkceCodeVerifier("sample-verifier"));
        val json = JsonHelper.getFirstNode(verified.getStringPayload());
        assertEquals("sample-verifier", json.get("code_verifier").asText());
        assertEquals("sample-code", json.get("code").asText());
        assertEquals("application/json; charset=utf-8", verified.getHeaders().get("Content-Type"));
        val ordinary = JsonHelper.getFirstNode(plain.getStringPayload());
        assertFalse(ordinary.has("code_verifier"));
        assertFalse(ordinary.has("scope"));
    }

    @Test
    void sendsClientCredentialsInTheRefreshForm() throws Exception {
        val http = mock(HttpClient.class);
        val api = new CronofyApi20("de");
        val response = new Response(200, "OK", Map.of(), "{\"access_token\":\"sample\"}");
        when(http.execute(any(), anyMap(), eq(Verb.POST), eq(api.getRefreshTokenEndpoint()), any(byte[].class))).thenReturn(response);
        val service = new ServiceBuilder("app").apiSecret("secret").httpClient(http).build(api);
        service.refreshAccessToken("sample-refresh", "read_events");

        val payload = ArgumentCaptor.forClass(byte[].class);
        verify(http).execute(any(), argThat(headers -> !headers.containsKey("Authorization")), eq(Verb.POST),
            eq(api.getRefreshTokenEndpoint()), payload.capture());
        val form = new ParameterList();
        form.addQuerystring(new String(payload.getValue(), StandardCharsets.UTF_8));
        assertEquals(5, form.size());
        assertTrue(form.contains(new Parameter("client_id", "app")));
        assertTrue(form.contains(new Parameter("client_secret", "secret")));
        assertTrue(form.contains(new Parameter("refresh_token", "sample-refresh")));
        assertTrue(form.contains(new Parameter("grant_type", "refresh_token")));
        assertTrue(form.contains(new Parameter("scope", "read_events")));
    }
}
