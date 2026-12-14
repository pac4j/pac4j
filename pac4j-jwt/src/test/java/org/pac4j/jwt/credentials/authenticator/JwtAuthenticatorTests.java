package org.pac4j.jwt.credentials.authenticator;

import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.test.util.TestsConstants;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.pac4j.jwt.ExpirationTimeTestHelper.whileUpdatingExpiration;

/**
 * Tests concurrent changes to the optional expiration limit of {@link JwtAuthenticator}.
 *
 * @author Codex
 * @since 7.0.0
 */
final class JwtAuthenticatorTests implements TestsConstants {

    private final JwtAuthenticator authenticator = new JwtAuthenticator();
    private final Date limit = Date.from(Instant.now().plus(2, ChronoUnit.HOURS));

    @Test
    void readsExpirationLimitWhileItIsCleared() throws Exception {
        whileUpdatingExpiration(authenticator::setExpirationTime, limit, () -> {
            val current = authenticator.getExpirationTime();
            assertTrue(current == null || limit.equals(current));
        });
    }

    @Test
    void createsProfileWhileExpirationLimitIsCleared() throws Exception {
        authenticator.init();
        val expiration = Date.from(limit.toInstant().minus(1, ChronoUnit.HOURS));
        val jwt = new PlainJWT(new JWTClaimsSet.Builder().subject(ID).expirationTime(expiration).build());
        whileUpdatingExpiration(authenticator::setExpirationTime, limit, () -> {
            val credentials = new TokenCredentials(TOKEN);
            authenticator.createJwtProfile(null, credentials, jwt);
            assertEquals(ID, credentials.getUserProfile().getId());
        });
    }
}
