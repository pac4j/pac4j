package org.pac4j.core.credentials;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.AnonymousProfile;
import org.pac4j.core.util.serializer.JsonSerializer;
import org.pac4j.test.util.TestsConstants;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Tests {@link TokenCredentials}.
 *
 * @author Hayden Sartoris
 * @since 6.0.0
 */

public final class TokenCredentialsTests implements TestsConstants {

    @Test
    public void testJsonSerialization() throws Exception {
        val tokenCredentials = new TokenCredentials("token");
        val jsonSerializer = new JsonSerializer(TokenCredentials.class);
        val json = jsonSerializer.serializeToString(tokenCredentials);
        val result = jsonSerializer.deserializeFromString(json);
        assertEquals(tokenCredentials, result);

    }

    @Test
    public void testJsonSerializationWithProfile() throws Exception {
        val tokenCredentials = new TokenCredentials("token");
        val profile = new AnonymousProfile();
        tokenCredentials.setUserProfile(profile);

        val jsonSerializer = new JsonSerializer(TokenCredentials.class);
        val json = jsonSerializer.serializeToString(tokenCredentials);
        val result = (TokenCredentials) jsonSerializer.deserializeFromString(json);
        assertEquals(tokenCredentials, result);
        assertEquals(profile, result.getUserProfile());
    }

    @Test
    public void testEqualityIgnoresTheUserProfile() {
        val validated = new TokenCredentials("token");
        validated.setUserProfile(new AnonymousProfile());

        assertEquals(new TokenCredentials("token"), validated);
        assertEquals(new TokenCredentials("token").hashCode(), validated.hashCode());
        assertNotEquals(new TokenCredentials("other"), validated);
    }
}
