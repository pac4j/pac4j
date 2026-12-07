package org.pac4j.core.client.direct;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.AnonymousCredentials;
import org.pac4j.core.profile.AnonymousProfile;
import org.pac4j.test.context.MockWebContext;

import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * @author Jerome LELEU
 * @since 4.0.1
 */
public class AnonymousClientTest {

    @Test
    public void returnsSharedCredentialsAndProfile() {
        val client = AnonymousClient.INSTANCE;
        val ctx = new CallContext(MockWebContext.create(), null);
        val credentials = client.getCredentials(ctx).orElseThrow();
        assertSame(AnonymousCredentials.INSTANCE, credentials);
        val validated = client.validateCredentials(ctx, credentials).orElseThrow();
        assertSame(credentials, validated);
        assertSame(AnonymousProfile.INSTANCE, client.getUserProfile(ctx, validated).orElseThrow());
    }
}
