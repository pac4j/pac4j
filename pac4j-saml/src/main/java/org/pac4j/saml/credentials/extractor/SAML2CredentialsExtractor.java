package org.pac4j.saml.credentials.extractor;

import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.opensaml.messaging.decoder.MessageDecoder;
import org.opensaml.saml.common.SAMLObject;
import org.opensaml.saml.common.messaging.context.SAMLBindingContext;
import org.opensaml.saml.common.messaging.context.SAMLPeerEntityContext;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.core.Response;
import org.opensaml.saml.saml2.metadata.EntityDescriptor;
import org.opensaml.saml.saml2.metadata.IDPSSODescriptor;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.WebContextHelper;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.extractor.CredentialsExtractor;
import org.pac4j.core.logout.LogoutType;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.saml.client.SAML2Client;
import org.pac4j.saml.context.SAML2MessageContext;
import org.pac4j.saml.credentials.SAML2Credentials;
import org.pac4j.saml.exceptions.SAMLException;
import org.pac4j.saml.metadata.SAML2MetadataResolver;
import org.pac4j.saml.sso.artifact.SAML2ArtifactBindingDecoder;
import org.pac4j.saml.sso.artifact.SOAPPipelineProvider;
import org.pac4j.saml.transport.AbstractPac4jDecoder;
import org.pac4j.saml.transport.Pac4jHTTPPostDecoder;
import org.pac4j.saml.transport.Pac4jHTTPRedirectDeflateDecoder;
import org.pac4j.saml.util.Configuration;

import java.util.Optional;

/**
 * SAML2 credentials extractor.
 *
 * @author Jerome Leleu
 * @since 6.0.0
 */
public class SAML2CredentialsExtractor implements CredentialsExtractor {

    private final SAML2Client saml2Client;

    private final SAML2MetadataResolver idpMetadataResolver;

    private final SAML2MetadataResolver spMetadataResolver;

    private final SOAPPipelineProvider soapPipelineProvider;

