package org.pac4j.core.client.direct;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.AnonymousCredentials;
import org.pac4j.core.profile.AnonymousProfile;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.test.context.MockWebContext;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests {@link AnonymousClient}.
 *
 * @author Jerome LELEU
 * @since 4.0.1
 */
public class AnonymousClientTest {

    private static final String HEADER = "internal";
    private static final String ROLE = "INTERNAL";

    private final AnonymousClient client = new AnonymousClient();

    @Test
    public void createsCredentialsAndProfileForEachRequest() {
        val ctx = new CallContext(MockWebContext.create(), null);
        val credentials1 = client.getCredentials(ctx).orElseThrow();
        val credentials2 = client.getCredentials(ctx).orElseThrow();
        assertInstanceOf(AnonymousCredentials.class, credentials1);
        assertNotSame(credentials1, credentials2);

        // both requests are validated before any profile is read, as concurrent requests may do
        assertSame(credentials1, client.validateCredentials(ctx, credentials1).orElseThrow());
        assertSame(credentials2, client.validateCredentials(ctx, credentials2).orElseThrow());
        val profile1 = client.getUserProfile(ctx, credentials1).orElseThrow();
        val profile2 = client.getUserProfile(ctx, credentials2).orElseThrow();
        assertInstanceOf(AnonymousProfile.class, profile1);
        assertNotSame(profile1, profile2);
    }

    @Test
    public void doesNotKeepTheRolesOfAPreviousRequest() {
        client.addAuthorizationGenerator((ctx, profile) -> {
            if (ctx.webContext().getRequestHeader(HEADER).isPresent()) {
                profile.addRole(ROLE);
            }
            return Optional.of(profile);
        });

        assertEquals(Set.of(ROLE), authenticate(MockWebContext.create().addRequestHeader(HEADER, "true")).getRoles());
        assertEquals(Set.of(), authenticate(MockWebContext.create()).getRoles());
    }

    private UserProfile authenticate(final MockWebContext context) {
        val ctx = new CallContext(context, null);
        val credentials = client.getCredentials(ctx).orElseThrow();
        val validated = client.validateCredentials(ctx, credentials).orElseThrow();
        return client.getUserProfile(ctx, validated).orElseThrow();
    }
}
