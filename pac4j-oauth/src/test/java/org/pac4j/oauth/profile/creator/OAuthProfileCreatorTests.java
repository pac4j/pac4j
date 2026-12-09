package org.pac4j.oauth.profile.creator;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.github.scribejava.apis.TwitterApi;
import com.github.scribejava.core.httpclient.HttpClient;
import com.github.scribejava.core.model.*;
import com.github.scribejava.core.oauth.OAuth20Service;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.exception.HttpCommunicationException;
import org.pac4j.oauth.client.OAuth10Client;
import org.pac4j.oauth.client.OAuth20Client;
import org.pac4j.oauth.config.OAuth20Configuration;
import org.pac4j.oauth.credentials.OAuth10Credentials;
import org.pac4j.oauth.exception.OAuthCredentialsException;
import org.pac4j.oauth.profile.OAuth10Profile;
import org.pac4j.oauth.profile.definition.OAuthProfileDefinition;
import org.pac4j.oauth.profile.twitter.TwitterProfileDefinition;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;
import org.slf4j.LoggerFactory;

import java.io.Closeable;
import java.io.InputStream;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests OAuth profile requests and the handling of provider responses.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class OAuthProfileCreatorTests {

    private static final String PROFILE_URL = "https://provider.example/profile";
    private static final String TOKEN = "sample-token";
    private final CallContext ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
    private final OAuth20Client client = new OAuth20Client();
    private final OAuth20Configuration config = mock(OAuth20Configuration.class);
    private final OAuthProfileDefinition definition = mock(OAuthProfileDefinition.class);
    private final OAuth20Service service = mock(OAuth20Service.class);
    private final OAuth20ProfileCreator creator = new OAuth20ProfileCreator(config, client);
    private final TokenCredentials credentials = new TokenCredentials(TOKEN);

    @BeforeEach
    void configureService() {
        when(config.buildService(ctx, client)).thenReturn(service);
        when(config.getProfileDefinition()).thenReturn(definition);
        when(definition.getProfileUrl(any(), same(config))).thenReturn(PROFILE_URL);
        when(definition.getProfileVerb()).thenReturn(Verb.GET);
    }

    @Test
    void closesTheResponseAndReturnsEmptyWhenNoProfileIsFound() throws Exception {
        val resource = mock(Closeable.class);
        when(service.execute(any())).thenReturn(new Response(200, "OK", Map.of(), InputStream.nullInputStream(), resource));
        assertTrue(creator.create(ctx, credentials).isEmpty());
        verify(resource).close();
    }

    @Test
    void closesAnUnsuccessfulResponseAndPreservesItsStatus() throws Exception {
        val resource = mock(Closeable.class);
        when(service.execute(any())).thenReturn(new Response(503, "Unavailable", Map.of(), InputStream.nullInputStream(), resource));
        val error = assertThrows(HttpCommunicationException.class, () -> creator.create(ctx, credentials));
        assertEquals(503, error.getCode());
        verify(resource).close();
    }

    @Test
    void preservesInterruptionWhileReadingTheProfile() throws Exception {
        val interruption = new InterruptedException("Profile request interrupted");
        when(service.execute(any())).thenThrow(interruption);
        try {
            val error = assertThrows(HttpCommunicationException.class, () -> creator.create(ctx, credentials));
            assertTrue(Thread.currentThread().isInterrupted());
            assertSame(interruption, error.getCause());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void omitsTheTokenFromTheTimingLogAndTheMissingBodyError() throws Exception {
        when(definition.getProfileUrl(any(), same(config))).thenReturn(PROFILE_URL + "?access_token=" + TOKEN);
        when(service.execute(any())).thenReturn(new Response(200, "OK", Map.of(), (String) null));
        val logger = (Logger) LoggerFactory.getLogger(OAuth20ProfileCreator.class);
        val level = logger.getLevel();
        val additive = logger.isAdditive();
        val messages = new ListAppender<ILoggingEvent>();
        messages.start();
        logger.setAdditive(false);
        logger.setLevel(Level.DEBUG);
        logger.addAppender(messages);
        try {
            val error = assertThrows(HttpCommunicationException.class, () -> creator.create(ctx, credentials));
            assertAll(
                () -> assertEquals("No data found for OAuth profile", error.getMessage()),
                () -> assertTrue(messages.list.stream().anyMatch(event -> event.getFormattedMessage().contains("ms"))),
                () -> assertTrue(messages.list.stream().noneMatch(event -> event.getFormattedMessage().contains(TOKEN))));
        } finally {
            logger.detachAppender(messages);
            logger.setLevel(level);
            logger.setAdditive(additive);
            messages.stop();
        }
    }

    @Test
    void sendsTokenOnlyCredentialsWithTheConfiguredBearerHeader() throws Exception {
        val transport = mock(HttpClient.class);
        when(transport.execute(any(), anyMap(), eq(Verb.GET), anyString(), any(byte[].class)))
            .thenReturn(new Response(200, "OK", Map.of(), "{\"id\":\"alice\"}"));
        val oauth1 = new OAuth10Client();
        oauth1.setCallbackUrl("https://client.example/callback");
        val configuration = oauth1.getConfiguration();
        configuration.setKey("key").setSecret("secret").setHttpClient(transport).setTokenAsHeader(true);
        configuration.setApi(TwitterApi.Authenticate.instance()).setProfileDefinition(new TwitterProfileDefinition());
        oauth1.init();

        val profile = (OAuth10Profile) oauth1.getProfileCreator().create(ctx, credentials).orElseThrow();
        assertEquals("alice", profile.getId());
        assertEquals(TOKEN, profile.getAccessToken());
        assertNull(profile.getAccessSecret());
        verify(transport).execute(any(), argThat(headers -> ("Bearer " + TOKEN).equals(headers.get(HttpConstants.AUTHORIZATION_HEADER))),
            eq(Verb.GET), eq("https://api.twitter.com/1.1/account/verify_credentials.json"), any(byte[].class));
    }

    @Test
    void requiresASecretForTokenOnlyCredentialsWhenSigningIsConfigured() {
        val oauth1 = new OAuth10Client();
        val creator = new OAuth10ProfileCreator(oauth1.getConfiguration(), oauth1);
        assertThrows(OAuthCredentialsException.class, () -> creator.create(ctx, credentials));
    }

    @Test
    void signsAnOAuth1RequestWithTheExchangedTokenAndSecret() throws Exception {
        val oauth1 = new OAuth10Client();
        val creator = new OAuth10ProfileCreator(oauth1.getConfiguration(), oauth1);
        val exchanged = new OAuth10Credentials(null, "request", "verifier")
            .setAccessToken(new OAuth1AccessToken(TOKEN, "token-secret"));
        val request = new OAuthRequest(Verb.GET, PROFILE_URL);
        try (val service = TwitterApi.instance().createService("key", "secret", null, null, null, null, null, null)) {
            creator.signRequest(service, creator.getAccessToken(exchanged), request);
        }
        assertTrue(request.getHeaders().get(HttpConstants.AUTHORIZATION_HEADER).startsWith("OAuth "));
        assertEquals(TOKEN, request.getOauthParameters().get(OAuthConstants.TOKEN));
        assertNotNull(request.getOauthParameters().get(OAuthConstants.SIGNATURE));
    }
}
