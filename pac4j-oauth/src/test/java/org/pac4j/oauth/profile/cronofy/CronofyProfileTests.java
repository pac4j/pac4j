package org.pac4j.oauth.profile.cronofy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.scribejava.core.model.OAuth2AccessToken;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.oauth.client.CronofyClient;
import org.pac4j.oauth.credentials.OAuth20Credentials;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests profile creation from a Cronofy token response and profile persistence.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class CronofyProfileTests {

    private static final String RESPONSE = """
        {"sub":"subject","account_id":"account","access_token":"sample-access","refresh_token":"sample-refresh",
         "linking_profile":{"provider_name":"Example","profile_id":"calendar","profile_name":"Work","provider_service":"calendar-service"}}
        """;
    private final CallContext ctx = new CallContext(MockWebContext.create(), new MockSessionStore());

    @Test
    void tokenWithoutExchangeResponseHasNoProfile() {
        val client = client();
        assertTrue(client.getProfileCreator().create(ctx, new TokenCredentials("sample-access")).isEmpty());
    }

    @Test
    void returnsEmptyWhenTheConfiguredDefinitionFindsNoProfile() {
        val client = client();
        val definition = mock(CronofyProfileDefinition.class);
        client.getConfiguration().setProfileDefinition(definition);
        assertTrue(client.getProfileCreator().create(ctx, credentials()).isEmpty());
        verify(definition).extractUserProfile(RESPONSE);
    }

    @Test
    void roundTripsAProfileBuiltFromTheExchangeResponse() throws Exception {
        val profile = (CronofyProfile) client().getProfileCreator().create(ctx, credentials()).orElseThrow();
        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(profile);
        assertEquals("Work", mapper.readTree(json).get("profileName").textValue());

        val restored = mapper.readValue(json, CronofyProfile.class);
        assertEquals("subject", restored.getId());
        assertEquals("account", restored.getAccountId());
        assertEquals("Example", restored.getProviderName());
        assertEquals("calendar", restored.getProfileId());
        assertEquals("Work", restored.getProfileName());
        assertEquals("calendar-service", restored.getProviderService());
        assertEquals("sample-access", restored.getAccessToken());
        assertEquals("sample-refresh", restored.getRefreshToken());
    }

    private static CronofyClient client() {
        val client = new CronofyClient("key", "secret");
        client.setCallbackUrl("https://client.example/callback");
        client.init();
        return client;
    }

    private static OAuth20Credentials credentials() {
        val token = new OAuth2AccessToken("sample-access", "Bearer", null, "sample-refresh", null, RESPONSE);
        return new OAuth20Credentials("code").setAccessToken(OAuth20Credentials.OAuth20AccessToken.from(token));
    }
}
