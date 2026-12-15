package org.pac4j.core.matching.matcher;

import lombok.val;
import org.pac4j.core.context.CallContext;

import java.util.Locale;

/**
 * Cache control header matcher.
 *
 * @author Jerome Leleu
 * @since 4.0.0
 */
public class CacheControlMatcher implements Matcher {

    /** {@inheritDoc} */
    @Override
    public boolean matches(final CallContext ctx) {
        val webContext = ctx.webContext();
        // the path has no path parameters, unlike the URL: "/account;x.css" serves "/account", which is not a static resource
        val path = webContext.getPath().toLowerCase(Locale.ROOT);
        if (!path.endsWith(".css")
                && !path.endsWith(".js")
                && !path.endsWith(".png")
                && !path.endsWith(".jpg")
                && !path.endsWith(".ico")
                && !path.endsWith(".jpeg")
                && !path.endsWith(".bmp")
                && !path.endsWith(".gif")) {
            webContext.setResponseHeader("Cache-Control", "no-cache, no-store, max-age=0, must-revalidate");
            webContext.setResponseHeader("Pragma", "no-cache");
            webContext.setResponseHeader("Expires", "0");
        }
        return true;
    }
}
