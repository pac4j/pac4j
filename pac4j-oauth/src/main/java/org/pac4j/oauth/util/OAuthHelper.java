package org.pac4j.oauth.util;

import com.github.scribejava.core.model.Token;
import lombok.experimental.UtilityClass;

/**
 * Shared utilities for OAuth clients.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
@UtilityClass
public class OAuthHelper {

    /**
     * Read the exchange response that supplied the token.
     *
     * @param token the ScribeJava token
     * @return the raw response, or null if the token was created without one
     */
    public static String rawResponseOf(final Token token) {
        try {
            return token.getRawResponse();
        } catch (final IllegalStateException e) {
            // ScribeJava throws when the token has no raw response.
            return null;
        }
    }
}
