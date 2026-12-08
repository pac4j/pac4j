package org.pac4j.http.credentials.authenticator;

import lombok.val;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.UsernamePasswordCredentials;
import org.pac4j.core.credentials.authenticator.Authenticator;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.http.profile.RestProfile;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;
import org.pac4j.test.util.TestsConstants;
import org.pac4j.test.util.TestsHelper;
import org.pac4j.test.web.ServerResponse;
import org.pac4j.test.web.WebServer;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests {@link RestAuthenticator}.
 *
 * @author Jerome Leleu
 * @since 2.1.0
 */
public final class RestAuthenticatorTests implements TestsConstants {

    private static final int PORT = 8088;

    @BeforeAll
    public static void setUp() {
        val webServer = new WebServer(PORT)
            .defineResponse("ok", new ServerResponse(WebServer.Response.Status.OK, "application/json",
                "{ 'id': '" + ID + "', roles: [\"" + ROLE + "\"] }"))
            .defineResponse("notfound", new ServerResponse(WebServer.Response.Status.NOT_FOUND, "plain/text", "Not found"))
            .defineResponse("pe", new ServerResponse(WebServer.Response.Status.OK, "plain/text", "bad"));
        webServer.start();
    }

    @Test
    public void testProfileOk() {
        Authenticator authenticator = new RestAuthenticator("http://localhost:" + PORT + "?r=ok");
        val credentials = new UsernamePasswordCredentials(GOOD_USERNAME, PASSWORD);
        authenticator.validate(new CallContext(MockWebContext.create(), new MockSessionStore()), credentials);
        UserProfile profile = (RestProfile) credentials.getUserProfile();
        assertNotNull(profile);
        assertEquals(ID, profile.getId());
        assertEquals(1, profile.getRoles().size());
        assertEquals(ROLE, profile.getRoles().iterator().next());
    }

    @Test
    public void testNotFound() {
        Authenticator authenticator = new RestAuthenticator("http://localhost:" + PORT + "?r=notfound");
        val credentials = new UsernamePasswordCredentials(GOOD_USERNAME, PASSWORD);
        assertTrue(authenticator.validate(new CallContext(MockWebContext.create(), new MockSessionStore()), credentials).isEmpty());
        val profile = (RestProfile) credentials.getUserProfile();
        assertNull(profile);
    }

    @Test
    public void returnsEmptyForAnIncompleteForm() {
        val authenticator = new RestAuthenticator("http://localhost:" + PORT + "?r=ok");
        val credentials = new UsernamePasswordCredentials(GOOD_USERNAME, Pac4jConstants.EMPTY_STRING);

        assertTrue(authenticator.validate(new CallContext(MockWebContext.create(), new MockSessionStore()), credentials).isEmpty());
    }

    @Test
    public void testParsingError() {
        val authenticator = new RestAuthenticator("http://localhost:" + PORT + "?r=pe");
        val credentials = new UsernamePasswordCredentials(GOOD_USERNAME, PASSWORD);
        TestsHelper.expectException(() -> authenticator.validate(
            new CallContext(MockWebContext.create(), new MockSessionStore()), credentials),
            TechnicalException.class, "com.fasterxml.jackson.core.JsonParseException: Unrecognized token 'bad': was expecting "
                + "(JSON String, Number, Array, Object or token 'null', 'true' or 'false')\n"
                + " at [Source: REDACTED (`StreamReadFeature.INCLUDE_SOURCE_IN_LOCATION` disabled); line: 1, column: 1]");
    }

    @Test
    public void testHttps() {
        Authenticator authenticator = new RestAuthenticator("https://www.google.com");
        val credentials = new UsernamePasswordCredentials(GOOD_USERNAME, PASSWORD);
        authenticator.validate(new CallContext(MockWebContext.create(), new MockSessionStore()), credentials);
    }
}
