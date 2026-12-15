package org.pac4j.core.profile.converter;

import lombok.extern.slf4j.Slf4j;

/**
 * This class converts a String into a Long or returns the Long (or Integer) in input.
 *
 * @author Jerome Leleu
 * @since 1.2.0
 */
@Slf4j
public final class LongConverter extends AbstractAttributeConverter {

    /**
     * <p>Constructor for LongConverter.</p>
     */
    public LongConverter() {
        super(Long.class);
    }

    /** {@inheritDoc} */
    @Override
    protected Long internalConvert(final Object attribute) {
        if (attribute instanceof Integer) {
            return Long.valueOf((Integer) attribute);
        } else if (attribute instanceof String s) {
            try {
                return Long.parseLong(s);
            } catch (final NumberFormatException e) {
                LOGGER.warn("Ignoring a malformed attribute: it cannot be converted into a Long");
            }
        }
        return null;
    }
}
