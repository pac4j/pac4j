package org.pac4j.core.profile.converter;

import org.junit.jupiter.api.Test;
import org.pac4j.core.util.Pac4jConstants;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This class tests the {@link IntegerConverter} class.
 *
 * @author Jerome Leleu
 * @since 1.1.0
 */
public final class IntegerConverterTests {

    private final IntegerConverter converter = new IntegerConverter();

    private static final int VALUE = 12;

    @Test
    public void testNull() {
        assertNull(this.converter.convert(null));
    }

    @Test
    public void testMalformedString() {
        assertNull(this.converter.convert("abc"));
        assertNull(this.converter.convert(Pac4jConstants.EMPTY_STRING));
        assertNull(this.converter.convert(List.of("abc")));
    }

    @Test
    public void testNotAStringNotAnInteger() {
        assertNull(this.converter.convert(Boolean.TRUE));
    }

    @Test
    public void testInteger() {
        assertEquals(VALUE, (int) this.converter.convert(VALUE));
    }

    @Test
    public void testIntegerString() {
        assertEquals(VALUE, (int) this.converter.convert(Pac4jConstants.EMPTY_STRING + VALUE));
    }
}
