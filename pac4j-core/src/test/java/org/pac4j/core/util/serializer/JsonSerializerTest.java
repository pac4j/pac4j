package org.pac4j.core.util.serializer;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.CommonProfile;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.test.util.TestsConstants;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests {@link Serializer}.
 *
 * @author Jerome LELEU
 * @since 3.9.0
 */
public class JsonSerializerTest implements TestsConstants {

    @Test
    public void testString() {
        val profile = new CommonProfile();
        profile.setId(ID);
        profile.addAttribute(KEY, VALUE);

        val serializer = new JsonSerializer(CommonProfile.class);
        val encoded = serializer.serializeToString(profile);
        UserProfile decoded = (CommonProfile) serializer.deserializeFromString(encoded);

        assertEquals(decoded.getId(), profile.getId());
        assertEquals(1, decoded.getAttributes().size());
        assertEquals(VALUE, decoded.getAttribute(KEY));
    }

    @Test
    public void testBytes() {
        val profile = new CommonProfile();
        profile.setId(ID);
        profile.addAttribute(KEY, VALUE);

        val serializer = new JsonSerializer(CommonProfile.class);
        val encoded = serializer.serializeToBytes(profile);
        UserProfile decoded = (CommonProfile) serializer.deserializeFromBytes(encoded);

        assertEquals(decoded.getId(), profile.getId());
        assertEquals(1, decoded.getAttributes().size());
        assertEquals(VALUE, decoded.getAttribute(KEY));
    }

    @Test
    public void failedJsonSerializationAlsoReturnsNullForBytes() {
        val serializer = new JsonSerializer(CommonProfile.class);
        val profile = new CommonProfile();
        profile.addAttribute(KEY, new Object());
        assertNull(serializer.serializeToString(profile));
        assertNull(serializer.serializeToBytes(profile));
    }

    @Test
    public void failedBinarySerializationAlsoReturnsNullForString() {
        val serializer = new AbstractSerializer() {
            @Override
            protected byte[] internalSerializeToBytes(final Object obj) {
                return null;
            }
        };
        assertNull(serializer.serializeToString(VALUE));
    }

    @Test
    public void typedSerializerRoundTripsDeclaredInstant() {
        record Validity(Instant expiresAt) {}
        val validity = new Validity(Instant.parse("2025-03-01T10:15:30.123456789Z"));
        val serializer = new JsonSerializer(Validity.class);
        val encoded = serializer.serializeToString(validity);
        assertNotNull(encoded);
        assertEquals(validity, serializer.deserializeFromString(encoded));
    }

    @Test
    public void typedSerializerReadsStoredUtf8Profile() {
        val serializer = new JsonSerializer(CommonProfile.class);
        val json = """
            {"class":"org.pac4j.core.profile.CommonProfile","id":"sample","attributes":{"displayName":"Renée"}}
            """;
        val profile = (CommonProfile) serializer.deserializeFromBytes(json.getBytes(StandardCharsets.UTF_8));
        assertEquals("sample", profile.getId());
        assertEquals("Renée", profile.getAttribute("displayName"));
    }

    @Test
    public void testMultipleProfilesString() {
        val profile = new CommonProfile();
        profile.setId(ID);
        profile.addAttribute(KEY, VALUE);
        val profiles = new LinkedHashMap<String, UserProfile>();
        profiles.put("myprofile", profile);

        val serializer = new JsonSerializer();
        val encoded = serializer.serializeToString(profiles);
        val decoded = serializer.deserializeFromString(encoded);

        assertEquals(LinkedHashMap.class, decoded.getClass());
        val profiles2 = (LinkedHashMap<String, UserProfile>) decoded;
        assertEquals(1, profiles2.size());
        assertEquals(profile, profiles2.get("myprofile"));
    }

    @Test
    public void testMultipleProfilesBytes() {
        val profile = new CommonProfile();
        profile.setId(ID);
        profile.addAttribute(KEY, VALUE);
        val profiles = new LinkedHashMap<String, UserProfile>();
        profiles.put("myprofile", profile);

        val serializer = new JsonSerializer();
        val encoded = serializer.serializeToBytes(profiles);
        val decoded = serializer.deserializeFromBytes(encoded);

        assertEquals(LinkedHashMap.class, decoded.getClass());
        val profiles2 = (LinkedHashMap<String, UserProfile>) decoded;
        assertEquals(1, profiles2.size());
        assertEquals(profile, profiles2.get("myprofile"));
    }

    @Test
    public void testCanSerializeProfilesWithTimeValues() {
        val now = Instant.now();
        val profile = new CommonProfile();
        profile.setId(ID);
        profile.addAttribute("notOnOrAfter", now);
        val profiles = new LinkedHashMap<String, UserProfile>();
        profiles.put("myprofile", profile);

        val serializer = new JsonSerializer();
        val encoded = serializer.serializeToBytes(profiles);
        val decoded = serializer.deserializeFromBytes(encoded);

        assertEquals(LinkedHashMap.class, decoded.getClass());
        val profiles2 = (LinkedHashMap<String, UserProfile>) decoded;
        assertEquals(1, profiles2.size());
        assertEquals(profile, profiles2.get("myprofile"));
    }
}
