package org.pac4j.http.credentials.authenticator;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.credentials.authenticator.Authenticator;
import org.pac4j.core.exception.CredentialsException;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.profile.CommonProfile;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.profile.definition.CommonProfileDefinition;
import org.pac4j.test.util.TestsHelper;
import org.pac4j.http.profile.IpProfile;
import org.pac4j.test.context.session.MockSessionStore;
import org.pac4j.test.util.TestsConstants;

import java.util.regex.PatternSyntaxException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This class tests the {@link IpRegexpAuthenticator}.
 *
 * @author Jerome Leleu
 * @since 1.8.0
 */
public final class IpRegexpAuthenticatorTests implements TestsConstants {

    private final static String GOOD_IP = "goodIp";
    private final static String BAD_IP = "badIp";

    private final static IpRegexpAuthenticator authenticator = new IpRegexpAuthenticator(GOOD_IP);

    @Test
    public void testNoPattern() {
        assertThrows(TechnicalException.class, () -> {
            val credentials = new TokenCredentials(GOOD_IP);
            Authenticator authenticator = new IpRegexpAuthenticator();
            authenticator.validate(new CallContext(null, new MockSessionStore()), credentials);
        });
    }

    @Test
    public void testValidateGoodIP() {
        val credentials = new TokenCredentials(GOOD_IP);
        authenticator.validate(new CallContext(null, new MockSessionStore()), credentials);
        UserProfile profile = (IpProfile) credentials.getUserProfile();
        assertEquals(GOOD_IP, profile.getId());
    }

    @Test
    public void usesTheProfileFromTheConfiguredFactory() {
        val configured = new IpRegexpAuthenticator(GOOD_IP);
        val profile = new CommonProfile();
        configured.setProfileDefinition(new CommonProfileDefinition(parameters -> profile));
        val credentials = new TokenCredentials(GOOD_IP);

        configured.validate(new CallContext(null, new MockSessionStore()), credentials).orElseThrow();
        assertSame(profile, credentials.getUserProfile());
        assertEquals(GOOD_IP, profile.getId());
    }

    @Test
    public void keepsTheActivePatternWhenReconfigurationFails() {
        val configured = new IpRegexpAuthenticator(GOOD_IP);
        val description = configured.toString();
        assertThrows(PatternSyntaxException.class, () -> configured.setRegexpPattern("["));
        assertEquals(description, configured.toString());
    }

    @Test
    public void testValidateBadIP() {
        val credentials = new TokenCredentials(BAD_IP);
        TestsHelper.expectException(() -> authenticator.validate(new CallContext(null, new MockSessionStore()), credentials),
            CredentialsException.class, "Unauthorized IP address: " + BAD_IP);
    }
}
