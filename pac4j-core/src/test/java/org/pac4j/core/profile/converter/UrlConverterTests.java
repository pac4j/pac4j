package org.pac4j.core.profile.converter;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.CommonProfile;
import org.pac4j.core.profile.definition.CommonProfileDefinition;

import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the {@link UrlConverter} and the creation of a profile with a malformed URL.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public final class UrlConverterTests {

    private static final String URL = "http://host/photo.png";
    private static final String MALFORMED_URL = "http://host/my photo.png";

    private final UrlConverter converter = new UrlConverter();

    @Test
    public void testValidUrl() {
        assertEquals(URI.create(URL), converter.convert(URL));
        assertEquals(URI.create(URL), converter.convert(URI.create(URL)));
        assertEquals(URI.create(URL), converter.convert(List.of(URL)));
    }

    @Test
    public void testMalformedUrl() {
        assertNull(converter.convert(MALFORMED_URL));
        assertNull(converter.convert(List.of(MALFORMED_URL)));
    }

    @Test
    public void testListStartingWithNull() {
        assertNull(converter.convert(Collections.singletonList(null)));
        assertNull(converter.convert(Arrays.asList(null, URL)));
    }

    @Test
    public void testMalformedAttributeDoesNotPreventTheProfileCreation() {
        val profile = new CommonProfile();
        new CommonProfileDefinition().convertAndAdd(profile,
            Map.of(CommonProfileDefinition.PICTURE_URL, MALFORMED_URL, CommonProfileDefinition.EMAIL, "paul@example.org"), null);

        assertNull(profile.getPictureUrl());
        assertEquals("paul@example.org", profile.getEmail());
    }
}
