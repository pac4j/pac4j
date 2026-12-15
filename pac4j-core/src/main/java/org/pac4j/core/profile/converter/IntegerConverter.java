package org.pac4j.core.profile.converter;

import lombok.extern.slf4j.Slf4j;

/**
 * This class converts a String into an Integer or returns the Integer in input.
 *
 * @author Jerome Leleu
 * @since 1.1.0
 */
@Slf4j
public final class IntegerConverter extends AbstractAttributeConverter {

    /**
     * <p>Constructor for IntegerConverter.</p>
     */
    public IntegerConverter() {
        super(Integer.class);
    }

    /** {@inheritDoc} */
    @Override
    protected Integer internalConvert(final Object attribute) {
        if (attribute instanceof String s) {
            try {
                return Integer.parseInt(s);
            } catch (final NumberFormatException e) {
                LOGGER.warn("Ignoring a malformed attribute: it cannot be converted into an Integer");
            }
        }
        return null;
    }
}
