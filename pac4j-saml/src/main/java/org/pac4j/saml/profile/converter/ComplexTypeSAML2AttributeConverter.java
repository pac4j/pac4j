package org.pac4j.saml.profile.converter;

import lombok.val;
import org.opensaml.saml.saml2.core.Attribute;
import org.pac4j.core.profile.converter.AttributeConverter;
import org.pac4j.saml.credentials.SAML2AuthenticationCredentials.SAMLAttribute;
import org.w3c.dom.Element;
import org.w3c.dom.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * An attribute converter for SAML2 complex types.
 *
 * @author Jerome LELEU
 * @since 5.4.0
 */
public class ComplexTypeSAML2AttributeConverter implements AttributeConverter {

    /** {@inheritDoc} */
    @Override
    public Object convert(final Object a) {
        val attribute = (Attribute) a;

        val extractedAttributes = new ArrayList<SAMLAttribute>();
        val simpleValues = new SAMLAttribute().setFriendlyName(attribute.getFriendlyName())
            .setName(attribute.getName()).setNameFormat(attribute.getNameFormat());
        for (val value : attribute.getAttributeValues()) {
            val element = SimpleSAML2AttributeConverter.valueElement(value);
            if (value.hasChildren()) {
                collectAttributes(element, extractedAttributes);
            } else {
                simpleValues.getAttributeValues().add(element.getTextContent());
            }
        }
        if (!simpleValues.getAttributeValues().isEmpty()) {
            extractedAttributes.add(simpleValues);
        }
        return extractedAttributes;
    }

    private void collectAttributes(final Element element, final List<SAMLAttribute> results) {
        val text = new StringBuilder();
        for (var node = element.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element child) {
                addTextAttribute(element, text.toString(), results);
                text.setLength(0);
                collectAttributes(child, results);
            } else if (node instanceof Text value) {
                text.append(value.getData());
            }
        }
        addTextAttribute(element, text.toString(), results);
    }

    private void addTextAttribute(final Element element, final String text, final List<SAMLAttribute> results) {
        if (!text.isBlank()) {
            val attribute = new SAMLAttribute();
            attribute.setName(element.getLocalName());
            attribute.getAttributeValues().add(text);
            results.add(attribute);
        }
    }
}
