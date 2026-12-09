package org.pac4j.oauth.profile.wechat;

import com.github.scribejava.core.exceptions.OAuthException;
import com.github.scribejava.core.model.Response;
import com.github.scribejava.core.oauth.OAuth20Service;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.oauth.client.WechatClient;
import org.pac4j.oauth.config.OAuth20Configuration;
import org.pac4j.oauth.credentials.OAuth20Credentials;
import org.pac4j.scribe.extractors.WechatJsonExtractor;
import org.pac4j.scribe.model.WechatToken;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests WeChat profile creation from an exchanged token with local provider responses.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class WechatProfileCreatorTests {

    private final CallContext ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
    private final WechatClient client = new WechatClient();
    private final OAuth20Configuration config = spy(new OAuth20Configuration());
    private final OAuth20Service service = mock(OAuth20Service.class);
    private final WechatProfileCreator creator = new WechatProfileCreator(config, client);

    @BeforeEach
    void configureService() {
        config.setProfileDefinition(new WechatProfileDefinition());
        doReturn(service).when(config).buildService(ctx, client);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void createsTheProfileFromTheExchangedCredentials(final boolean baseScope) throws Exception {
        val scope = baseScope ? "snsapi_base" : "snsapi_userinfo";
        val credentials = new OAuth20Credentials("sample-code").setAccessToken(OAuth20Credentials.OAuth20AccessToken.from(token(scope)));
        val body = baseScope ? "{\"errcode\":0,\"errmsg\":\"ok\"}" : "{\"openid\":\"sample-id\",\"nickname\":\"Sam\"}";
        when(service.execute(any())).thenReturn(response(body));
        val profile = (WechatProfile) creator.create(ctx, credentials).orElseThrow();
        val path = baseScope ? "auth" : "userinfo";
        verify(service).execute(argThat(request -> request.getUrl().equals("https://api.weixin.qq.com/sns/" + path + "?openid=sample-id")));
        assertEquals("sample-id", profile.getId());
        assertEquals("sample-access", profile.getAccessToken());
        assertEquals("sample-refresh", profile.getRefreshToken());
        assertEquals(baseScope ? null : "Sam", profile.getDisplayName());
    }

    @Test
    void preservesAnEmptyResultFromACustomDefinition() throws Exception {
        val definition = spy(new WechatProfileDefinition());
        config.setProfileDefinition(definition);
        doReturn(null).when(definition).extractUserProfile(anyString());
        when(service.execute(any())).thenReturn(response("{\"errcode\":0}"));
        assertTrue(creator.retrieveUserProfileFromToken(ctx, token("snsapi_base")).isEmpty());
    }

    @Test
    void reportsANegativeProviderError() throws Exception {
        when(service.execute(any())).thenReturn(response("{\"errcode\":-1,\"errmsg\":\"system busy\"}"));
        val error = assertThrows(OAuthException.class, () -> creator.retrieveUserProfileFromToken(ctx, token("snsapi_base")));
        assertTrue(error.getMessage().contains("system busy"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"errcode\":0}", "{\"openid\":\"other-id\"}"})
    void requiresTheUserInformationForTheRequestedOpenid(final String body) throws Exception {
        val credentials = new OAuth20Credentials("sample-code").setAccessToken(
            OAuth20Credentials.OAuth20AccessToken.from(token("snsapi_userinfo")));
        when(service.execute(any())).thenReturn(response(body));
        assertThrows(TechnicalException.class, () -> creator.create(ctx, credentials));
    }

    private static WechatToken token(final String scope) throws Exception {
        val raw = """
            {"access_token":"sample-access","refresh_token":"sample-refresh","openid":"sample-id","unionid":"sample-union","scope":"SCOPE"}
            """.replace("SCOPE", scope);
        return (WechatToken) WechatJsonExtractor.instance().extract(response(raw));
    }

    private static Response response(final String body) {
        return new Response(200, "OK", Map.of(), body);
    }
}
