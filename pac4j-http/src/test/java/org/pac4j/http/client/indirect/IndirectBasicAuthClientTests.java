package org.pac4j.http.client.indirect;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.credentials.UsernamePasswordCredentials;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.exception.http.FoundAction;
import org.pac4j.core.exception.http.HttpAction;
import org.pac4j.core.exception.http.WithLocationAction;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.test.util.TestsHelper;
import org.pac4j.http.credentials.authenticator.test.SimpleTestUsernamePasswordAuthenticator;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;
import org.pac4j.test.util.TestsConstants;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * This class tests the {@link IndirectBasicAuthClient} class.
 *
 * @author Jerome Leleu
 * @since 1.4.0
 */
public final class IndirectBasicAuthClientTests implements TestsConstants {

    private static final String TEAM_REALM = "Team \"North\"\\Projects";
    private static final String TEAM_CHALLENGE = "Basic realm=\"Team \\\"North\\\"\\\\Projects\"";

    @Test
    public void testMissingUsernamePasswordAuthenticator() {
        val basicAuthClient = new IndirectBasicAuthClient(NAME, null);
        basicAuthClient.setCallbackUrl(CALLBACK_URL);
        TestsHelper.expectException(() -> basicAuthClient.getCredentials(new CallContext(MockWebContext.create(), new MockSessionStore())),
                TechnicalException.class, "authenticator cannot be null");
    }

    @Test
    public void testMissingProfileCreator() {
        val basicAuthClient = new IndirectBasicAuthClient(NAME, new SimpleTestUsernamePasswordAuthenticator());
        basicAuthClient.setCallbackUrl(CALLBACK_URL);
        basicAuthClient.setProfileCreator(null);
        TestsHelper.expectException(() -> basicAuthClient.getUserProfile(new CallContext(MockWebContext.create(), new MockSessionStore()),
            new UsernamePasswordCredentials(USERNAME, PASSWORD)), TechnicalException.class, "profileCreator cannot be null");
    }

    @Test
    public void testMissingRealm() {
        val basicAuthClient = new IndirectBasicAuthClient(null, new SimpleTestUsernamePasswordAuthenticator());
        basicAuthClient.setCallbackUrl(CALLBACK_URL);
        TestsHelper.initShouldFail(basicAuthClient, "realmName cannot be blank");
    }

    @Test
    public void testHasDefaultProfileCreator() {
        val basicAuthClient = new IndirectBasicAuthClient(new SimpleTestUsernamePasswordAuthenticator());
        basicAuthClient.setCallbackUrl(CALLBACK_URL);
        basicAuthClient.init();
    }

    @Test
    public void testMissingCallbackUrl() {
        val basicAuthClient = new IndirectBasicAuthClient(new SimpleTestUsernamePasswordAuthenticator());
        TestsHelper.initShouldFail(basicAuthClient,
            "callbackUrl cannot be blank: set it up either on this IndirectClient or on the global Config");
    }

    private IndirectBasicAuthClient getBasicAuthClient() {
        val basicAuthClient = new IndirectBasicAuthClient(new SimpleTestUsernamePasswordAuthenticator());
        basicAuthClient.setCallbackUrl(CALLBACK_URL);
        return basicAuthClient;
    }

    @Test
    public void testRedirectionUrl() {
        val basicAuthClient = getBasicAuthClient();
        var context = MockWebContext.create();
        WithLocationAction action = (FoundAction) basicAuthClient.getRedirectionAction(
            new CallContext(context, new MockSessionStore())).get();
        assertEquals(CALLBACK_URL + "?" + Pac4jConstants.DEFAULT_CLIENT_NAME_PARAMETER + "=" + basicAuthClient.getName(),
            action.getLocation());
    }

    @Test
    public void testGetCredentialsMissingHeader() {
        val basicAuthClient = getBasicAuthClient();
        val context = MockWebContext.create();
        verifyGetCredentialsFailsWithAuthenticationRequired(basicAuthClient, context);
    }

