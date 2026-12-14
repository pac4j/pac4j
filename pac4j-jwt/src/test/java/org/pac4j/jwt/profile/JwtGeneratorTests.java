package org.pac4j.jwt.profile;

import com.nimbusds.jwt.JWTClaimsSet;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.jwt.JwtClaims;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.test.util.TestsConstants;

import java.util.Date;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.pac4j.jwt.ExpirationTimeTestHelper.whileUpdatingExpiration;

/**
 * Tests concurrent changes to the optional expiration time of {@link JwtGenerator}.
 *
 * @author Codex
 * @since 7.0.0
 */
final class JwtGeneratorTests implements TestsConstants {

    private final Date original = new Date(1_900_000_000_000L);
    private final Date configured = new Date(1_900_000_100_000L);
    private final JwtGenerator generator = new JwtGenerator() {
        @Override
        protected String internalGenerate(final JWTClaimsSet claims) {
            val expiration = claims.getExpirationTime();
            assertTrue(original.equals(expiration) || configured.equals(expiration),
                () -> "Unexpected expiration time: " + expiration);
            return Pac4jConstants.EMPTY_STRING;
        }
    };

    @Test
    void readsExpirationTimeWhileItIsCleared() throws Exception {
        whileUpdatingExpiration(generator::setExpirationTime, configured, () -> {
            val current = generator.getExpirationTime();
            assertTrue(current == null || configured.equals(current));
        });
    }

    @Test
    void preservesMapExpirationWhileConfiguredExpirationIsCleared() throws Exception {
        val claims = Map.<String, Object>of(JwtClaims.EXPIRATION_TIME, original);
        whileUpdatingExpiration(generator::setExpirationTime, configured, () -> generator.generate(claims));
    }

    @Test
    void preservesProfileExpirationWhileConfiguredExpirationIsCleared() throws Exception {
        val profile = new JwtProfile();
        profile.setId(ID);
        profile.addAttribute(JwtClaims.EXPIRATION_TIME, original);
        whileUpdatingExpiration(generator::setExpirationTime, configured, () -> generator.generate(profile));
    }
}
