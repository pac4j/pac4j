package org.pac4j.saml.logout.impl;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.metadata.impl.IDPSSODescriptorBuilder;
import org.opensaml.saml.saml2.metadata.impl.SingleLogoutServiceBuilder;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.context.SAML2MessageContext;
import org.pac4j.saml.profile.SAML2Profile;
import org.pac4j.saml.util.Configuration;

import static org.junit.jupiter.api.Assertions.*;
import static org.pac4j.saml.credentials.authenticator.SAML2Authenticator.SAML_NAME_ID_VALUE;

/**
 * Tests the identifiers and destinations in outbound SAML logout messages.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public class SAML2LogoutMessageBuilderTests {

    private static final String BINDING = SAMLConstants.SAML2_REDIRECT_BINDING_URI;

    private final SAML2MessageContext context = new SAML2MessageContext(null);

    @BeforeEach
    void setUp() {
        assertNotNull(Configuration.getBuilderFactory());
        val descriptor = new IDPSSODescriptorBuilder().buildObject();
        val endpoint = new SingleLogoutServiceBuilder().buildObject();
        endpoint.setBinding(BINDING);
        endpoint.setLocation("https://idp.example.org/logout");
        descriptor.getSingleLogoutServices().add(endpoint);
        context.getSAMLPeerMetadataContext().setRoleDescriptor(descriptor);
        context.getSAMLSelfEntityContext().setEntityId("urn:pac4j:sp");
    }

    @Test
    public void usesTheOriginalNameIdWhenAvailable() {
        val configuration = new SAML2Configuration().setSpLogoutRequestBindingType(BINDING);
        val builder = new SAML2LogoutRequestBuilder(configuration);
        val profile = new SAML2Profile();
        profile.setId("local-user");
        assertEquals("local-user", builder.build(context, profile).getNameID().getValue());
        profile.addAuthenticationAttribute(SAML_NAME_ID_VALUE, "idp-subject");
        assertEquals("idp-subject", builder.build(context, profile).getNameID().getValue());
        assertEquals("local-user", profile.getId());
    }

    @Test
    public void usesTheResponseLocationWhenAdvertised() {
        val builder = new SAML2LogoutResponseBuilder(BINDING);
        val endpoint = context.getIDPSingleLogoutService(BINDING);
        assertEquals(endpoint.getLocation(), builder.build(context).getDestination());
        endpoint.setResponseLocation("https://idp.example.org/logout/response");
        assertEquals(endpoint.getResponseLocation(), builder.build(context).getDestination());
    }
}
