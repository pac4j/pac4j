package org.pac4j.kerberos.client.indirect;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.credentials.authenticator.Authenticator;
import org.pac4j.core.exception.http.UnauthorizedAction;
import org.pac4j.core.profile.AnonymousProfile;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;
import org.pac4j.test.util.TestsConstants;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the callback response of the indirect Kerberos client.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
final class IndirectKerberosClientTests implements TestsConstants {

    private final IndirectKerberosClient client = new IndirectKerberosClient(Authenticator.NEVER_VALIDATE);
    private final CallContext ctx = new CallContext(MockWebContext.create()
        .addRequestHeader(HttpConstants.AUTHORIZATION_HEADER, "Negotiate dGlja2V0"), new MockSessionStore());

    @BeforeEach
    void setUp() {
        client.setCallbackUrl(CALLBACK_URL);
    }

    @Test
    void requestsNegotiationWhenValidationReturnsNoCredentials() {
        val credentials = client.getCredentials(ctx).orElseThrow();
        assertThrows(UnauthorizedAction.class, () -> client.validateCredentials(ctx, credentials));
        assertEquals("Negotiate", ctx.webContext().getResponseHeader(HttpConstants.AUTHENTICATE_HEADER).orElseThrow());
    }

    @Test
    void allowsTheConfiguredFallbackProfileWhenValidationReturnsNoCredentials() {
        val anonymousProfile = new AnonymousProfile();
        client.setProfileFactoryWhenNotAuthenticated(p -> anonymousProfile);
        val credentials = client.getCredentials(ctx).orElseThrow();
        val validated = client.validateCredentials(ctx, credentials);
        assertTrue(validated.isEmpty());
        assertSame(anonymousProfile, client.getUserProfile(ctx, validated.orElse(null)).orElseThrow());
    }
}
