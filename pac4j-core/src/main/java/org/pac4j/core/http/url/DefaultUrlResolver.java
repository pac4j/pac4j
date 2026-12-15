package org.pac4j.core.http.url;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.context.WebContextHelper;

import java.net.URI;
import java.net.URISyntaxException;

/**
 * Optionally complete relative URLs from the request, preserving any explicit host and port.
 *
 * @author Jerome Leleu
 * @since 1.8.1
 */
@Getter
@Setter
@Accessors(chain = true)
public class DefaultUrlResolver implements UrlResolver {

    private boolean completeRelativeUrl;

    /**
     * <p>Constructor for DefaultUrlResolver.</p>
     */
    public DefaultUrlResolver() {}

    /**
     * <p>Constructor for DefaultUrlResolver.</p>
     *
     * @param completeRelativeUrl a boolean
     */
    public DefaultUrlResolver(final boolean completeRelativeUrl) {
        this.completeRelativeUrl = completeRelativeUrl;
    }

    /** {@inheritDoc} */
    @Override
    public String compute(final String url, final WebContext context) {
        if (!completeRelativeUrl || url == null || context == null
            || StringUtils.startsWithIgnoreCase(url, HttpConstants.HTTP_URL_PREFIX)
            || StringUtils.startsWithIgnoreCase(url, HttpConstants.HTTPS_URL_PREFIX)) {
            return url;
        }
        if (url.startsWith("//") && hasHost(url)) {
            return context.getScheme() + ":" + url;
        }
        val sb = new StringBuilder().append(context.getScheme()).append("://");
        val host = context.getServerName();
        if (host != null && host.indexOf(':') >= 0 && !host.startsWith("[")) {
            sb.append('[').append(host).append(']');
        } else {
            sb.append(host);
        }

        val port = context.getServerPort();
        if (port > 0 && ((WebContextHelper.isHttp(context) && port != HttpConstants.DEFAULT_HTTP_PORT)
            || (WebContextHelper.isHttps(context) && port != HttpConstants.DEFAULT_HTTPS_PORT))) {
            sb.append(':').append(port);
        }
        return sb.append(url.startsWith("/") ? url : "/" + url).toString();
    }

    private static boolean hasHost(final String url) {
        try {
            return new URI(url).getHost() != null;
        } catch (final URISyntaxException e) {
            return false;
        }
    }
}
