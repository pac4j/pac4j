package org.pac4j.jee.http.adapter;

import lombok.val;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.exception.http.HttpAction;
import org.pac4j.core.exception.http.WithContentAction;
import org.pac4j.core.exception.http.WithLocationAction;
import org.pac4j.core.http.adapter.HttpActionAdapter;
import org.pac4j.jee.context.JEEContext;

import java.io.IOException;

/**
 * You should upgrade to the new <code>pac4j-jakartaee</code> module.
 *
 * The HTTP action adapter for the {@link JEEContext}.
 *
 * @author Jerome Leleu
 * @since 1.9.0
 */
@Deprecated
public class JEEHttpActionAdapter implements HttpActionAdapter {

    /** Constant <code>INSTANCE</code> */
    public static final HttpActionAdapter INSTANCE = new JEEHttpActionAdapter();

    /**
     * <p>Constructor for JEEHttpActionAdapter.</p>
     */
    protected JEEHttpActionAdapter() {}

    /** {@inheritDoc} */
    @Override
    public Object adapt(final HttpAction action, final WebContext context) {
        if (action == null) {
            throw new TechnicalException("No action provided");
        }
        val code = action.getCode();
        val jeeContext = (JEEContext) context;
        val response = jeeContext.getNativeResponse();

        String content = null;
        if (action instanceof WithLocationAction withLocationAction) {
            context.setResponseHeader(HttpConstants.LOCATION_HEADER, withLocationAction.getLocation());
        } else if (action instanceof WithContentAction withContentAction) {
            content = withContentAction.getContent();
        }

        try {
            if (code >= 400) {
                val hasErrorBody = content != null && !content.isEmpty();
                if (hasErrorBody && response.isCommitted()) {
                    return null;
                }
                val savedAuthHeader = jeeContext.getSavedAuthenticateHeader();
                if (savedAuthHeader != null) {
                    response.setHeader(HttpConstants.AUTHENTICATE_HEADER, savedAuthHeader);
                }
                if (!hasErrorBody) {
                    response.sendError(code);
                    return null;
                }
                response.resetBuffer();
            }
            response.setStatus(code);
            if (content != null) {
                response.getWriter().write(content);
            }
        } catch (final IOException e) {
            throw new TechnicalException(e);
        }
        return null;
    }
}
