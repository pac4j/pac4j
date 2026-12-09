package org.pac4j.oauth.profile.facebook;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.github.scribejava.apis.FacebookApi;
import com.github.scribejava.core.model.Response;
import com.github.scribejava.core.model.Verb;
import com.github.scribejava.core.oauth.OAuth20Service;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.exception.HttpCommunicationException;
import org.pac4j.oauth.client.FacebookClient;
import org.pac4j.oauth.profile.OAuth20Profile;
import org.pac4j.oauth.profile.definition.OAuthProfileDefinition;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.Closeable;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests Facebook profile creation and the optional extended-token exchange.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class FacebookProfileCreatorTests {

    private final CallContext ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
    private final FacebookClient client = new FacebookClient();
    private final FacebookConfiguration config = spy(new FacebookConfiguration());
    private final OAuth20Service service = mock(OAuth20Service.class);
    private final FacebookProfileCreator creator = new FacebookProfileCreator(config, client);
    private final TokenCredentials credentials = new TokenCredentials("sample-short");

    @BeforeEach
    void setUpService() {
        config.setKey("key").setSecret("sample-secret").setApi(FacebookApi.instance());
        config.setProfileDefinition(new FacebookProfileDefinition());
        config.setRequiresExtendedToken(true);
        doReturn(service).when(config).buildService(ctx, client);
    }

    @Test
    void restoresTheInterruptDuringExchange() throws Exception {
        val interruption = new InterruptedException("exchange interrupted");
        when(service.execute(any())).thenReturn(profileResponse()).thenThrow(interruption);
        try {
            val error = assertThrows(HttpCommunicationException.class, () -> creator.create(ctx, credentials));
            assertTrue(Thread.currentThread().isInterrupted());
            assertSame(interruption, error.getCause());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void closesTheResponseAfterReadingTheExtendedToken() throws Exception {
        val resource = mock(Closeable.class);
        val body = "{\"access_token\":\"sample-extended\",\"token_type\":\"bearer\"}";
        val stream = new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8));
        when(service.execute(any())).thenReturn(profileResponse(), new Response(200, "OK", Map.of(), stream, resource));
        val profile = (FacebookProfile) creator.create(ctx, credentials).orElseThrow();
        assertEquals("sample-extended", profile.getAccessToken());
        verify(resource).close();
    }

    @Test
    void keepsTheShortTokenAndLogsOnlyTheStatusWhenTheExchangeFails() throws Exception {
        val logger = (Logger) LoggerFactory.getLogger(FacebookProfileCreator.class);
        val level = logger.getLevel();
        val additive = logger.isAdditive();
        val messages = new ListAppender<ILoggingEvent>();
        messages.start();
        logger.setAdditive(false);
        logger.setLevel(Level.DEBUG);
        logger.addAppender(messages);
        try {
            val resource = mock(Closeable.class);
            val body = "sample-provider-response";
            val stream = spy(new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));
            when(service.execute(any())).thenReturn(profileResponse(), new Response(503, "Unavailable", Map.of(), stream, resource));
            val profile = (FacebookProfile) creator.create(ctx, credentials).orElseThrow();
            assertEquals("sample-short", profile.getAccessToken());
            val output = messages.list.stream().map(ILoggingEvent::getFormattedMessage).toList().toString();
            assertAll(() -> assertTrue(output.contains("503")),
                () -> assertFalse(output.contains("sample-short")),
                () -> assertFalse(output.contains("sample-secret")),
                () -> assertFalse(output.contains(body)),
                () -> verify(stream).close(),
                () -> verify(resource).close());
        } finally {
            logger.detachAppender(messages);
            logger.setLevel(level);
            logger.setAdditive(additive);
            messages.stop();
        }
    }

    @Test
    void honorsTheConfiguredProfileDefinition() throws Exception {
        val definition = mock(OAuthProfileDefinition.class);
        config.setProfileDefinition(definition);
        config.setRequiresExtendedToken(false);
        when(definition.getProfileUrl(any(), same(config))).thenReturn("https://example.org/profile");
        when(definition.getProfileVerb()).thenReturn(Verb.POST);
        val profile = new OAuth20Profile();
        when(definition.extractUserProfile(anyString())).thenReturn(profile).thenReturn(null);
        when(service.execute(any())).thenReturn(profileResponse(), profileResponse());
        assertSame(profile, creator.create(ctx, credentials).orElseThrow());
        assertTrue(creator.create(ctx, credentials).isEmpty());
        verify(service, times(2)).execute(argThat(request -> request.getVerb() == Verb.POST));
    }

    private static Response profileResponse() {
        return new Response(200, "OK", Map.of(), "{\"id\":\"account\"}");
    }
}
