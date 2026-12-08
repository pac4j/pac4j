package org.pac4j.core.profile.converter;

import lombok.extern.slf4j.Slf4j;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.Locale;

/**
 * This class converts a String (depending on a specified format) into a Date.
 *
 * @author Jerome Leleu
 * @since 1.0.0
 */
@Slf4j
public class DateConverter extends AbstractAttributeConverter {

    protected String format;

    protected Locale locale;

    /**
     * <p>Constructor for DateConverter.</p>
     */
    public DateConverter() {
        super(Date.class);
    }

    /**
     * <p>Constructor for DateConverter.</p>
     *
     * @param format a {@link String} object
     */
    public DateConverter(final String format) {
        super(Date.class);
        this.format = format;
    }

    /**
     * <p>Constructor for DateConverter.</p>
     *
     * @param format a {@link String} object
     * @param locale a {@link Locale} object
     */
    public DateConverter(final String format, final Locale locale) {
        this(format);
        this.locale = locale;
    }

    /** {@inheritDoc} */
    @Override
    protected Date internalConvert(final Object attribute) {
        if (attribute instanceof String s) {
            try {
                if (format == null) {
                    return Date.from(LocalDateTime.parse(s).atZone(ZoneId.systemDefault()).toInstant());
                }
                final var simpleDateFormat = locale == null ? new SimpleDateFormat(format) : new SimpleDateFormat(format, locale);
                return simpleDateFormat.parse(s);
            } catch (final ParseException | DateTimeParseException e) {
                LOGGER.error("parse exception on {} with format: {} and locale: {}", s, this.format, this.locale, e);
            }
        }
        return null;
    }
}
