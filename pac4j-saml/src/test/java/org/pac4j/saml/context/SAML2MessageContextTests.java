package org.pac4j.saml.context;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.core.Response;
import org.opensaml.saml.saml2.metadata.AssertionConsumerService;
import org.opensaml.saml.saml2.metadata.SPSSODescriptor;
import org.pac4j.core.context.CallContext;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Tests assertion consumer service selection in the SAML message context.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public class SAML2MessageContextTests {

    @Test
    public void selectsTheReceivedBindingWhenTwoServicesShareTheDestination() {
        val callback = "https://sp.example.org/callback";
        val post = Mockito.mock(AssertionConsumerService.class);
        Mockito.when(post.getLocation()).thenReturn(callback);
        Mockito.when(post.getBinding()).thenReturn(SAMLConstants.SAML2_POST_BINDING_URI);
        val artifact = Mockito.mock(AssertionConsumerService.class);
        Mockito.when(artifact.getLocation()).thenReturn(callback);
        Mockito.when(artifact.getBinding()).thenReturn(SAMLConstants.SAML2_ARTIFACT_BINDING_URI);
        val descriptor = Mockito.mock(SPSSODescriptor.class);
        Mockito.when(descriptor.getAssertionConsumerServices()).thenReturn(List.of(post, artifact));
        val response = Mockito.mock(Response.class);
        Mockito.when(response.getDestination()).thenReturn(callback);
        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.getSAMLSelfMetadataContext().setRoleDescriptor(descriptor);

        assertSame(post, context.getSPAssertionConsumerService(response));
        context.getSAMLBindingContext().setBindingUri(SAMLConstants.SAML2_ARTIFACT_BINDING_URI);
        assertSame(artifact, context.getSPAssertionConsumerService(response));
    }
}
