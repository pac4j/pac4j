package org.pac4j.cas.redirect;

import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.apereo.cas.client.Protocol;
import org.apereo.cas.client.util.CommonUtils;
import org.pac4j.cas.client.CasClient;
import org.pac4j.cas.config.CasConfiguration;
import org.pac4j.cas.config.CasProtocol;
import org.pac4j.cas.util.CasProtocolMessages;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.http.RedirectionAction;
import org.pac4j.core.redirect.RedirectionActionBuilder;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.core.util.HttpActionHelper;
import org.pac4j.core.util.ProtocolMessages;

import java.util.Optional;

/**
 * CAS redirection action builder.
 *
 * @author Jerome Leleu
 * @since 2.0.0
 */
public class CasRedirectionActionBuilder implements RedirectionActionBuilder {

    protected CasConfiguration configuration;

    protected CasClient client;

    /**
     * <p>Constructor for CasRedirectionActionBuilder.</p>
     *
     * @param configuration a {@link CasConfiguration} object
     * @param client a {@link CasClient} object
     */
    public CasRedirectionActionBuilder(final CasConfiguration configuration, final CasClient client) {
        CommonHelper.assertNotNull("configuration", configuration);
        CommonHelper.assertNotNull("client", client);
        this.configuration = configuration;
        this.client = client;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<RedirectionAction> getRedirectionAction(final CallContext ctx) {
        val webContext = ctx.webContext();

        val computedLoginUrl = configuration.computeFinalLoginUrl(webContext);
        val computedCallbackUrl = client.computeFinalCallbackUrl(webContext);

        val renew = configuration.isRenew()
            || webContext.getRequestAttribute(ATTRIBUTE_FORCE_AUTHN).isPresent();
        val gateway = configuration.isGateway()
            || webContext.getRequestAttribute(ATTRIBUTE_PASSIVE).isPresent();
        val redirectionUrl = constructRedirectUrl(computedLoginUrl, getServiceParameter(),
                computedCallbackUrl, renew, gateway, configuration.getMethod());
        CasProtocolMessages.sent(ProtocolMessages.BROWSER, "login URL: " + redirectionUrl);
        return Optional.of(HttpActionHelper.buildRedirectUrlAction(webContext, redirectionUrl));
    }

    /**
     * <p>getServiceParameter.</p>
     *
     * @return a {@link String} object
     */
    protected String getServiceParameter() {
        if (configuration.getProtocol() == CasProtocol.SAML) {
            return Protocol.SAML11.getServiceParameterName();
        } else {
            return CasConfiguration.SERVICE_PARAMETER;
        }
    }

    /**
     * <p>constructRedirectUrl.</p>
     *
     * @param casServerLoginUrl a {@link String} object
     * @param serviceParameterName a {@link String} object
     * @param serviceUrl a {@link String} object
     * @param renew a boolean
     * @param gateway a boolean
     * @param method a {@link String} object
     * @return a {@link String} object
     */
    public static String constructRedirectUrl(final String casServerLoginUrl, final String serviceParameterName,
                                              final String serviceUrl, final boolean renew, final boolean gateway, final String method) {
        val loginUrl = StringUtils.substringBefore(casServerLoginUrl, '#');
        val fragment = casServerLoginUrl.substring(loginUrl.length());
        return CommonUtils.constructRedirectUrl(loginUrl, serviceParameterName, serviceUrl, renew, gateway, method) + fragment;
    }
}
