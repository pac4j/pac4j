package org.pac4j.oidc.util;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.nimbusds.oauth2.sdk.http.HTTPRequest;
import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.pac4j.test.context.MockWebContext;
import org.slf4j.LoggerFactory;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the formatting of OIDC protocol messages.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
final class OidcProtocolMessagesTests {
    private final Logger logger = (Logger) LoggerFactory.getLogger("PROTOCOL_MESSAGE.OIDC");
    private final ListAppender<ILoggingEvent> messages = new ListAppender<>();
    private Level originalLevel;

    @BeforeEach
    void captureMessages() {
        originalLevel = logger.getLevel();
        logger.setLevel(Level.DEBUG);
        messages.start();
        logger.addAppender(messages);
    }

    @AfterEach
    void releaseMessages() {
        logger.detachAppender(messages);
        logger.setLevel(originalLevel);
        messages.stop();
    }

    @Test
    void masksClientAuthenticationParametersInTheProviderRequest() {
        val request = new HTTPRequest(HTTPRequest.Method.POST, URI.create("https://op.example/token?client_assertion=sample&tenant=test"));
        request.setBody("client_secret=sample&grant_type=authorization_code");
        OidcProtocolMessages.sent(request);
        assertEquals(">>> OpenID provider POST https://op.example/token?client_assertion=*****&tenant=test"
            + " client_secret=*****&grant_type=authorization_code", messages.list.getFirst().getFormattedMessage());
    }

    @Test
    void masksClientAuthenticationParametersInTheBrowserRedirect() {
        OidcProtocolMessages.sentToBrowser("authentication request URL: https://op.example/auth?client_secret=sample&state=state");
        assertEquals(">>> browser authentication request URL: https://op.example/auth?client_secret=*****&state=state",
            messages.list.getFirst().getFormattedMessage());
    }

    @Test
    void masksClientAuthenticationParametersInAnIncomingRequest() {
        val context = MockWebContext.create().setRequestMethod("POST")
            .addRequestParameter("client_assertion", "sample-assertion").addRequestParameter("client_secret", "sample-secret")
            .addRequestParameter("code", "sample-code");
        OidcProtocolMessages.received("browser", context);
        val message = messages.list.getFirst().getFormattedMessage();
        assertTrue(message.contains("client_assertion=*****"));
        assertTrue(message.contains("client_secret=*****"));
        assertTrue(message.contains("code=sample-code"));
    }
}
