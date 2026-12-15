package org.pac4j.saml.credentials.authenticator;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.opensaml.core.xml.XMLObject;
import org.opensaml.core.xml.XMLObjectBuilderFactory;
import org.opensaml.saml.common.SAMLObjectBuilder;
import org.opensaml.saml.saml2.core.Attribute;
import org.opensaml.saml.saml2.core.Conditions;
import org.opensaml.saml.saml2.core.NameID;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.profile.Gender;
import org.pac4j.core.profile.definition.CommonProfileDefinition;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.core.util.serializer.JsonSerializer;
import org.pac4j.saml.credentials.SAML2AuthenticationCredentials;
import org.pac4j.saml.credentials.SAML2AuthenticationCredentials.SAMLAttribute;
import org.pac4j.saml.profile.SAML2Profile;
import org.pac4j.saml.profile.converter.SimpleSAML2AttributeConverter;
import org.pac4j.saml.util.Configuration;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Element;

import javax.xml.namespace.QName;
import java.net.URISyntaxException;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.pac4j.core.profile.AttributeLocation.PROFILE_ATTRIBUTE;

/**
 * This is {@link SAML2AuthenticatorTests}.
 * @author Misagh Moayyed
 */
public class SAML2AuthenticatorTests {
    private final XMLObjectBuilderFactory builderFactory = Configuration.getBuilderFactory();

    private final SAMLObjectBuilder<Conditions> conditionsBuilder = (SAMLObjectBuilder<Conditions>)this.builderFactory.getBuilder(
        Conditions.DEFAULT_ELEMENT_NAME);

    private final SAMLObjectBuilder<NameID> nameIdBuilder = (SAMLObjectBuilder<NameID>)this.builderFactory.getBuilder(
        NameID.DEFAULT_ELEMENT_NAME);

    @Test
    public void verifyAttributeMapping() {
        val credentials = createCredentialsForTest(true, true);
        final Map<String, String> mappedAttributes = createMappedAttributesForTest();

        val authenticator = new SAML2Authenticator(null, null, "username", mappedAttributes);
        authenticator.init();
        authenticator.buildProfile(credentials);

        val finalProfile = credentials.getUserProfile();
        assertTrue(finalProfile.containsAttribute("mapped-display-name"));
        assertTrue(finalProfile.containsAttribute("mapped-given-name"));
        assertTrue(finalProfile.containsAttribute("mapped-surname"));
    }

    @Test
    public void keepsNameIdWhenIdentifierValuesAreSplitAcrossAttributes() {
        val credentials = createCredentialsForTest(false, false);
        credentials.setAttributes(List.of(
            new SAMLAttribute().setName("alias").setAttributeValues(List.of("first-alias")),
            new SAMLAttribute().setName("alias").setAttributeValues(List.of("second-alias"))));
        val authenticator = new SAML2Authenticator(null, null, "alias");
        authenticator.init();
        authenticator.buildProfile(credentials);
        assertEquals(credentials.getNameId().getValue(), credentials.getUserProfile().getId());
    }

    @Test
    public void usesTheIdentifierSentTwiceWithTheSameValue() {
        val credentials = createCredentialsForTest(false, false);
        credentials.setAttributes(List.of(
            new SAMLAttribute().setName("mail").setAttributeValues(List.of("alice@example.org")),
            new SAMLAttribute().setName("urn:oid:0.9.2342.19200300.100.1.3").setFriendlyName("mail")
                .setAttributeValues(List.of("alice@example.org"))));
        val authenticator = new SAML2Authenticator(null, null, "mail");
        authenticator.init();
        authenticator.buildProfile(credentials);
        assertEquals("alice@example.org", credentials.getUserProfile().getId());
    }

    @Test
    public void usesTheSingleIdentifierSelectedByFriendlyName() {
        val credentials = createCredentialsForTest(false, false);
        val authenticator = new SAML2Authenticator(null, null, "givenName");
        authenticator.init();
        authenticator.buildProfile(credentials);
        assertEquals("developer", credentials.getUserProfile().getId());
        assertEquals(credentials.getNameId().getValue(),
            credentials.getUserProfile().getAuthenticationAttribute(SAML2Authenticator.SAML_NAME_ID_VALUE));
    }

