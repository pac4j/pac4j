package org.pac4j.core.profile.converter;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.util.Pac4jConstants;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests that the converters never fail on a malformed attribute, as it would prevent the user from logging in.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public final class MalformedAttributesTests {

    private static final List<AttributeConverter> CONVERTERS = List.of(new BooleanConverter(), new ColorConverter(),
        new DateConverter(), new DateConverter("yyyy-MM-dd"), new GenderConverter(), new IntegerConverter(), new LocaleConverter(),
        new LongConverter(), new StringConverter(), new UrlConverter());

    private static final List<Object> MALFORMED_VALUES = List.of(Pac4jConstants.EMPTY_STRING, " ", "a b", "_", "-", "a_b_c_d",
        "-1-1-1", "zzzzzz", Double.NaN, Map.of("key", "value"), new Object(), List.of(), List.of("a b"), List.of(List.of()),
        Collections.singletonList(null));

    @Test
    public void convertersDoNotFailOnMalformedValues() {
        for (val converter : CONVERTERS) {
            for (val value : MALFORMED_VALUES) {
                assertDoesNotThrow(() -> converter.convert(value), () -> converter.getClass().getSimpleName() + " on: " + value);
            }
        }
    }

    @Test
    public void negativeColorIsIgnored() {
        assertNull(new ColorConverter().convert("-1-1-1"));
    }
}
