package org.pac4j.saml.logout;

import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.http.OkAction;
import org.pac4j.core.exception.http.RedirectionAction;
import org.pac4j.core.logout.LogoutActionBuilder;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.util.HttpActionHelper;
import org.pac4j.saml.client.SAML2Client;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.logout.impl.SAML2LogoutRequestBuilder;
import org.pac4j.saml.profile.SAML2Profile;

import java.util.Optional;

/**
 * Logout action builder for SAML 2.
 *
 * @author Jerome Leleu
 * @since 2.0.0
 */
@Slf4j
public class SAML2LogoutActionBuilder implements LogoutActionBuilder {

    protected SAML2LogoutRequestBuilder saml2LogoutRequestBuilder;

    protected final SAML2Configuration configuration;

    protected final SAML2Client saml2Client;

    /**
     * <p>Constructor for SAML2LogoutActionBuilder.</p>
     *
     * @param client a {@link SAML2Client} object
     */
    public SAML2LogoutActionBuilder(final SAML2Client client) {
        this.saml2Client = client;
        this.configuration = client.getConfiguration();
        this.saml2LogoutRequestBuilder = new SAML2LogoutRequestBuilder(configuration);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<RedirectionAction> getLogoutAction(final CallContext ctx, final UserProfile currentProfile, final String targetUrl) {
        try {
            if (currentProfile instanceof SAML2Profile saml2Profile) {
                val samlContext = saml2Client.getContextProvider().buildContext(ctx, saml2Client);
                val relayState = saml2Client.getStateGenerator().generateValue(ctx);

                val logoutRequest = this.saml2LogoutRequestBuilder.build(samlContext, saml2Profile);
                saml2Client.getLogoutRequestMessageSender().sendMessage(samlContext, logoutRequest, relayState);

                val webContext = ctx.webContext();

                val adapter = samlContext.getProfileRequestContextOutboundMessageTransportResponse();
                val binding = configuration.getSpLogoutRequestBindingType();
                if (SAMLConstants.SAML2_POST_SIMPLE_SIGN_BINDING_URI.equalsIgnoreCase(binding)) {
                    // The encoded form also carries the SimpleSign signature fields.
                    return Optional.of(new OkAction(adapter.getOutgoingContent()));
                }
                if (binding.equalsIgnoreCase(SAMLConstants.SAML2_POST_BINDING_URI)) {
                    val content = adapter.getOutgoingContent();
                    return Optional.of(HttpActionHelper.buildFormPostContentAction(webContext, content));
                }
                val location = adapter.getRedirectUrl();
                return Optional.of(HttpActionHelper.buildRedirectUrlAction(webContext, location));
            }
        } catch (final Exception e) {
            if (LOGGER.isDebugEnabled()) {
                LOGGER.debug(e.getMessage(), e);
            } else {
                LOGGER.warn(e.getMessage());
            }
        }
        return Optional.empty();
    }
}
