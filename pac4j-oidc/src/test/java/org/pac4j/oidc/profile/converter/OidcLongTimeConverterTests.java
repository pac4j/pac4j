package org.pac4j.oidc.profile.converter;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jwt.JWTClaimsSet;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.oidc.profile.OidcProfile;
import org.pac4j.oidc.profile.OidcProfileDefinition;

import java.util.Date;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests the conversion of OIDC timestamp claims to profile dates.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public final class OidcLongTimeConverterTests {

    @Test
    public void shouldReadDecimalSecondsFromNimbusClaims() throws Exception {
        val claims = JWTClaimsSet.parse("""
            {"auth_time":1700000000.125,"updated_at":1700000000.0}
            """);
        val profile = new OidcProfile();
        new OidcProfileDefinition().convertAndAdd(profile, claims.getClaims(), null);
        assertEquals(new Date(1_700_000_000_125L), profile.getAuthTime());
        assertEquals(new Date(1_700_000_000_000L), profile.getUpdatedAt());
    }

    @Test
    public void shouldReadIntegerSecondsFromMappedJson() throws Exception {
        val claims = new ObjectMapper().readValue("""
            {"auth_time":1700000000}
            """, new TypeReference<Map<String, Object>>() {});
        val profile = new OidcProfile();
        new OidcProfileDefinition().convertAndAdd(profile, claims, null);
        assertEquals(new Date(1_700_000_000_000L), profile.getAuthTime());
    }

    @Test
    public void shouldPreserveWholeAndFractionalSecondsFromFloats() {
        val profile = new OidcProfile();
        new OidcProfileDefinition().convertAndAdd(profile, Map.of(
            "auth_time", 1_700_000_128F, "updated_at", 1_700_000.125F), null);
        assertEquals(new Date(1_700_000_128_000L), profile.getAuthTime());
        assertEquals(new Date(1_700_000_125L), profile.getUpdatedAt());
    }

    @Test
    public void shouldPreserveLargeLongSeconds() {
        val converter = new OidcLongTimeConverter();
        assertEquals(new Date(9_007_199_254_740_993_000L), converter.convert(9_007_199_254_740_993L));
    }

    @Test
    public void shouldIgnoreSecondsOutsideTheDateRange() {
        val converter = new OidcLongTimeConverter();
        assertNull(converter.convert(Long.MAX_VALUE));
        assertNull(converter.convert(Long.MIN_VALUE));
    }

    @Test
    public void shouldFloorSubMillisecondsBeforeTheEpoch() {
        assertEquals(new Date(-1), new OidcLongTimeConverter().convert(-0.0001));
    }
}
