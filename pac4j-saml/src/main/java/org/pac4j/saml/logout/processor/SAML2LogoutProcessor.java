package org.pac4j.saml.logout.processor;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.core.LogoutRequest;
import org.opensaml.saml.saml2.core.LogoutResponse;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.exception.http.FoundAction;
import org.pac4j.core.exception.http.HttpAction;
import org.pac4j.core.exception.http.NoContentAction;
import org.pac4j.core.exception.http.OkAction;
import org.pac4j.core.logout.processor.LogoutProcessor;
import org.pac4j.core.util.HttpActionHelper;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.saml.client.SAML2Client;
import org.pac4j.saml.context.SAML2MessageContext;
import org.pac4j.saml.context.SAMLContextProvider;
import org.pac4j.saml.credentials.SAML2Credentials;
import org.pac4j.saml.crypto.SignatureSigningParametersProvider;
import org.pac4j.saml.exceptions.SAMLException;
import org.pac4j.saml.logout.impl.SAML2LogoutResponseBuilder;
import org.pac4j.saml.logout.impl.SAML2LogoutResponseMessageSender;

/**
 * The SAML2 logout processor.
 *
 * @author Jerome LELEU
 * @since 6.0.0
 */
@Accessors(chain = true)
public class SAML2LogoutProcessor implements LogoutProcessor {

    private final SAML2Client saml2Client;

    private final String spLogoutResponseBindingType;

    private final SAML2LogoutResponseBuilder saml2LogoutResponseBuilder;

    private final SAML2LogoutResponseMessageSender saml2LogoutResponseMessageSender;

    private SAMLContextProvider retainedContextProvider;

    private SignatureSigningParametersProvider retainedSigningProvider;

    @Setter
    @Getter
    private String postLogoutURL;

    /**
     * When no post-logout URL is configured, return HTTP 200 on success or HTTP 204 if disabled.
     */
    @Getter
    @Setter
    private boolean actionOnSuccess = true;

    public SAML2LogoutProcessor(final SAML2Client client) {
        this.saml2Client = client;
        this.spLogoutResponseBindingType = client.getConfiguration().getSpLogoutResponseBindingType();
        this.saml2LogoutResponseBuilder = new SAML2LogoutResponseBuilder(spLogoutResponseBindingType);
        this.saml2LogoutResponseMessageSender = new SAML2LogoutResponseMessageSender(
            descriptor -> signingProvider().build(descriptor), spLogoutResponseBindingType,
            false, client.getConfiguration().isSpLogoutRequestSigned());
        this.postLogoutURL = client.getConfiguration().getPostLogoutURL();
    }

    /**
     * Keep the providers paired with this processor's binding while the client installs its replacement.
     */
    public final synchronized void retainProvidersForReload() {
        if (retainedContextProvider == null) {
            retainedContextProvider = saml2Client.getContextProvider();
            retainedSigningProvider = saml2Client.getSignatureSigningParametersProvider();
        }
    }

    private synchronized SAMLContextProvider contextProvider() {
        return retainedContextProvider != null ? retainedContextProvider : saml2Client.getContextProvider();
    }

    private synchronized SignatureSigningParametersProvider signingProvider() {
        return retainedSigningProvider != null ? retainedSigningProvider : saml2Client.getSignatureSigningParametersProvider();
    }

    /** {@inheritDoc} */
    @Override
    public HttpAction processLogout(final CallContext ctx, final Credentials credentials) {
        val saml2Credentials = (SAML2Credentials) credentials;
        val message = saml2Credentials.getContext().getMessageContext().getMessage();
        val samlContext = contextProvider().buildContext(ctx, saml2Client);

        // IDP-initiated
        if (message instanceof LogoutRequest) {
            samlContext.getMessageContext().setMessage(message);
            sendLogoutResponse(samlContext, saml2Credentials);
            return adaptLogoutResponseToBinding(ctx.webContext(), samlContext);

        // SP-initiated
        } else if (message instanceof LogoutResponse) {
            val action = handlePostLogoutResponse(samlContext);
            if (action != null) {
                return action;
            }
            return NoContentAction.INSTANCE;
        }

        throw new SAMLException("SAML message must be a LogoutRequest or LogoutResponse type");
    }

    /**
     * <p>sendLogoutResponse.</p>
     *
     * @param samlContext a {@link SAML2MessageContext} object
     * @param saml2Credentials a {@link SAML2Credentials} object
     */
    protected void sendLogoutResponse(final SAML2MessageContext samlContext, final SAML2Credentials saml2Credentials) {
        samlContext.getSAMLBindingContext().setRelayState(saml2Credentials.getContext().getSAMLBindingContext().getRelayState());
        val logoutResponse = this.saml2LogoutResponseBuilder.build(samlContext);
        this.saml2LogoutResponseMessageSender.sendMessage(samlContext, logoutResponse,
            samlContext.getSAMLBindingContext().getRelayState());
    }

    /**
     * <p>adaptLogoutResponseToBinding.</p>
     *
     * @param context a {@link WebContext} object
     * @param samlContext a {@link SAML2MessageContext} object
     * @return a {@link HttpAction} object
     */
    protected HttpAction adaptLogoutResponseToBinding(final WebContext context, final SAML2MessageContext samlContext) {
        val adapter = samlContext.getProfileRequestContextOutboundMessageTransportResponse();
        if (SAMLConstants.SAML2_POST_SIMPLE_SIGN_BINDING_URI.equalsIgnoreCase(spLogoutResponseBindingType)) {
            // The encoded form also carries the SimpleSign signature fields.
            return new OkAction(adapter.getOutgoingContent());
        }
        if (spLogoutResponseBindingType.equalsIgnoreCase(SAMLConstants.SAML2_POST_BINDING_URI)) {
            val content = adapter.getOutgoingContent();
            return HttpActionHelper.buildFormPostContentAction(context, content);
        } else {
            val location = adapter.getRedirectUrl();
            return HttpActionHelper.buildRedirectUrlAction(context, location);
        }
    }

    /**
     * <p>handlePostLogoutResponse.</p>
     *
     * @param context a {@link SAML2MessageContext} object
     * @return a {@link HttpAction} object
     */
    protected HttpAction handlePostLogoutResponse(final SAML2MessageContext context) {
        if (StringUtils.isNotBlank(postLogoutURL)) {
            // if custom post logout URL is present then redirect to it
            return new FoundAction(postLogoutURL);
        }
        // nothing to reply to the logout response
        return this.actionOnSuccess ? new OkAction(Pac4jConstants.EMPTY_STRING) : null;
    }
}
