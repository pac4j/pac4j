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
import org.pac4j.core.util.generator.ValueGenerator;
import org.pac4j.saml.client.SAML2Client;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.context.SAMLContextProvider;
import org.pac4j.saml.logout.impl.SAML2LogoutRequestBuilder;
import org.pac4j.saml.logout.impl.SAML2LogoutRequestMessageSender;
import org.pac4j.saml.profile.SAML2Profile;

import java.util.Objects;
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

    private final String binding;

    /**
     * <p>Constructor for SAML2LogoutActionBuilder.</p>
     *
     * @param client a {@link SAML2Client} object
     */
    public SAML2LogoutActionBuilder(final SAML2Client client) {
        this.saml2Client = client;
        this.configuration = client.getConfiguration();
        this.binding = configuration.getSpLogoutRequestBindingType();
        this.saml2LogoutRequestBuilder = new SAML2LogoutRequestBuilder(configuration);
    }

    private record LogoutComponents(SAMLContextProvider contextProvider, ValueGenerator stateGenerator,
                                    SAML2LogoutRequestBuilder requestBuilder, SAML2LogoutRequestMessageSender sender,
                                    String binding) {
    }

    private LogoutComponents getLogoutComponents() {
        // Use the same lock as reinit(), but release it before calling application code or encoding the request.
        synchronized (saml2Client) {
            // A reload may have replaced this builder between the client's lookup and this call.
            val installed = saml2Client.getLogoutActionBuilder();
            val builder = installed instanceof SAML2LogoutActionBuilder current && current.saml2Client == saml2Client
                && (current.configuration != configuration || !Objects.equals(current.binding, binding)) ? current : this;
            return new LogoutComponents(saml2Client.getContextProvider(), saml2Client.getStateGenerator(),
                builder.saml2LogoutRequestBuilder, saml2Client.getLogoutRequestMessageSender(), builder.binding);
        }
    }

    /** {@inheritDoc} */
    @Override
    public Optional<RedirectionAction> getLogoutAction(final CallContext ctx, final UserProfile currentProfile, final String targetUrl) {
        try {
            if (currentProfile instanceof SAML2Profile saml2Profile) {
                val components = getLogoutComponents();
                val samlContext = components.contextProvider().buildContext(ctx, saml2Client);
                val relayState = components.stateGenerator().generateValue(ctx);

                val logoutRequest = components.requestBuilder().build(samlContext, saml2Profile);
                components.sender().sendMessage(samlContext, logoutRequest, relayState);

                val webContext = ctx.webContext();

                val adapter = samlContext.getProfileRequestContextOutboundMessageTransportResponse();
                if (SAMLConstants.SAML2_POST_SIMPLE_SIGN_BINDING_URI.equalsIgnoreCase(components.binding())) {
                    // The encoded form also carries the SimpleSign signature fields.
                    return Optional.of(new OkAction(adapter.getOutgoingContent()));
                }
                if (SAMLConstants.SAML2_POST_BINDING_URI.equalsIgnoreCase(components.binding())) {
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
