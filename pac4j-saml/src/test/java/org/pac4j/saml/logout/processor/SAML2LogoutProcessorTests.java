package org.pac4j.saml.logout.processor;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.core.impl.LogoutRequestBuilder;
import org.pac4j.core.config.properties.KeystoreProperties;
import org.pac4j.core.config.properties.ResourceProperties;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.http.AutomaticFormPostAction;
import org.pac4j.core.exception.http.HttpAction;
import org.pac4j.core.exception.http.OkAction;
import org.pac4j.core.logout.LogoutType;
import org.pac4j.saml.client.SAML2Client;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.context.SAML2MessageContext;
import org.pac4j.saml.credentials.SAML2Credentials;
import org.pac4j.saml.metadata.SAML2InMemoryMetadataGenerator;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;
import org.springframework.core.io.ByteArrayResource;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the logout responses returned by the SAML client to the identity provider.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public class SAML2LogoutProcessorTests {

    @Test
    public void returnsTheCompleteSimpleSignResponseForm() {
        val client = newClient(SAMLConstants.SAML2_POST_SIMPLE_SIGN_BINDING_URI);
        val action = processLogoutRequest(client);
        assertEquals(OkAction.class, action.getClass());
        val form = ((OkAction) action).getContent();
        assertTrue(form.contains("name=\"SAMLResponse\""));
        assertTrue(form.contains("name=\"RelayState\" value=\"relay\""));
        assertTrue(form.contains("name=\"Signature\""));
        assertTrue(form.contains("name=\"SigAlg\""));
    }

    @Test
    public void sendsTheResponseWithAProcessorInstalledBeforeClientInitialization() {
        val client = newClient(SAMLConstants.SAML2_POST_BINDING_URI);
        client.setLogoutProcessor(new SAML2LogoutProcessor(client));
        val action = assertInstanceOf(AutomaticFormPostAction.class, processLogoutRequest(client));
        assertEquals("https://idp.example.org/logout", action.getUrl());
        assertEquals("relay", action.getData().get("RelayState"));
        assertTrue(action.getData().containsKey("SAMLResponse"));
    }

    private SAML2Client newClient(final String binding) {
        val metadata = """
            <EntityDescriptor xmlns="urn:oasis:names:tc:SAML:2.0:metadata" entityID="urn:pac4j:idp">
                <IDPSSODescriptor protocolSupportEnumeration="urn:oasis:names:tc:SAML:2.0:protocol">
                    <SingleLogoutService Binding="LOGOUT_BINDING" Location="https://idp.example.org/logout"/>
                    <SingleSignOnService Binding="urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST" Location="https://idp.example.org/login"/>
                </IDPSSODescriptor>
            </EntityDescriptor>
            """.replace("LOGOUT_BINDING", binding);
        val configuration = new SAML2Configuration(
            new KeystoreProperties("classpath:samlKeystore.jks")
                .setKeystorePassword("pac4j-demo-passwd").setPrivateKeyPassword("pac4j-demo-passwd"),
            new ResourceProperties().setResource(new ByteArrayResource(metadata.getBytes(StandardCharsets.UTF_8))));
        configuration.setMetadataGenerator(new SAML2InMemoryMetadataGenerator());
        configuration.setSpLogoutResponseBindingType(binding);
        configuration.setSpLogoutRequestSigned(true);
        val client = new SAML2Client(configuration);
        client.setCallbackUrl("https://sp.example.org/callback");
        return client;
    }

    private HttpAction processLogoutRequest(final SAML2Client client) {
        val ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
        val inbound = new SAML2MessageContext(ctx);
        val request = new LogoutRequestBuilder().buildObject();
        request.setID("_logout");
        inbound.getMessageContext().setMessage(request);
        inbound.getSAMLBindingContext().setRelayState("relay");
        return client.processLogout(ctx, new SAML2Credentials(LogoutType.FRONT, inbound));
    }
}