    @Test
    public void requiresTheSubjectNameIdBeforeApplyingTheIdentifierAttribute() {
        val credentials = createCredentialsForTest(false, false);
        credentials.getNameId().setValue(Pac4jConstants.EMPTY_STRING);
        val authenticator = new SAML2Authenticator(null, null, "givenName");
        authenticator.init();
        assertThrows(TechnicalException.class, () -> authenticator.buildProfile(credentials));
    }

    @Test
    public void keepsNameIdWhenTheOptionalIdentifierIsBlank() {
        val credentials = createCredentialsForTest(false, false);
        credentials.setAttributes(List.of(new SAMLAttribute().setName("alias")
            .setAttributeValues(List.of(Pac4jConstants.EMPTY_STRING))));
        val authenticator = new SAML2Authenticator(null, null, "alias");
        authenticator.init();
        authenticator.buildProfile(credentials);
        assertEquals(credentials.getNameId().getValue(), credentials.getUserProfile().getId());
        assertEquals(List.of(Pac4jConstants.EMPTY_STRING), credentials.getUserProfile().getAttribute("alias"));
    }

    @Test
    public void logsAttributeNamesWithoutTheirValues() {
        val credentials = createCredentialsForTest(false, false);
        val values = List.of("first-alias", "second-alias");
        credentials.setAttributes(List.of(new SAMLAttribute().setName("alias").setFriendlyName("alternateName")
            .setAttributeValues(values)));
        val authenticator = new SAML2Authenticator(null, null, "alias", Map.of("alias", "aliases"));
        authenticator.init();
        val logger = (Logger) LoggerFactory.getLogger(SAML2Authenticator.class);
        val previousLevel = logger.getLevel();
        val events = new ListAppender<ILoggingEvent>();
        events.start();
        logger.addAppender(events);
        try {
            logger.setLevel(Level.DEBUG);
            authenticator.buildProfile(credentials);
            assertTrue(events.list.stream().anyMatch(event -> event.getLevel() == Level.WARN
                && event.getFormattedMessage().contains("alias")));
            assertTrue(events.list.stream().noneMatch(event -> values.stream().anyMatch(event.getFormattedMessage()::contains)));
        } finally {
            logger.detachAppender(events);
            logger.setLevel(previousLevel);
            events.stop();
        }
    }

    @Test
    public void preservesBothCopiesOfConditionsInTypedJson() {
        val credentials = createCredentialsForTest(true, true);
        val conditions = credentials.getConditions();
        conditions.setNotBefore(Instant.parse("2025-03-01T10:15:30.123456789Z"));
        conditions.setNotOnOrAfter(Instant.parse("2025-03-01T11:15:30.987654321Z"));

        val restored = roundTripProfile(credentials);
        assertAll(
            () -> assertEquals(conditions.getNotBefore(), restored.getNotBefore()),
            () -> assertEquals(conditions.getNotOnOrAfter(), restored.getNotOnOrAfter()),
            () -> assertEquals(conditions.getNotBefore(),
                restored.getAttribute(SAML2Authenticator.SAML_CONDITION_NOT_BEFORE_ATTRIBUTE)),
            () -> assertEquals(conditions.getNotOnOrAfter(),
                restored.getAttribute(SAML2Authenticator.SAML_CONDITION_NOT_ON_OR_AFTER_ATTRIBUTE))
        );
    }

    @Test
    public void preservesAnIdpAttributeNamedLikeAnAbsentCondition() {
        val credentials = createCredentialsForTest(false, false);
        val values = List.of("next visit");
        val name = SAML2Authenticator.SAML_CONDITION_NOT_BEFORE_ATTRIBUTE;
        credentials.setAttributes(List.of(new SAMLAttribute().setName(name).setAttributeValues(values)));

        val restored = roundTripProfile(credentials);
        assertNull(restored.getNotBefore());
        assertEquals(values, restored.getAttribute(name));
    }

    private static SAML2Profile roundTripProfile(final SAML2AuthenticationCredentials credentials) {
        val authenticator = new SAML2Authenticator(null, null, null);
        authenticator.init();
        authenticator.buildProfile(credentials);

        val serializer = new JsonSerializer(SAML2Profile.class);
        val json = serializer.serializeToString(credentials.getUserProfile());
        val restored = (SAML2Profile) serializer.deserializeFromString(json);
        assertNotNull(restored);
        return restored;
    }

