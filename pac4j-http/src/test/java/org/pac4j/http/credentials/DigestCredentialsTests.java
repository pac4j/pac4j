package org.pac4j.http.credentials;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.CommonProfile;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the equality of HTTP Digest credentials.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
final class DigestCredentialsTests {

    @Test
    void distinguishesResponsesInASet() {
        val first = credentials("response-one");
        val second = credentials("response-two");
        val set = new HashSet<DigestCredentials>();

        assertTrue(set.add(first));
        assertTrue(set.add(second));
        assertNotEquals(first, second);
    }

    @Test
    void equalCredentialsHaveTheSameHashRegardlessOfTheirAttachedProfile() {
        val first = credentials("same-response");
        val second = credentials("same-response");
        second.setUserProfile(new CommonProfile());

        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
    }

    private DigestCredentials credentials(final String response) {
        return new DigestCredentials(response, "GET", "alex", "example", "nonce", "/profile", "client-nonce", "00000001", "auth");
    }
}
