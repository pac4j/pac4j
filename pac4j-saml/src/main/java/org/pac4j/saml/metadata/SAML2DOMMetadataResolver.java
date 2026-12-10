package org.pac4j.saml.metadata;

import net.shibboleth.shared.xml.SerializeSupport;
import org.opensaml.core.xml.XMLObject;
import org.opensaml.saml.metadata.resolver.impl.DOMMetadataResolver;
import org.opensaml.saml.saml2.metadata.EntityDescriptor;
import org.pac4j.saml.util.Configuration;
import org.w3c.dom.Element;

import javax.annotation.Nullable;

/**
 * Keeps an intact signature on a single metadata entity available for XML publication.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
final class SAML2DOMMetadataResolver extends DOMMetadataResolver {

    SAML2DOMMetadataResolver(final Element root) {
        super(root);
    }

    @Override
    protected void releaseMetadataDOM(@Nullable final XMLObject metadata) {
        // OpenSAML discards the signature value when it releases the signed DOM.
        if (!(metadata instanceof EntityDescriptor entity && entity.isSigned())) {
            super.releaseMetadataDOM(metadata);
        }
    }

    static String serializeMetadata(final XMLObject metadata) {
        if (metadata instanceof EntityDescriptor entity && entity.isSigned()) {
            return SerializeSupport.nodeToString(entity.getDOM());
        }
        return Configuration.serializeSamlObject(metadata).toString();
    }
}