    @Test
    public void quotesTheRealmWhenRequestingCredentials() {
        val client = getBasicAuthClient().setRealmName(TEAM_REALM);
        val context = MockWebContext.create();
        val ctx = new CallContext(context, new MockSessionStore());

        assertEquals(401, assertThrows(HttpAction.class, () -> client.getCredentials(ctx)).getCode());
        assertEquals(TEAM_CHALLENGE, context.getResponseHeader(HttpConstants.AUTHENTICATE_HEADER).orElseThrow());
    }

    @Test
    public void quotesTheRealmWhenValidatingCredentials() {
        val client = getBasicAuthClient().setRealmName(TEAM_REALM);
        val context = MockWebContext.create();
        val ctx = new CallContext(context, new MockSessionStore());

        client.validateCredentials(ctx, new UsernamePasswordCredentials(USERNAME, USERNAME)).orElseThrow();
        assertEquals(TEAM_CHALLENGE, context.getResponseHeader(HttpConstants.AUTHENTICATE_HEADER).orElseThrow());
    }

    @Test
    public void testGetCredentialsNotABasicHeader() {
        val basicAuthClient = getBasicAuthClient();
        val context = getContextWithAuthorizationHeader("fakeHeader");
        verifyGetCredentialsFailsWithAuthenticationRequired(basicAuthClient, context);
    }

    @Test
    public void testGetCredentialsBadFormatHeader() {
        val basicAuthClient = getBasicAuthClient();
        val context = getContextWithAuthorizationHeader("Basic fakeHeader");
        verifyGetCredentialsFailsWithAuthenticationRequired(basicAuthClient, context);
    }

    @Test
    public void testGetCredentialsMissingSemiColon() {
        val basicAuthClient = getBasicAuthClient();
        val context = getContextWithAuthorizationHeader(
                "Basic " + Base64.getEncoder().encodeToString("fake".getBytes(StandardCharsets.UTF_8)));
        verifyGetCredentialsFailsWithAuthenticationRequired(basicAuthClient, context);
    }

    @Test
    public void testValidateCredentialsBadCredentials() {
        val basicAuthClient = getBasicAuthClient();
        val context = MockWebContext.create();
        try {
            basicAuthClient.validateCredentials(new CallContext(context, new MockSessionStore()),
                new UsernamePasswordCredentials(USERNAME, PASSWORD));
            fail("should throw HttpAction");
        } catch (final HttpAction e) {
            assertEquals(401, e.getCode());
            assertEquals("Basic realm=\"authentication required\"",
                context.getResponseHeaders().get(HttpConstants.AUTHENTICATE_HEADER));
        }
    }

    @Test
    public void testGetCredentialsGoodCredentials() {
        val basicAuthClient = getBasicAuthClient();
        val header = USERNAME + ":" + USERNAME;
        val credentials = (UsernamePasswordCredentials) basicAuthClient
            .getCredentials(new CallContext(getContextWithAuthorizationHeader("Basic "
                + Base64.getEncoder().encodeToString(header.getBytes(StandardCharsets.UTF_8))), new MockSessionStore())).get();
        assertEquals(USERNAME, credentials.getUsername());
        assertEquals(USERNAME, credentials.getPassword());
    }

    private void verifyGetCredentialsFailsWithAuthenticationRequired(
            IndirectBasicAuthClient basicAuthClient,
            MockWebContext context) {
        try {
            basicAuthClient.getCredentials(new CallContext(context, new MockSessionStore()));
            fail("should throw HttpAction");
        } catch (final HttpAction e) {
            assertEquals(401, e.getCode());
            assertEquals("Basic realm=\"authentication required\"",
                    context.getResponseHeaders().get(HttpConstants.AUTHENTICATE_HEADER));
        }
    }

    private MockWebContext getContextWithAuthorizationHeader(String value) {
        var context = MockWebContext.create();
        return context.addRequestHeader(HttpConstants.AUTHORIZATION_HEADER, value);
    }
}