    /**
     * <p>Constructor for SAML2CredentialsExtractor.</p>
     *
     * @param client a {@link SAML2Client} object
     * @param idpMetadataResolver a {@link SAML2MetadataResolver} object
     * @param spMetadataResolver a {@link SAML2MetadataResolver} object
     * @param soapPipelineProvider a {@link SOAPPipelineProvider} object
     */
    public SAML2CredentialsExtractor(final SAML2Client client, final SAML2MetadataResolver idpMetadataResolver,
                                     final SAML2MetadataResolver spMetadataResolver, final SOAPPipelineProvider soapPipelineProvider) {
        this.saml2Client = client;

        this.idpMetadataResolver = idpMetadataResolver;
        this.spMetadataResolver = spMetadataResolver;
        this.soapPipelineProvider = soapPipelineProvider;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Credentials> extract(final CallContext ctx) {
        val samlContext = saml2Client.getContextProvider().buildContext(ctx, saml2Client);
        if (samlContext.getSaml2Configuration() == null) {
            samlContext.setSaml2Configuration(saml2Client.getConfiguration());
        }
        val peerContext = samlContext.getSAMLPeerEntityContext();

        peerContext.setRole(IDPSSODescriptor.DEFAULT_ELEMENT_NAME);
        samlContext.getSAMLSelfProtocolContext().setProtocol(SAMLConstants.SAML20P_NS);

        val decoder = getDecoder(ctx);

        val decodedCtx = prepareDecodedContext(samlContext, decoder);

        val message = decodedCtx.getMessageContext().getMessage();
        if (message instanceof Response response) {
            decodedCtx.getSAMLEndpointContext().setEndpoint(decodedCtx.getSPAssertionConsumerService(response));
            decodedCtx.getProfileRequestContext().setProfileId("urn:oasis:names:tc:SAML:2.0:profiles:SSO:browser");

            return Optional.of(new SAML2Credentials(decodedCtx));
        } else {
            decodedCtx.getProfileRequestContext().setProfileId("urn:oasis:names:tc:SAML:2.0:profiles:SSO:logout");

            // SOAP is considered back channel
            val binding = decodedCtx.getSAMLBindingContext().getBindingUri();
            val type = StringUtils.equals(binding, SAMLConstants.SAML2_SOAP11_BINDING_URI) ? LogoutType.BACK : LogoutType.FRONT;

            return Optional.of(new SAML2Credentials(type, decodedCtx));
        }
    }

    /**
     * <p>getDecoder.</p>
     *
     * @param callContext a {@link CallContext} object
     * @return a {@link AbstractPac4jDecoder} object
     */
    protected AbstractPac4jDecoder getDecoder(final CallContext callContext) {
        final AbstractPac4jDecoder decoder;
        final String binding;
        if (callContext.webContext().getRequestParameter("SAMLart").isPresent()) {
            decoder = new SAML2ArtifactBindingDecoder(callContext, idpMetadataResolver,
                spMetadataResolver, soapPipelineProvider);
            binding = "Artifact";
        } else if (WebContextHelper.isPost(callContext.webContext())) {
            decoder = new Pac4jHTTPPostDecoder(callContext);
            binding = "POST";
        } else if (WebContextHelper.isGet(callContext.webContext())) {
            decoder = new Pac4jHTTPRedirectDeflateDecoder(callContext);
            binding = "HTTP-Redirect";
        } else {
            throw new SAMLException("Unsupported binding");
        }
        try {
            decoder.setParserPool(Configuration.getParserPool());
            decoder.initialize();
            decoder.decode();
            return decoder;
        } catch (final Exception e) {
            throw new SAMLException("Error decoding " + binding + " SAML message", e);
        }
    }

    /**
     * <p>prepareDecodedContext.</p>
     *
     * @param context a {@link SAML2MessageContext} object
     * @param decoder a {@link AbstractPac4jDecoder} object
     * @return a {@link SAML2MessageContext} object
     */
    protected SAML2MessageContext prepareDecodedContext(final SAML2MessageContext context, final AbstractPac4jDecoder decoder) {
        val decodedCtx = new SAML2MessageContext(decoder.getCallContext());
        decodedCtx.setSaml2Configuration(context.getSaml2Configuration());

        decodedCtx.setMessageContext(decoder.getMessageContext());
        val message = (SAMLObject) decoder.getMessageContext().getMessage();
        if (message == null) {
            throw new SAMLException("Response from the context cannot be null");
        }
        context.getMessageContext().setMessage(message);
        decodedCtx.setSamlMessageStore(context.getSamlMessageStore());

        val bindingContext = prepareBindingContext(context, decoder, decodedCtx);

        val peerMetadata = context.getSAMLPeerMetadataContext();
        val metadata = peerMetadata.getEntityDescriptor();
        if (metadata == null) {
            throw new SAMLException("IDP Metadata cannot be null");
        }

        decodedCtx.getSAMLPeerMetadataContext().setEntityDescriptor(metadata);
        decodedCtx.getSAMLPeerMetadataContext().setRoleDescriptor(peerMetadata.getRoleDescriptor());
        decodedCtx.getSAMLPeerEntityContext().setRole(context.getSAMLPeerEntityContext().getRole());
        decodedCtx.getSAMLProtocolContext().setProtocol(context.getSAMLProtocolContext().getProtocol());
        preparePeerEntityContext(decoder, decodedCtx, bindingContext, metadata);
        prepareSelfEntityContext(context, decodedCtx);

        decodedCtx.getSAMLSelfMetadataContext().setEntityDescriptor(context.getSAMLSelfMetadataContext().getEntityDescriptor());
        decodedCtx.getSAMLSelfMetadataContext().setRoleDescriptor(context.getSPSSODescriptor());
        return decodedCtx;
    }

    /**
     * <p>prepareSelfEntityContext.</p>
     *
     * @param context a {@link SAML2MessageContext} object
     * @param decodedCtx a {@link SAML2MessageContext} object
     */
    protected void prepareSelfEntityContext(final SAML2MessageContext context, final SAML2MessageContext decodedCtx) {
        decodedCtx.getSAMLSelfEntityContext().setEntityId(context.getSAMLSelfEntityContext().getEntityId());
        decodedCtx.getSAMLSelfEndpointContext().setEndpoint(context.getSAMLSelfEndpointContext().getEndpoint());
        decodedCtx.getSAMLSelfEntityContext().setRole(context.getSAMLSelfEntityContext().getRole());
        decodedCtx.getSAMLSelfProtocolContext().setProtocol(context.getSAMLSelfProtocolContext().getProtocol());
    }

    /**
     * <p>preparePeerEntityContext.</p>
     *
     * @param decoder a {@link AbstractPac4jDecoder} object
     * @param decodedCtx a {@link SAML2MessageContext} object
     * @param bindingContext a {@link SAMLBindingContext} object
     * @param metadata a {@link EntityDescriptor} object
     */
    protected void preparePeerEntityContext(final MessageDecoder decoder,
                                            final SAML2MessageContext decodedCtx,
                                            final SAMLBindingContext bindingContext,
                                            final EntityDescriptor metadata) {
        val decodedPeerContext = decoder.getMessageContext().getSubcontext(SAMLPeerEntityContext.class);

        decodedCtx.getSAMLPeerEntityContext().setEntityId(metadata.getEntityID());
        decodedCtx.getSAMLPeerEntityContext().setAuthenticated(decodedPeerContext != null && decodedPeerContext.isAuthenticated());
    }

    /**
     * <p>prepareBindingContext.</p>
     *
     * @param context a {@link SAML2MessageContext} object
     * @param decoder a {@link AbstractPac4jDecoder} object
     * @param decodedCtx a {@link SAML2MessageContext} object
     * @return a {@link SAMLBindingContext} object
     */
    protected SAMLBindingContext prepareBindingContext(final SAML2MessageContext context,
                                                       final MessageDecoder decoder,
                                                       final SAML2MessageContext decodedCtx) {
        val bindingContext = decoder.getMessageContext().getSubcontext(SAMLBindingContext.class);
        CommonHelper.assertNotNull("SAMLBindingContext", bindingContext);
        val target = decodedCtx.getSAMLBindingContext();
        if (target != bindingContext) {
            target.setBindingDescriptor(bindingContext.getBindingDescriptor());
            target.setBindingUri(bindingContext.getBindingUri());
            target.setHasBindingSignature(bindingContext.hasBindingSignature());
            target.setIntendedDestinationEndpointURIRequired(bindingContext.isIntendedDestinationEndpointURIRequired());
            target.setRelayState(bindingContext.getRelayState());
        }
        context.getSAMLBindingContext().setRelayState(bindingContext.getRelayState());
        return bindingContext;
    }
}
