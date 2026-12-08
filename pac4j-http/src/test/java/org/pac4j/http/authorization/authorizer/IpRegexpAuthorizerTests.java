package org.pac4j.http.authorization.authorizer;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.authorization.authorizer.Authorizer;
import org.pac4j.test.context.session.MockSessionStore;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.test.context.MockWebContext;

import java.util.regex.PatternSyntaxException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This class tests the {@link IpRegexpAuthorizer}.
 *
 * @author Jerome Leleu
 * @since 1.8.1
 */
public final class IpRegexpAuthorizerTests {

    private final static String GOOD_IP = "goodIp";
    private final static String BAD_IP = "badIp";

    private final static Authorizer authorizer = new IpRegexpAuthorizer(GOOD_IP);

    @Test
    public void testNoPattern() {
        assertThrows(TechnicalException.class, () -> {
            Authorizer authorizer = new IpRegexpAuthorizer();
            authorizer.isAuthorized(MockWebContext.create(), new MockSessionStore(), null);
        });
    }

    @Test
    public void testValidateGoodIP() {
        assertTrue(authorizer.isAuthorized(MockWebContext.create().setRemoteAddress(GOOD_IP), new MockSessionStore(), null));
    }

    @Test
    public void testValidateBadIP() {
        assertFalse(authorizer.isAuthorized(MockWebContext.create().setRemoteAddress(BAD_IP), new MockSessionStore(), null));
    }

    @Test
    public void deniesWhenTheRemoteAddressIsUnavailable() {
        assertFalse(authorizer.isAuthorized(MockWebContext.create(), new MockSessionStore(), null));
    }

    @Test
    public void keepsTheActivePatternAfterInvalidConfiguration() {
        val configured = new IpRegexpAuthorizer(GOOD_IP);

        assertThrows(PatternSyntaxException.class, () -> configured.setRegexpPattern("["));

        assertEquals("IpRegexpAuthorizer[" + GOOD_IP + "]", configured.toString());
        assertTrue(configured.isAuthorized(MockWebContext.create().setRemoteAddress(GOOD_IP), new MockSessionStore(), null));
    }
}
