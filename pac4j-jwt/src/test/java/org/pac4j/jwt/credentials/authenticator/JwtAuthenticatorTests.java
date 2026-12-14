package org.pac4j.jwt.credentials.authenticator;

import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.test.util.Executable;
import org.pac4j.test.util.TestsConstants;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        whileUpdatingLimit(() -> {
            val current = authenticator.getExpirationTime();
            assertTrue(current == null || limit.equals(current));
        });
    }

    @Test
    void createsProfileWhileExpirationLimitIsCleared() throws Exception {
        authenticator.init();
        val expiration = Date.from(limit.toInstant().minus(1, ChronoUnit.HOURS));
        val jwt = new PlainJWT(new JWTClaimsSet.Builder().subject(ID).expirationTime(expiration).build());
        whileUpdatingLimit(() -> {
            val credentials = new TokenCredentials(TOKEN);
            authenticator.createJwtProfile(null, credentials, jwt);
            assertEquals(ID, credentials.getUserProfile().getId());
        });
    }

    private void whileUpdatingLimit(final Executable read) throws Exception {
        val started = new CountDownLatch(1);
        val stop = new AtomicBoolean();
        try (val executor = Executors.newSingleThreadExecutor()) {
            val writer = executor.submit(() -> {
                started.countDown();
                while (!stop.get()) {
                    authenticator.setExpirationTime(limit);
                    authenticator.setExpirationTime(null);
                }
            });
            try {
                started.await();
                for (int i = 0; i < 20_000; i++) {
                    read.execute();
                }
            } finally {
                stop.set(true);
                writer.get();
            }
        }
    }
}
