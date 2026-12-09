package org.pac4j.core.profile.converter;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.val;

import java.util.IllformedLocaleException;
import java.util.Locale;

/**
 * This class converts a String to a Locale.
 *
 * @author Jerome Leleu
 * @since 1.0.0
 */
public final class LocaleConverter extends AbstractAttributeConverter {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * <p>Constructor for LocaleConverter.</p>
     */
    public LocaleConverter() {
        super(Locale.class);
    }

    /** {@inheritDoc} */
    @Override
    protected Locale internalConvert(final Object attribute) {
        if (attribute instanceof String str) {
            if (str.indexOf('-') >= 0) {
                try {
                    return new Locale.Builder().setLanguageTag(str).build();
                } catch (final IllformedLocaleException ignored) {
                    // Fall back to the historical language/country syntax.
                }
            }
            val s = str.replace('-', '_');
            val parts = s.split("_");
            val length = parts.length;
            if (length == 2) {
                return new Locale(parts[0], parts[1]);
            } else if (length == 1) {
                return new Locale(parts[0]);
            }
            if (str.contains("_") && length > 2) {
                // Jackson writes Java locale strings such as zh_TW_#Hant and sl__rozaj.
                val locale = MAPPER.convertValue(str, Locale.class);
                if (locale != null && locale.equals(Locale.forLanguageTag(locale.toLanguageTag()))) {
                    return locale;
                }
            }
        }
        return null;
    }
}
