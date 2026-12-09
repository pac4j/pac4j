package org.pac4j.oauth.profile.weibo;

import com.github.scribejava.core.exceptions.OAuthException;
import com.github.scribejava.core.model.OAuth2AccessToken;
import com.github.scribejava.core.model.Response;
import com.github.scribejava.core.oauth.OAuth20Service;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.profile.Gender;
import org.pac4j.core.util.serializer.JsonSerializer;
import org.pac4j.oauth.client.WeiboClient;
import org.pac4j.oauth.config.OAuth20Configuration;
import org.pac4j.oauth.credentials.OAuth20Credentials;
import org.pac4j.oauth.profile.creator.OAuth20ProfileCreator;
import org.pac4j.scribe.extractors.WeiboJsonExtractor;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import java.net.URI;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests the Weibo profile request, extraction and JSON persistence.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class WeiboProfileTests {

    private final WeiboProfileDefinition definition = new WeiboProfileDefinition();

    @Test
    void requestsTheExchangedUidFromOAuthCredentials() throws Exception {
        val token = WeiboJsonExtractor.instance().extract(new Response(200, "OK", Map.of(), """
            {"access_token":"sample-access","uid":"6591860688"}
            """));
        val credentials = new OAuth20Credentials("sample-code").setAccessToken(OAuth20Credentials.OAuth20AccessToken.from(token));
        val client = new WeiboClient();
        val config = mock(OAuth20Configuration.class);
        val service = mock(OAuth20Service.class);
        val ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
        when(config.buildService(ctx, client)).thenReturn(service);
        when(config.getProfileDefinition()).thenReturn(definition);
        when(service.execute(any())).thenReturn(new Response(200, "OK", Map.of(), "{\"id\":6591860688}"));
        val profile = (WeiboProfile) new OAuth20ProfileCreator(config, client).create(ctx, credentials).orElseThrow();
        val url = "https://api.weibo.com/2/users/show.json?uid=6591860688";
        verify(service).execute(argThat(request -> url.equals(request.getUrl())));
        assertEquals(url, definition.getProfileUrl(token, config));
        assertEquals("6591860688", profile.getId());
        assertEquals("sample-access", profile.getAccessToken());
        assertThrows(OAuthException.class, () -> definition.getProfileUrl(new OAuth2AccessToken("sample-access"), config));
    }

    @Test
    void extractsIntoTheConfiguredProfile() {
        val profile = new WeiboProfile();
        definition.setProfileFactory(params -> profile);
        assertSame(profile, definition.extractUserProfile("{\"id\":42,\"screen_name\":\"Sam\"}"));
        assertEquals("Sam", profile.getDisplayName());
    }

    @Test
    void handlesMissingAndRelativeProfileUrls() {
        assertAll(() -> assertNull(definition.extractUserProfile("{\"id\":42}").getProfileUrl()),
            () -> assertEquals(URI.create("http://weibo.com/u/42"), definition.extractUserProfile("""
                {"id":42,"profile_url":"/u/42"}
                """).getProfileUrl()),
            () -> assertEquals(URI.create("https://weibo.com/u/42"), definition.extractUserProfile("""
                {"id":42,"profile_url":"https://weibo.com/u/42"}
                """).getProfileUrl()));
    }

    @Test
    void readsUrlsAndGenderAfterJsonPersistence() {
        val profile = definition.extractUserProfile("""
            {"id":42,"profile_url":"u/42","avatar_hd":"https://example.org/avatar","gender":"f"}
            """);
        val serializer = new JsonSerializer(WeiboProfile.class);
        val restored = (WeiboProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertAll(() -> assertEquals(URI.create("http://weibo.com/u/42"), restored.getProfileUrl()),
            () -> assertEquals(URI.create("https://example.org/avatar"), restored.getPictureUrl()),
            () -> assertEquals(Gender.FEMALE, restored.getGender()));
    }
}
