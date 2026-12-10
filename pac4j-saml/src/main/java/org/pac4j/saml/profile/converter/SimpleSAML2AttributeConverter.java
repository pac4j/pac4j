package org.pac4j.saml.profile.converter;

import lombok.val;
import org.opensaml.core.xml.XMLObject;
import org.opensaml.core.xml.io.MarshallingException;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.opensaml.saml.saml2.core.Attribute;
import org.pac4j.core.profile.converter.AttributeConverter;
import org.pac4j.saml.credentials.SAML2AuthenticationCredentials;
import org.pac4j.saml.exceptions.SAMLException;
import org.w3c.dom.Element;

/**
 * A simple attribute converter for SAML2.
 *
 * @author Jerome LELEU
 * @since 5.4.0
 */
public class SimpleSAML2AttributeConverter implements AttributeConverter {

    /** {@inheritDoc} */
    @Override
    public Object convert(final Object a) {
        val attribute = (Attribute) a;
        val samlAttribute = new SAML2AuthenticationCredentials.SAMLAttribute();
        samlAttribute.setFriendlyName(attribute.getFriendlyName());
        samlAttribute.setName(attribute.getName());
        samlAttribute.setNameFormat(attribute.getNameFormat());
        attribute.getAttributeValues()
            .stream()
            .map(SimpleSAML2AttributeConverter::valueElement)
            .forEach(dom -> samlAttribute.getAttributeValues().add(dom.getTextContent().trim()));
        return samlAttribute;
    }

    static Element valueElement(final XMLObject value) {
        try {
            return XMLObjectSupport.marshall(value);
        } catch (final MarshallingException e) {
            throw new SAMLException("Unable to read SAML attribute value", e);
        }
    }
}
