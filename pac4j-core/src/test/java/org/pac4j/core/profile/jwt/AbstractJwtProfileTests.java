package org.pac4j.core.profile.jwt;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.util.serializer.JsonSerializer;

import java.io.Serial;
import java.time.Instant;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests the date accessors of {@link AbstractJwtProfile}.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public final class AbstractJwtProfileTests {

    public static final class TestProfile extends AbstractJwtProfile {
        @Serial
        private static final long serialVersionUID = 1L;
    }

    @Test
    public void shouldPreserveProfileDatesOnJsonRoundTrip() {
        val profile = new TestProfile();
        val issuedAt = Date.from(Instant.parse("2024-01-05T12:30:10.123Z"));
        val notBefore = Date.from(Instant.parse("2024-01-05T12:35:10.123Z"));
        val expiration = Date.from(Instant.parse("2024-01-06T12:35:10.123Z"));
        profile.addAttribute(JwtClaims.ISSUED_AT, issuedAt);
        profile.addAttribute(JwtClaims.NOT_BEFORE, notBefore);
        profile.addAttribute(JwtClaims.EXPIRATION_TIME, expiration);

        val serializer = new JsonSerializer(TestProfile.class);
        val restored = (TestProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertAll(
            () -> assertEquals(issuedAt, restored.getIssuedAt()),
            () -> assertEquals(notBefore, restored.getNotBefore()),
            () -> assertEquals(expiration, restored.getExpirationDate()));
    }
}
