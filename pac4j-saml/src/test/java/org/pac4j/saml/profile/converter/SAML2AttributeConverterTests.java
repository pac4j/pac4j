package org.pac4j.saml.profile.converter;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.opensaml.core.xml.schema.XSAny;
import org.opensaml.core.xml.schema.XSString;
import org.opensaml.saml.saml2.core.Attribute;
import org.pac4j.saml.credentials.SAML2AuthenticationCredentials.SAMLAttribute;
import org.pac4j.saml.util.Configuration;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests conversion of simple and complex OpenSAML attribute values.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public class SAML2AttributeConverterTests {
    private static final String SIMPLE_VALUES = """
        <saml:AttributeValue xsi:type="xs:string">Old</saml:AttributeValue>
        <saml:AttributeValue xsi:type="xs:string">  Original  </saml:AttributeValue>
        """;

    @Test
    public void readsEditedSimpleValuesAndTrimsTheText() {
        val attribute = attribute(SIMPLE_VALUES);
        ((XSString) attribute.getAttributeValues().getFirst()).setValue("Updated");

        val converted = SAMLAttribute.from(new SimpleSAML2AttributeConverter(), List.of(attribute));
        assertEquals(List.of("Updated", "Original"), converted.getFirst().getAttributeValues());
    }

    @Test
    public void readsEditedComplexAndSimpleValues() {
        val attribute = attribute(SIMPLE_VALUES
            + "<saml:AttributeValue><city xmlns='urn:example:address'>Old city</city></saml:AttributeValue>");
        ((XSString) attribute.getAttributeValues().getFirst()).setValue("Updated");
        val complex = (XSAny) attribute.getAttributeValues().getLast();
        ((XSAny) complex.getUnknownXMLObjects().getFirst()).setTextContent("London");

        val converted = SAMLAttribute.from(new ComplexTypeSAML2AttributeConverter(), List.of(attribute));
        assertEquals(2, converted.size());
        assertEquals("city", converted.getFirst().getName());
        assertEquals(List.of("London"), converted.getFirst().getAttributeValues());
        assertEquals("address", converted.getLast().getName());
        assertEquals(List.of("Updated", "  Original  "), converted.getLast().getAttributeValues());
    }

    @Test
    public void readsOneTextValuePerLeafAcrossProcessingInstructions() {
        val attribute = attribute("""
            <saml:AttributeValue><address xmlns="urn:example:address">
                <?display compact?>
                <city>New <?display bold?>York</city>
            </address></saml:AttributeValue>
            """);
        val converted = SAMLAttribute.from(new ComplexTypeSAML2AttributeConverter(), List.of(attribute));
        assertEquals(1, converted.size());
        assertEquals("city", converted.getFirst().getName());
        assertEquals(List.of("New York"), converted.getFirst().getAttributeValues());
    }

    private static Attribute attribute(final String values) {
        val xml = "<saml:Attribute xmlns:saml='urn:oasis:names:tc:SAML:2.0:assertion' xmlns:xs='http://www.w3.org/2001/XMLSchema' "
            + "xmlns:xsi='http://www.w3.org/2001/XMLSchema-instance' Name='address'>" + values + "</saml:Attribute>";
        return (Attribute) Configuration.deserializeSamlObject(xml).orElseThrow();
    }
}