    @Test
    public void validateWithMissingNotBeforeCondition() {
        val credentials = createCredentialsForTest(false, true);
        final Map<String, String> mappedAttributes = createMappedAttributesForTest();

        val authenticator = new SAML2Authenticator(null, null, "username", mappedAttributes);
        authenticator.init();
        authenticator.buildProfile(credentials);

        val finalProfile = credentials.getUserProfile();
        assertTrue(finalProfile.containsAttribute("mapped-display-name"));
        assertTrue(finalProfile.containsAttribute("mapped-given-name"));
        assertTrue(finalProfile.containsAttribute("mapped-surname"));
    }

    @Test
    public void validateAttributeConversion() throws URISyntaxException {
        val credentials = createCredentialsForTest(false, true);
        final Map<String, String> mappedAttributes = createMappedAttributesForTest();

        val authenticator = new SAML2Authenticator(null, null, "username", mappedAttributes);
        authenticator.init();
        authenticator.buildProfile(credentials);

        val finalProfile = credentials.getUserProfile();
        authenticator.getProfileDefinition().convertAndAdd(credentials.getUserProfile(), PROFILE_ATTRIBUTE, CommonProfileDefinition.GENDER,
            List.of("m"));
        authenticator.getProfileDefinition().convertAndAdd(credentials.getUserProfile(), PROFILE_ATTRIBUTE, CommonProfileDefinition.LOCALE,
            List.of(Locale.US.toLanguageTag()));

        final String pictureUri = "http://exapmle.com/picture";
        authenticator.getProfileDefinition().convertAndAdd(credentials.getUserProfile(), PROFILE_ATTRIBUTE,
            CommonProfileDefinition.PICTURE_URL, List.of(pictureUri));

        final String profileUri = "http://exapmle.com/profile";
        authenticator.getProfileDefinition().convertAndAdd(credentials.getUserProfile(), PROFILE_ATTRIBUTE,
            CommonProfileDefinition.PROFILE_URL, List.of(profileUri));

        assertTrue(finalProfile instanceof SAML2Profile);
        var samlProfile = (SAML2Profile)finalProfile;

        assertEquals(Gender.MALE, samlProfile.getGender());
        assertEquals(Locale.US, samlProfile.getLocale());
        assertEquals(pictureUri, samlProfile.getPictureUrl().toString());
        assertEquals(profileUri, samlProfile.getProfileUrl().toString());
    }

    @Test
    public void validateInvalidAttributeConversion() {
        val credentials = createCredentialsForTest(false, true);
        final Map<String, String> mappedAttributes = createMappedAttributesForTest();

        val authenticator = new SAML2Authenticator(null, null, "username", mappedAttributes);
        authenticator.init();
        authenticator.buildProfile(credentials);

        val finalProfile = credentials.getUserProfile();
        authenticator.getProfileDefinition().convertAndAdd(credentials.getUserProfile(), PROFILE_ATTRIBUTE, CommonProfileDefinition.GENDER,
            List.of("invalid"));
        authenticator.getProfileDefinition().convertAndAdd(credentials.getUserProfile(), PROFILE_ATTRIBUTE, CommonProfileDefinition.LOCALE,
            List.of(1L));
        authenticator.getProfileDefinition().convertAndAdd(credentials.getUserProfile(), PROFILE_ATTRIBUTE,
            CommonProfileDefinition.PICTURE_URL, List.of("invalid"));
        authenticator.getProfileDefinition().convertAndAdd(credentials.getUserProfile(), PROFILE_ATTRIBUTE,
            CommonProfileDefinition.PROFILE_URL, List.of("invalid"));

        assertTrue(finalProfile instanceof SAML2Profile);
        var samlProfile = (SAML2Profile)finalProfile;

        assertEquals(Gender.UNSPECIFIED, samlProfile.getGender());
        assertNull(samlProfile.getLocale());
        assertNotNull(samlProfile.getPictureUrl());
        assertEquals("invalid", samlProfile.getPictureUrl().toString());
        assertNotNull(samlProfile.getProfileUrl());
        assertEquals("invalid", samlProfile.getProfileUrl().toString());
    }

