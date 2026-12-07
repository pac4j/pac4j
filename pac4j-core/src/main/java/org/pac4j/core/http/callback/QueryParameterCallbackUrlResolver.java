package org.pac4j.core.http.callback;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.http.url.UrlResolver;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.core.util.Pac4jConstants;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * The client name is added as a query parameter to the callback URL.
 *
 * @author Jerome Leleu
 * @since 3.0.0
 */
@Accessors(chain = true)
public class QueryParameterCallbackUrlResolver implements CallbackUrlResolver {
    @Getter
    @Setter
    private String clientNameParameter = Pac4jConstants.DEFAULT_CLIENT_NAME_PARAMETER;

    private final Map<String, String> customParams;

    /**
     * <p>Constructor for QueryParameterCallbackUrlResolver.</p>
     */
    public QueryParameterCallbackUrlResolver() {
        this(Map.of());
    }

    /**
     * <p>Constructor for QueryParameterCallbackUrlResolver.</p>
     *
     * @param customParams a {@link Map} object
     */
    public QueryParameterCallbackUrlResolver(final Map<String, String> customParams) {
        this.customParams = customParams;
    }

    /** {@inheritDoc} */
    @Override
    public String compute(final UrlResolver urlResolver, final String url, final String clientName, final WebContext context) {
        val resolved = urlResolver.compute(url, context);
        if (resolved == null) {
            return null;
        }
        var newUrl = StringUtils.substringBefore(resolved, '#');
        val fragment = resolved.substring(newUrl.length());
        if (!hasClientNameParameter(StringUtils.substringAfter(newUrl, '?'))) {
            newUrl = CommonHelper.addParameter(newUrl, this.clientNameParameter, clientName);
        }
        for (val entry : this.customParams.entrySet()) {
            newUrl = CommonHelper.addParameter(newUrl, entry.getKey(), entry.getValue());
        }
        return newUrl + fragment;
    }

    private boolean hasClientNameParameter(final String query) {
        for (val field : StringUtils.split(query, '&')) {
            val name = StringUtils.substringBefore(field, '=');
            try {
                if (URLDecoder.decode(name, StandardCharsets.UTF_8).equals(clientNameParameter)) {
                    return true;
                }
            } catch (final IllegalArgumentException ignored) {
                // Skip an incorrectly encoded name and continue checking the other parameters.
            }
        }
        return false;
    }

    /** {@inheritDoc} */
    @Override
    public boolean matches(final String clientName, final WebContext context) {
        val name = context.getRequestParameter(this.clientNameParameter).orElse(null);
        return CommonHelper.areEqualsIgnoreCaseAndTrim(name, clientName);
    }
}
