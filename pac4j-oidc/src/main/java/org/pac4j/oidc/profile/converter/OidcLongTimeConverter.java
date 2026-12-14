package org.pac4j.oidc.profile.converter;

import lombok.val;
import org.pac4j.core.profile.converter.AttributeConverter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Date;

/**
 * Convert a number of seconds into a Date.
 *
 * @author Jerome Leleu
 * @since 1.9.2
 */
public class OidcLongTimeConverter implements AttributeConverter {

    private static final BigDecimal MILLIS_PER_SECOND = BigDecimal.valueOf(1_000);

    /** {@inheritDoc} */
    @Override
    public Date convert(final Object attribute) {
        if (!(attribute instanceof Number number)) {
            return null;
        }
        try {
            // Float.toString() can round away whole seconds from a timestamp.
            val seconds = number instanceof Float f
                ? BigDecimal.valueOf(f.doubleValue())
                : new BigDecimal(number.toString());
            val milliseconds = seconds.multiply(MILLIS_PER_SECOND);
            val wholeMilliseconds = milliseconds.setScale(0, RoundingMode.FLOOR);
            return new Date(wholeMilliseconds.longValueExact());
        } catch (final NumberFormatException | ArithmeticException e) {
            return null;
        }
    }
}
