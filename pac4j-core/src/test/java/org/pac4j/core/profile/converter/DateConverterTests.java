package org.pac4j.core.profile.converter;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This class tests the {@link DateConverter} class.
 *
 * @author Jerome Leleu
 * @since 1.0.0
 */
public final class DateConverterTests {

    private static final String FORMAT = "yyyy.MM.dd";

    private final DateConverter converter = new DateConverter(FORMAT);

    private static final String GOOD_DATE = "2012.01.01";

    private static final String BAD_DATE = "2012/01/01";

    @Test
    public void testNull() {
        assertNull(this.converter.convert(null));
    }

    @Test
    public void testNotAString() {
        assertNull(this.converter.convert(Boolean.TRUE));
    }

    @Test
    public void testGoodDate() {
        val d = (Date) this.converter.convert(GOOD_DATE);
        val simpleDateFormat = new SimpleDateFormat(FORMAT);
        assertEquals(GOOD_DATE, simpleDateFormat.format(d));
    }

    @Test
    public void testBadDate() {
        assertNull(this.converter.convert(BAD_DATE));
    }

    @Test
    @ResourceLock(Resources.TIME_ZONE)
    public void testDefaultIsoLocalDateTime() {
        val text = "2024-06-05T12:34:56.123";
        val expected = LocalDateTime.parse(text).atZone(ZoneId.systemDefault()).toInstant();
        assertEquals(Date.from(expected), new DateConverter().convert(text));
    }

    @Test
    @ResourceLock(Resources.TIME_ZONE)
    public void testUtcTimestampOutsideUtc() {
        val previous = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
            val text = "2024-06-05T12:34:56Z";
            assertEquals(Date.from(Instant.parse(text)), Converters.DATE_TZ_RFC822.convert(text));
        } finally {
            TimeZone.setDefault(previous);
        }
    }
}
