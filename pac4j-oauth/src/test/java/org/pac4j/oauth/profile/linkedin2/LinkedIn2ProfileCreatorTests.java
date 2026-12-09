package org.pac4j.oauth.profile.linkedin2;

import com.github.scribejava.core.model.OAuthRequest;
import com.github.scribejava.core.model.Response;
import com.github.scribejava.core.oauth.OAuth20Service;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.oauth.client.LinkedIn2Client;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests the profile and optional email requests made by the LinkedIn client.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class LinkedIn2ProfileCreatorTests {

    private static final String PROFILE_URL = "https://example.org/me?projection=(id)";

    @Test
    void initializesTheClientWithACustomProfileUrl() {
        val client = new LinkedIn2Client();
        client.setConfiguration(new LinkedIn2Configuration(PROFILE_URL));
        client.setCallbackUrl("https://example.org/callback");
        client.init();
        assertEquals(LinkedIn2Configuration.DEFAULT_SCOPE, client.getScope());
        assertEquals(PROFILE_URL, client.getConfiguration().getProfileDefinition().getProfileUrl(null, client.getConfiguration()));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void requestsTheProfileOnceAndTheEmailOnlyWhenRequested(final boolean withEmail) throws Exception {
        val client = new LinkedIn2Client();
        val config = spy(new LinkedIn2Configuration().setProfileUrl(PROFILE_URL));
        config.setScope(withEmail ? LinkedIn2Configuration.DEFAULT_SCOPE : "r_liteprofile");
        config.setProfileDefinition(new LinkedIn2ProfileDefinition());
        val ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
        val service = mock(OAuth20Service.class);
        doReturn(service).when(config).buildService(ctx, client);
        val urls = new ArrayList<String>();
        when(service.execute(any())).thenAnswer(invocation -> {
            val url = invocation.getArgument(0, OAuthRequest.class).getUrl();
            urls.add(url);
            val body = PROFILE_URL.equals(url) ? "{\"id\":\"42\"}" : LinkedIn2ProfileTests.EMAILS;
            return new Response(200, "OK", Map.of(), body);
        });
        val creator = new LinkedIn2ProfileCreator(config, client);
        val profile = (LinkedIn2Profile) creator.create(ctx, new TokenCredentials("sample")).orElseThrow();
        val emailUrl = "https://api.linkedin.com/v2/emailAddress?q=members&projection=(elements*(handle~))";
        assertEquals(withEmail ? List.of(PROFILE_URL, emailUrl) : List.of(PROFILE_URL), urls);
        assertEquals("42", profile.getId());
        assertEquals("sample", profile.getAccessToken());
        assertEquals(withEmail ? "sam@example.org" : null, profile.getEmail());
    }
}
