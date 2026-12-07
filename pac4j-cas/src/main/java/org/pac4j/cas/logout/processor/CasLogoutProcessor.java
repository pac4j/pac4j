package org.pac4j.cas.logout.processor;

import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.apereo.cas.client.util.CommonUtils;
import org.pac4j.cas.config.CasConfiguration;
import org.pac4j.cas.util.CasProtocolMessages;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.SessionKeyCredentials;
import org.pac4j.core.exception.http.HttpAction;
import org.pac4j.core.exception.http.NoContentAction;
import org.pac4j.core.exception.http.OkAction;
import org.pac4j.core.logout.LogoutType;
import org.pac4j.core.logout.handler.SessionLogoutHandler;
import org.pac4j.core.logout.processor.LogoutProcessor;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.core.util.HttpActionHelper;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.core.util.ProtocolMessages;

import static org.pac4j.core.util.CommonHelper.assertTrue;

/**
 * The CAS logout processor.
 *
 * @author Jerome LELEU
 * @since 6.0.0
 */
public class CasLogoutProcessor implements LogoutProcessor {

    protected CasConfiguration configuration;

    protected SessionLogoutHandler sessionLogoutHandler;

    /**
     * <p>Constructor for CasLogoutProcessor.</p>
     *
     * @param configuration a {@link CasConfiguration} object
     * @param sessionLogoutHandler a {@link SessionLogoutHandler} object
     */
    public CasLogoutProcessor(final CasConfiguration configuration, final SessionLogoutHandler sessionLogoutHandler) {
        CommonHelper.assertNotNull("configuration", configuration);
        this.configuration = configuration;
        this.sessionLogoutHandler = sessionLogoutHandler;
    }

    /** {@inheritDoc} */
    @Override
    public HttpAction processLogout(final CallContext ctx, final Credentials logoutCredentials) {
        assertTrue(logoutCredentials instanceof SessionKeyCredentials, "credentials must be of type SessionKeyCredentials");
        val credentials = (SessionKeyCredentials) logoutCredentials;
        val sessionKey = credentials.getSessionKey();
        val logoutType = credentials.getLogoutType();

        if (StringUtils.isNotBlank(sessionKey) && sessionLogoutHandler != null) {
            sessionLogoutHandler.destroySession(ctx, sessionKey);
        }
        if (logoutType == LogoutType.BACK) {
            CasProtocolMessages.sent(CasProtocolMessages.CAS_SERVER, "204");
            return NoContentAction.INSTANCE;
        }
        return getFinalActionForFrontChannelLogout(ctx.webContext());
    }

    /**
     * <p>getFinalActionForFrontChannelLogout.</p>
     *
     * @param context a {@link WebContext} object
     * @return a {@link HttpAction} object
     */
    protected HttpAction getFinalActionForFrontChannelLogout(final WebContext context) {
        val relayStateValue = context.getRequestParameter(CasConfiguration.RELAY_STATE_PARAMETER).filter(StringUtils::isNotBlank);
        if (relayStateValue.isPresent()) {
            val prefixUrl = CommonUtils.addTrailingSlash(configuration.computeFinalPrefixUrl(context));
            val redirectUrl = CommonHelper.addParameter(prefixUrl + "logout?_eventId=next",
                CasConfiguration.RELAY_STATE_PARAMETER, relayStateValue.get());
            CasProtocolMessages.sent(ProtocolMessages.BROWSER, "logout URL: " + redirectUrl);
            return HttpActionHelper.buildRedirectUrlAction(context, redirectUrl);
        } else {
            CasProtocolMessages.sent(ProtocolMessages.BROWSER, "200");
            return new OkAction(Pac4jConstants.EMPTY_STRING);
        }
    }
}
