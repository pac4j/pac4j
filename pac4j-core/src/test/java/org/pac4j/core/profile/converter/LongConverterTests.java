package org.pac4j.core.profile.converter;

import org.junit.jupiter.api.Test;
import org.pac4j.core.util.Pac4jConstants;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This class tests the {@link LongConverter} class.
 *
 * @author Jerome Leleu
 * @since 1.2.0
 */
public final class LongConverterTests {

    private final LongConverter converter = new LongConverter();

    private static final int INT_VALUE = 5;
    private static final long LONG_VALUE = 1234567890123L;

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
    public void testLong() {
        assertEquals(LONG_VALUE, (long) this.converter.convert(LONG_VALUE));
    }

    @Test
    public void testLongString() {
        assertEquals(LONG_VALUE, (long) this.converter.convert(Pac4jConstants.EMPTY_STRING + LONG_VALUE));
    }

    @Test
    public void testInteger() {
        assertEquals(INT_VALUE, (long) this.converter.convert(Integer.valueOf(INT_VALUE)));
    }
}
