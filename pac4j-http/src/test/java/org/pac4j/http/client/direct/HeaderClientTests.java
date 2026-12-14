package org.pac4j.http.client.direct;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.client.Client;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.credentials.authenticator.Authenticator;
import org.pac4j.core.credentials.extractor.HeaderExtractor;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.profile.CommonProfile;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.profile.creator.ProfileCreator;
import org.pac4j.http.credentials.authenticator.test.SimpleTestTokenAuthenticator;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;
import org.pac4j.test.util.TestsConstants;
import org.pac4j.test.util.TestsHelper;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * This class tests the {@link HeaderClient} class.
 *
 * @author Jerome Leleu
 * @since 1.8.0
 */
public final class HeaderClientTests implements TestsConstants {

    @Test
    public void testMissingTokendAuthenticator() {
        val client = new HeaderClient(VALUE, (Authenticator) null);
        TestsHelper.expectException(() -> client.getCredentials(new CallContext(MockWebContext.create(), new MockSessionStore())),
                TechnicalException.class, "authenticator cannot be null");
    }

    @Test
    public void testMissingProfileCreator() {
        val client = new HeaderClient(NAME, new SimpleTestTokenAuthenticator());
        client.setProfileCreator(null);
        TestsHelper.expectException(() -> client.getUserProfile(new CallContext(MockWebContext.create(), new MockSessionStore()),
            new TokenCredentials(TOKEN)), TechnicalException.class, "profileCreator cannot be null");
    }

    @Test
    public void testHasDefaultProfileCreator() {
        val client = new HeaderClient(HEADER_NAME, new SimpleTestTokenAuthenticator());
        client.init();
    }

    @Test
    public void testMissingHeaderName() {
        val client = new HeaderClient(null, new SimpleTestTokenAuthenticator());
        TestsHelper.initShouldFail(client, "headerName cannot be blank");
    }

    @Test
    public void usesTheNewHeaderAndPrefixAfterReinitialization() {
        val client = new HeaderClient("X-Old", new SimpleTestTokenAuthenticator());
        client.init();
        ((HeaderExtractor) client.getCredentialsExtractor()).setTrimValue(true);
        client.setHeaderName("X-New").setPrefixHeader("Token ").reinit();

        val context = MockWebContext.create().addRequestHeader("X-New", "Token  " + TOKEN + " ");
        val credentials = (TokenCredentials) client.getCredentials(new CallContext(context, new MockSessionStore())).orElseThrow();
        assertEquals(TOKEN, credentials.getToken());
    }

    @Test
    public void keepsTheOriginalPrefixForARequestInProgressDuringReinitialization() {
        val client = new HeaderClient("X-Old", "Old ", new SimpleTestTokenAuthenticator());
        val context = mock(WebContext.class);
        when(context.getRequestHeader("X-Old")).thenAnswer(invocation -> {
            client.setHeaderName("X-New").setPrefixHeader("New ").reinit();
            return Optional.of("Old " + TOKEN);
        });

        val credentials = (TokenCredentials) client.getCredentials(new CallContext(context, new MockSessionStore())).orElseThrow();
        assertEquals(TOKEN, credentials.getToken());
    }

    @Test
    public void preservesAnExplicitHeaderExtractorOnReinitialization() {
        val client = new HeaderClient("X-Old", new SimpleTestTokenAuthenticator());
        client.init();
        val supplied = new HeaderExtractor("X-Application", "App ");
        client.setCredentialsExtractor(supplied);
        client.setHeaderName("X-New").reinit();

        assertSame(supplied, client.getCredentialsExtractor());
        val context = MockWebContext.create().addRequestHeader("X-Application", "App " + TOKEN);
        val credentials = (TokenCredentials) client.getCredentials(new CallContext(context, new MockSessionStore())).orElseThrow();
        assertEquals(TOKEN, credentials.getToken());
    }

    @Test
    public void testAuthentication() {
        Client client = new HeaderClient(HEADER_NAME, PREFIX_HEADER, new SimpleTestTokenAuthenticator());
        val context = MockWebContext.create();
        context.addRequestHeader(HEADER_NAME, PREFIX_HEADER + VALUE);
        val ctx = new CallContext(context, new MockSessionStore());
        val credentials = (TokenCredentials) client.getCredentials(ctx).get();
        assertEquals(VALUE, credentials.getToken());
        val authnCredentials = client.validateCredentials(ctx, credentials).get();
        UserProfile profile = (CommonProfile) client.getUserProfile(ctx, authnCredentials).get();
        assertEquals(VALUE, profile.getId());
    }

    @Test
    public void testProfileCreation() {
        Client client = new HeaderClient(HEADER_NAME, PREFIX_HEADER, new ProfileCreator() {
            @Override
            public Optional<UserProfile> create(final CallContext ctx, final Credentials credentials) {
                UserProfile profile = new CommonProfile();
                profile.setId(KEY);
                return Optional.of(profile);
            }
        });
        val context = MockWebContext.create();
        context.addRequestHeader(HEADER_NAME, PREFIX_HEADER + VALUE);
        val ctx = new CallContext(context, new MockSessionStore());
        val credentials = (TokenCredentials) client.getCredentials(ctx).get();
        assertEquals(VALUE, credentials.getToken());
        val authnCredentials = client.validateCredentials(ctx, credentials).get();
        UserProfile profile = (CommonProfile) client.getUserProfile(ctx, authnCredentials).get();
        assertEquals(KEY, profile.getId());
    }
}
