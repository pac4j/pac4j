package org.pac4j.core.profile.converter;

import lombok.extern.slf4j.Slf4j;

import java.net.URI;
import java.net.URISyntaxException;

/**
 * URL converter.
 *
 * @author Jerome Leleu
 * @since 2.0.0
 */
@Slf4j
public class UrlConverter extends AbstractAttributeConverter {

    /**
     * <p>Constructor for UrlConverter.</p>
     */
    public UrlConverter() {
        super(URI.class);
    }

    /** {@inheritDoc} */
    @Override
    protected URI internalConvert(final Object attribute) {
        if (attribute instanceof String sAttribute) {
            try {
                return new URI(sAttribute);
            } catch (final URISyntaxException e) {
                LOGGER.warn("Ignoring a malformed attribute: it cannot be converted into an URI");
            }
        }
        return null;
    }
}
