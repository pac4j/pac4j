package org.pac4j.saml.context;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import net.shibboleth.shared.resolver.CriteriaSet;
import net.shibboleth.shared.resolver.ResolverException;
import org.opensaml.core.criterion.EntityIdCriterion;
import org.opensaml.messaging.context.BaseContext;
import org.opensaml.messaging.context.MessageContext;
import org.opensaml.saml.common.messaging.context.SAMLMetadataContext;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.metadata.EntityDescriptor;
import org.opensaml.saml.saml2.metadata.IDPSSODescriptor;
import org.opensaml.saml.saml2.metadata.SPSSODescriptor;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.context.session.SessionStore;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.saml.client.SAML2Client;
import org.pac4j.saml.exceptions.SAMLException;
import org.pac4j.saml.metadata.SAML2MetadataResolver;
import org.pac4j.saml.store.SAMLMessageStoreFactory;
import org.pac4j.saml.transport.DefaultPac4jSAMLResponse;
import org.pac4j.saml.transport.Pac4jSAMLResponse;

import javax.xml.namespace.QName;
import java.util.List;

/**
 * Responsible for building a {@link SAML2MessageContext} from given SAML2 properties (idpEntityId and metadata
 * manager) and current {@link WebContext}.
 *
 * @author Michael Remond
 * @author Misagh Moayyed
 * @since 1.7
 */
@SuppressWarnings("rawtypes")
@Slf4j
@RequiredArgsConstructor
public class SAML2ContextProvider implements SAMLContextProvider {
    private static final String SAML2_WEBSSO_PROFILE_URI = "urn:oasis:names:tc:SAML:2.0:profiles:SSO:browser";

    protected final SAML2MetadataResolver idpEntityId;

    protected final SAML2MetadataResolver spEntityId;

    protected final SAMLMessageStoreFactory samlMessageStoreFactory;


    /** {@inheritDoc} */
    @Override
    public final SAML2MessageContext buildServiceProviderContext(final CallContext ctx, final SAML2Client client) {
        val context = new SAML2MessageContext(ctx);
        context.setSaml2Configuration(client.getConfiguration());
        addTransportContext(ctx.webContext(), ctx.sessionStore(), context);
        addSPContext(context);
        return context;
    }

    /** {@inheritDoc} */
    @Override
    public SAML2MessageContext buildContext(final CallContext ctx, final SAML2Client client) {
        val context = buildServiceProviderContext(ctx, client);
        addIDPContext(context);
        return context;
    }

    /**
     * <p>addTransportContext.</p>
     *
     * @param webContext a {@link WebContext} object
     * @param sessionStore a {@link SessionStore} object
     * @param context a {@link SAML2MessageContext} object
     */
    protected final void addTransportContext(final WebContext webContext, final SessionStore sessionStore,
                                             final SAML2MessageContext context) {
        val profile = context.getProfileRequestContext();
        profile.setOutboundMessageContext(prepareOutboundMessageContext(webContext));
        context.getSAMLProtocolContext().setProtocol(SAMLConstants.SAML20P_NS);

        profile.setProfileId(SAML2_WEBSSO_PROFILE_URI);

        if (this.samlMessageStoreFactory != null) {
            LOGGER.debug("Creating message store by {}", this.samlMessageStoreFactory.getClass().getName());
            context.setSamlMessageStore(this.samlMessageStoreFactory.getMessageStore(webContext, sessionStore));
        }
    }

    /**
     * <p>prepareOutboundMessageContext.</p>
     *
     * @param webContext a {@link WebContext} object
     * @return a {@link MessageContext} object
     */
    protected MessageContext prepareOutboundMessageContext(final WebContext webContext) {
        final Pac4jSAMLResponse outTransport = new DefaultPac4jSAMLResponse(webContext);
        val outCtx = new MessageContext();
        outCtx.setMessage(outTransport);
        return outCtx;
    }

    /**
     * <p>addSPContext.</p>
     *
     * @param context a {@link SAML2MessageContext} object
     */
    protected final void addSPContext(final SAML2MessageContext context) {
        val selfContext = context.getSAMLSelfEntityContext();
        selfContext.setEntityId(this.spEntityId.getEntityId());
        selfContext.setRole(SPSSODescriptor.DEFAULT_ELEMENT_NAME);
        addContext(this.spEntityId, selfContext, SPSSODescriptor.DEFAULT_ELEMENT_NAME);
    }

    /**
     * <p>addIDPContext.</p>
     *
     * @param context a {@link SAML2MessageContext} object
     */
    protected final void addIDPContext(final SAML2MessageContext context) {
        val peerContext = context.getSAMLPeerEntityContext();
        peerContext.setEntityId(this.idpEntityId.getEntityId());
        peerContext.setRole(IDPSSODescriptor.DEFAULT_ELEMENT_NAME);
        addContext(this.idpEntityId, peerContext, IDPSSODescriptor.DEFAULT_ELEMENT_NAME);
    }

    /**
     * <p>addContext.</p>
     *
     * @param metadata a {@link SAML2MetadataResolver} object
     * @param parentContext a {@link BaseContext} object
     * @param elementName a {@link QName} object
     */
    protected final void addContext(final SAML2MetadataResolver metadata, final BaseContext parentContext,
                                    final QName elementName) {
        val entityId = metadata.getEntityId();
        val criteria = new CriteriaSet(new EntityIdCriterion(entityId));
        val resolvers = metadata == spEntityId ? List.of(spEntityId, idpEntityId) : List.of(idpEntityId, spEntityId);
        val entityDescriptor = resolveEntity(resolvers, criteria);
        if (entityDescriptor == null) {
            throw new SAMLException("Cannot find entity " + entityId + " in metadata provider");
        }
        val roles = entityDescriptor.getRoleDescriptors(elementName, SAMLConstants.SAML20P_NS);
        val roleDescriptor = CommonHelper.isEmpty(roles) ? null : roles.get(0);
        if (roleDescriptor == null) {
            throw new SAMLException("Cannot find entity " + entityId + " or role "
                    + elementName + " in metadata provider");
        }

        val mdCtx = parentContext.getSubcontext(SAMLMetadataContext.class, true);
        mdCtx.setEntityDescriptor(entityDescriptor);
        mdCtx.setRoleDescriptor(roleDescriptor);
    }

    private EntityDescriptor resolveEntity(final List<SAML2MetadataResolver> sources, final CriteriaSet criteria) {
        for (val source : sources) {
            val resolver = source.resolve();
            if (resolver == null) {
                continue;
            }
            try {
                val entity = resolver.resolveSingle(criteria);
                if (entity != null) {
                    return entity;
                }
            } catch (final ResolverException e) {
                LOGGER.warn("Error resolving SAML entity metadata", e);
            }
        }
        return null;
    }
}
