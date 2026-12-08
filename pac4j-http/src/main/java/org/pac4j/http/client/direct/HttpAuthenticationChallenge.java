package org.pac4j.http.client.direct;

import lombok.experimental.UtilityClass;
import lombok.val;

/**
 * Formats the realm parameter of an HTTP authentication challenge.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
@UtilityClass
class HttpAuthenticationChallenge {

    static String withRealm(final String schemePrefix, final String realm) {
        val escaped = String.valueOf(realm).replace("\\", "\\\\").replace("\"", "\\\"");
        return schemePrefix + "realm=\"" + escaped + "\"";
    }
}
