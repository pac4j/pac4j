package org.pac4j.oauth.profile.qq;

import com.github.scribejava.core.model.OAuthRequest;
import com.github.scribejava.core.model.Response;
import com.github.scribejava.core.model.Verb;
import com.github.scribejava.core.oauth.OAuth20Service;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.exception.HttpCommunicationException;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.oauth.client.QQClient;
import org.pac4j.oauth.config.OAuth20Configuration;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests QQ profile creation using local OpenID and profile responses.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class QQProfileCreatorTests {

    private static final String OPENID_RESPONSE = "callback({\"openid\":\"sample-id\"});";
    private final CallContext ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
    private final QQClient client = new QQClient();
    private final OAuth20Configuration config = spy(new OAuth20Configuration());
    private final QQProfileDefinition definition = spy(new QQProfileDefinition());
    private final OAuth20Service service = mock(OAuth20Service.class);
    private final QQProfileCreator creator = new QQProfileCreator(config, client);
    private final TokenCredentials credentials = new TokenCredentials("sample-token");

    @BeforeEach
    void configureService() {
        config.setKey("key").setProfileDefinition(definition);
        doReturn(service).when(config).buildService(ctx, client);
    }

    @Test
    void honorsTheProfileVerbAfterTheOpenidRequest() throws Exception {
        when(definition.getProfileVerb()).thenReturn(Verb.POST);
        when(service.execute(any())).thenReturn(response(OPENID_RESPONSE), response("{\"ret\":0}"));
        val profile = (QQProfile) creator.create(ctx, credentials).orElseThrow();
        val requests = ArgumentCaptor.forClass(OAuthRequest.class);
        verify(service, times(2)).execute(requests.capture());
        assertEquals(Verb.GET, requests.getAllValues().getFirst().getVerb());
        assertEquals(Verb.POST, requests.getAllValues().getLast().getVerb());
        assertEquals("sample-id", profile.getId());
        assertEquals("sample-token", profile.getAccessToken());
    }

    @Test
    void returnsEmptyWhenTheDefinitionDoesNotProduceAProfile() throws Exception {
        doReturn(null).when(definition).extractUserProfile(anyString());
        when(service.execute(any())).thenReturn(response(OPENID_RESPONSE), response("{\"ret\":0}"));
        assertTrue(creator.create(ctx, credentials).isEmpty());
    }

    @Test
    void reportsTheProviderErrorCode() throws Exception {
        when(service.execute(any())).thenReturn(response(OPENID_RESPONSE), response("{\"ret\":1002,\"msg\":\"Unavailable\"}"));
        val error = assertThrows(TechnicalException.class, () -> creator.create(ctx, credentials));
        assertTrue(error.getMessage().contains("1002"));
        verify(definition, never()).newProfile();
    }

    @Test
    void requiresAnExplicitSuccessfulProfileResponse() throws Exception {
        when(service.execute(any())).thenReturn(response(OPENID_RESPONSE), response("{}"));
        assertThrows(TechnicalException.class, () -> creator.create(ctx, credentials));
        verify(definition, never()).newProfile();
    }

    @Test
    void reportsAnEmptyOpenidResponse() throws Exception {
        when(service.execute(any())).thenReturn(response(null));
        assertThrows(HttpCommunicationException.class, () -> creator.create(ctx, credentials));
        verify(service).execute(any());
    }

    private static Response response(final String body) {
        return new Response(200, "OK", Map.of(), body);
    }
}
