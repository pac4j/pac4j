package org.pac4j.oauth.profile.casoauthwrapper;

import lombok.val;
import org.pac4j.core.profile.converter.DateConverter;

import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Date;

/**
 * Date formatter for the CAS authentication date.
 *
 * @author Jerome Leleu
 * @since 1.9.2
 */
public class CasAuthenticationDateFormatter extends DateConverter {

    /**
     * <p>Constructor for CasAuthenticationDateFormatter.</p>
     */
    public CasAuthenticationDateFormatter() {
        super("yyyy-MM-dd'T'HH:mm:ss.SSSZ");
    }

    /** {@inheritDoc} */
    @Override
    protected Date internalConvert(final Object attribute) {
        if (attribute instanceof String text) {
            val region = text.indexOf('[');
            val timestamp = region > 0 ? text.substring(0, region) : text;
            try {
                return Date.from(OffsetDateTime.parse(timestamp).toInstant());
            } catch (final DateTimeParseException e) {
                // Older CAS servers use a compact offset, for example +0100.
                return super.internalConvert(timestamp);
            }
        }
        return super.internalConvert(attribute);
    }
}
