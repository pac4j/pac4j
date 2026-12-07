package org.pac4j.core.http.callback;

import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.http.url.UrlResolver;
import org.pac4j.core.util.CommonHelper;

import java.util.regex.Pattern;

/**
 * The client name is added to the path of the callback URL.
 *
 * @author Jerome Leleu
 * @since 3.0.0
 */
public class PathParameterCallbackUrlResolver implements CallbackUrlResolver {

    // Preserve path-segment characters, except ';' which introduces servlet path parameters.
    private static final Pattern ENCODE_IN_SEGMENT = Pattern.compile("[^a-zA-Z0-9._~!$&'()*+,=:@-]+");

    /** {@inheritDoc} */
    @Override
    public String compute(final UrlResolver urlResolver, final String url, final String clientName, final WebContext context) {
        val resolved = urlResolver.compute(url, context);
        if (resolved == null) {
            return null;
        }
        val end = StringUtils.indexOfAny(resolved, '?', '#');
        val path = end < 0 ? resolved : resolved.substring(0, end);
        val suffix = resolved.substring(path.length());
        val name = ENCODE_IN_SEGMENT.matcher(String.valueOf(clientName))
            .replaceAll(match -> CommonHelper.urlEncode(match.group()).replace("+", "%20"));
        return Strings.CS.appendIfMissing(path, "/") + name + suffix;
    }

    /** {@inheritDoc} */
    @Override
    public boolean matches(final String clientName, final WebContext context) {
        val path = context.getPath();
        if (path != null) {
            val pos = path.lastIndexOf("/");
            final String name;
            if (pos >= 0) {
                name = path.substring(pos + 1);
            } else {
                name = path;
            }
            return CommonHelper.areEqualsIgnoreCaseAndTrim(name, clientName);
        }
        return false;
    }
}
