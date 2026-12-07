package org.pac4j.cas.client.direct;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import lombok.val;
import org.pac4j.cas.authorization.DefaultCasAuthorizationGenerator;
import org.pac4j.cas.config.CasConfiguration;
import org.pac4j.cas.credentials.authenticator.CasAuthenticator;
import org.pac4j.cas.redirect.CasRedirectionActionBuilder;
import org.pac4j.cas.util.CasProtocolMessages;
import org.pac4j.core.client.DirectClient;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.authenticator.Authenticator;
import org.pac4j.core.credentials.extractor.ParameterExtractor;
import org.pac4j.core.exception.CredentialsException;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.http.callback.CallbackUrlResolver;
import org.pac4j.core.http.callback.NoParameterCallbackUrlResolver;
import org.pac4j.core.http.url.DefaultUrlResolver;
import org.pac4j.core.http.url.UrlResolver;
import org.pac4j.core.util.HttpActionHelper;
import org.pac4j.core.util.ProtocolMessages;

import java.util.Optional;

import static org.pac4j.core.util.CommonHelper.assertNotBlank;
import static org.pac4j.core.util.CommonHelper.assertNotNull;
import static org.pac4j.core.util.CommonHelper.assertTrue;

/**
 * <p>This class is the direct client to authenticate users on a CAS server for a web application in a stateless way: when trying to access
 * a protected area, the user will be redirected to the CAS server for login and then back to the configured service URL.</p>
 *
 * <p>You should generally use the {@link org.pac4j.cas.client.CasClient} instead (this one is very specific and was designed for OAuth /
 * OpenID Connect implementations in the CAS server.</p>
 *
 * <p>The configuration can be defined via the {@link #configuration} object.</p>
 *
 * <p>As no session is meant to be created, this client does not handle CAS logout requests.</p>
 *
 * <p>For proxy support, a {@link org.pac4j.cas.client.CasProxyReceptor} must be defined in the configuration
 * (the corresponding "callback filter" must be enabled) and set to the CAS configuration of this client.
 * In that case, a {@link org.pac4j.cas.profile.CasProxyProfile} will be return (instead of a {@link org.pac4j.cas.profile.CasProfile})
 * to be able to request proxy tickets.</p>
 *
 * @author Jerome Leleu
 * @since 1.9.2
 */
@ToString(callSuper = true)
@Getter
@Setter
@Accessors(chain = true)
public class DirectCasClient extends DirectClient {

    private CasConfiguration configuration;

    private String serviceUrl;

    private UrlResolver urlResolver = new DefaultUrlResolver();

    private CallbackUrlResolver callbackUrlResolver = new NoParameterCallbackUrlResolver();

    /**
     * <p>Constructor for DirectCasClient.</p>
     */
    public DirectCasClient() { }

    /**
     * <p>Constructor for DirectCasClient.</p>
     *
     * @param casConfiguration a {@link CasConfiguration} object
     */
    public DirectCasClient(final CasConfiguration casConfiguration) {
        this.configuration = casConfiguration;
    }

    /**
     * @param casConfiguration the CAS configuration
     * @param serviceUrl the absolute service URL registered with CAS
     */
    public DirectCasClient(final CasConfiguration casConfiguration, final String serviceUrl) {
        this(casConfiguration);
        this.serviceUrl = serviceUrl;
    }

    /**
     * @param ctx the current call context
     * @return the trusted absolute service URL for this call
     */
    protected String retrieveServiceUrl(final CallContext ctx) {
        return serviceUrl;
    }

    /** {@inheritDoc} */
    @Override
    protected void internalInit(final boolean forceReinits) {
        assertNotNull("configuration", this.configuration);
        assertTrue(!configuration.isGateway(), "the DirectCasClient can not support gateway to avoid infinite loops");
        assertNotBlank("serviceUrl", serviceUrl);

        setCredentialsExtractorIfUndefined(new ParameterExtractor(CasConfiguration.TICKET_PARAMETER, true, false));
        super.setAuthenticatorIfUndefined(new CasAuthenticator(configuration, getName(), urlResolver, callbackUrlResolver,
            serviceUrl, findSessionLogoutHandler()));
        if (getAuthorizationGenerators().stream().noneMatch(DefaultCasAuthorizationGenerator.class::isInstance)) {
            addAuthorizationGenerator(DefaultCasAuthorizationGenerator.INSTANCE);
        }
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Credentials> getCredentials(final CallContext ctx) {
        init();

        val webContext = ctx.webContext();
        try {
            val credentials = getCredentialsExtractor().extract(ctx);
            if (credentials.isEmpty()) {
                // redirect to the login page
                val callbackUrl = callbackUrlResolver.compute(urlResolver, retrieveServiceUrl(ctx), getName(), webContext);
                val loginUrl = configuration.computeFinalLoginUrl(webContext);
                val redirectionUrl = CasRedirectionActionBuilder.constructRedirectUrl(loginUrl, CasConfiguration.SERVICE_PARAMETER,
                    callbackUrl, configuration.isRenew(), false, null);
                CasProtocolMessages.sent(ProtocolMessages.BROWSER, "login URL: " + redirectionUrl);
                throw HttpActionHelper.buildRedirectUrlAction(webContext, redirectionUrl);
            }

            return credentials;
        } catch (CredentialsException e) {
            logger.error("Failed to retrieve CAS credentials", e);
            return Optional.empty();
        }
    }

    /** {@inheritDoc} */
    @Override
    protected Optional<Credentials> internalValidateCredentials(final CallContext ctx, final Credentials credentials) {
        try {
            val casAuthenticator = new CasAuthenticator(configuration, getName(), urlResolver, callbackUrlResolver,
                retrieveServiceUrl(ctx), findSessionLogoutHandler());
            casAuthenticator.init();
            return casAuthenticator.validate(ctx, credentials);
        } catch (CredentialsException e) {
            logger.error("Failed to validate CAS credentials", e);
            return Optional.empty();
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void setAuthenticatorIfUndefined(final Authenticator authenticator) {
        throw new TechnicalException("You can not set an Authenticator for the DirectCasClient at startup. A new CasAuthenticator is "
            + "automatically created for each request");
    }
}