    @Test
    public void validateWithMissingNotOnOrAfterCondition() {
        val credentials = createCredentialsForTest(true, false);
        final Map<String, String> mappedAttributes = createMappedAttributesForTest();

        val authenticator = new SAML2Authenticator(null, null, "username", mappedAttributes);
        authenticator.init();
        authenticator.buildProfile(credentials);

        val finalProfile = credentials.getUserProfile();
        assertTrue(finalProfile.containsAttribute("mapped-display-name"));
        assertTrue(finalProfile.containsAttribute("mapped-given-name"));
        assertTrue(finalProfile.containsAttribute("mapped-surname"));
    }

    @Test
    public void validateWithEmptyConditions() {
        val credentials = createCredentialsForTest(false, false);
        final Map<String, String> mappedAttributes = createMappedAttributesForTest();

        val authenticator = new SAML2Authenticator(null, null, "username", mappedAttributes);
        authenticator.init();
        authenticator.buildProfile(credentials);

        val finalProfile = credentials.getUserProfile();
        assertTrue(finalProfile.containsAttribute("mapped-display-name"));
        assertTrue(finalProfile.containsAttribute("mapped-given-name"));
        assertTrue(finalProfile.containsAttribute("mapped-surname"));
    }

    private Map<String, String> createMappedAttributesForTest() {
        final Map<String, String> mappedAttributes = new LinkedHashMap<>();
        mappedAttributes.put("urn:oid:2.16.840.1.113730.3.1.241", "mapped-display-name");
        mappedAttributes.put("urn:oid:2.5.4.42", "mapped-given-name");
        mappedAttributes.put("urn:oid:2.5.4.4", "mapped-surname");
        return mappedAttributes;
    }

    private SAML2AuthenticationCredentials createCredentialsForTest(boolean includeNotBefore, boolean includeNotOnOrAfter) {
        val nameid = nameIdBuilder.buildObject();
        nameid.setValue("pac4j");
        nameid.setSPNameQualifier("pac4j");
        nameid.setNameQualifier("pac4j");
        nameid.setSPProvidedID("pac4j");

        val conditions = conditionsBuilder.buildObject();

        if (includeNotBefore) {
            conditions.setNotBefore(Instant.now());
        }

        if (includeNotOnOrAfter) {
            conditions.setNotOnOrAfter(Instant.now());
        }

        final List<String> contexts = new ArrayList<>();
        contexts.add("cas-context");

        final List<Attribute> attributes = new ArrayList<>();

        attributes.add(createAttribute("username", "username", "pac4j"));
        attributes.add(createAttribute("displayName", "urn:oid:2.16.840.1.113730.3.1.241", "Pac4j Library"));
        attributes.add(createAttribute("givenName", "urn:oid:2.5.4.42", "developer"));
        attributes.add(createAttribute("surname", "urn:oid:2.5.4.4", "security"));

        val credentials = new SAML2AuthenticationCredentials(SAML2AuthenticationCredentials.SAMLNameID.from(nameid),
            "example.issuer.com",
            SAML2AuthenticationCredentials.SAMLAttribute.from(new SimpleSAML2AttributeConverter(), attributes), conditions, "session-index",
            contexts, List.of(),
            UUID.randomUUID().toString());
        return credentials;
    }

    private Attribute createAttribute(final String friendlyName, final String name, final String value) {
        val attributeBuilder = (SAMLObjectBuilder<Attribute>)this.builderFactory.getBuilder(Attribute.DEFAULT_ELEMENT_NAME);

        val attr = attributeBuilder.buildObject();
        attr.setFriendlyName(friendlyName);
        attr.setName(name);

        val attrValue = mock(XMLObject.class);
        val dom = mock(Element.class);
        when(dom.getTextContent()).thenReturn(value);
        when(attrValue.getDOM()).thenReturn(dom);
        when(attrValue.getSchemaType()).thenReturn(new QName(" http://www.w3.org/2001/XMLSchema", "string", "xs"));

        attr.getAttributeValues().add(attrValue);
        return attr;
    }
}
