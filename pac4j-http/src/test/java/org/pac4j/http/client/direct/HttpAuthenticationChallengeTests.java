package org.pac4j.http.client.direct;

import lombok.val;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.pac4j.core.client.DirectClient;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.credentials.authenticator.Authenticator;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests realm names in the challenges of the direct HTTP clients.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
final class HttpAuthenticationChallengeTests {

    static Stream<Arguments> clients() {
        val realm = "Team \"North\"\\Projects";
        return Stream.of(
            Arguments.of("Basic", new DirectBasicAuthClient(Authenticator.ALWAYS_VALIDATE).setRealmName(realm)),
            Arguments.of("Bearer", new DirectBearerAuthClient(Authenticator.ALWAYS_VALIDATE).setRealmName(realm)),
            Arguments.of("Digest", new DirectDigestAuthClient(Authenticator.ALWAYS_VALIDATE).setRealm(realm)));
    }

    @ParameterizedTest
    @MethodSource("clients")
    void quotesTheConfiguredRealm(final String scheme, final DirectClient client) {
        val context = MockWebContext.create();
        client.getCredentials(new CallContext(context, new MockSessionStore()));

        val challenge = context.getResponseHeader(HttpConstants.AUTHENTICATE_HEADER).orElseThrow();
        assertEquals(scheme + " realm=\"Team \\\"North\\\"\\\\Projects\"", challenge.split(", ", 2)[0]);
    }
}
