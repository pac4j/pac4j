package org.pac4j.oidc.logout.processor;

import lombok.val;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.SessionKeyCredentials;
import org.pac4j.core.exception.http.HttpAction;
import org.pac4j.core.exception.http.OkAction;
import org.pac4j.core.logout.handler.SessionLogoutHandler;
import org.pac4j.core.logout.processor.LogoutProcessor;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.oidc.client.OidcClient;
import org.pac4j.oidc.config.OidcConfiguration;

import static org.pac4j.core.util.CommonHelper.assertTrue;

/**
 * The OIDC logout processor.
 *
 * @author Jerome LELEU
 * @since 6.0.0
 */
public class OidcLogoutProcessor implements LogoutProcessor {

    protected final OidcConfiguration configuration;

    protected final SessionLogoutHandler sessionLogoutHandler;

    private OidcClient client;

    /**
     * Uses the client's current session logout handler on each logout request.
     *
     * @param client the OIDC client
     */
    public OidcLogoutProcessor(final OidcClient client) {
        this(client.getConfiguration(), null);
        this.client = client;
    }

    /**
     * <p>Constructor for OidcLogoutProcessor.</p>
     *
     * @param configuration a {@link OidcConfiguration} object
     * @param sessionLogoutHandler the session logout handler to use, if any
     */
    public OidcLogoutProcessor(final OidcConfiguration configuration, final SessionLogoutHandler sessionLogoutHandler) {
        CommonHelper.assertNotNull("configuration", configuration);
        this.configuration = configuration;
        this.sessionLogoutHandler = sessionLogoutHandler;
    }

    /** {@inheritDoc} */
    @Override
    public HttpAction processLogout(final CallContext ctx, final Credentials logoutCredentials) {
        assertTrue(logoutCredentials instanceof SessionKeyCredentials, "credentials must be of type SessionKeyCredentials");
        val credentials = (SessionKeyCredentials) logoutCredentials;
        val handler = client != null ? client.findSessionLogoutHandler() : sessionLogoutHandler;
        if (handler != null) {
            handler.destroySession(ctx, credentials.getSessionKey());
        }

        val webContext = ctx.webContext();
        webContext.setResponseHeader("Cache-Control", "no-cache, no-store");
        webContext.setResponseHeader("Pragma", "no-cache");
        return new OkAction(Pac4jConstants.EMPTY_STRING);
    }
}
