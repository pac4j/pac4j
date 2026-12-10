package org.pac4j.saml.logout;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.opensaml.saml.common.messaging.context.SAMLSelfEntityContext;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.core.LogoutRequest;
import org.opensaml.saml.saml2.metadata.impl.SingleLogoutServiceBuilder;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.http.WithContentAction;
import org.pac4j.core.exception.http.WithLocationAction;
import org.pac4j.saml.client.SAML2Client;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.context.SAML2MessageContext;
import org.pac4j.saml.context.SAMLContextProvider;
import org.pac4j.saml.logout.impl.SAML2LogoutRequestMessageSender;
import org.pac4j.saml.profile.SAML2Profile;
import org.pac4j.saml.transport.Pac4jSAMLResponse;
import org.pac4j.test.context.MockWebContext;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests how SAML logout actions use client components and return the encoded request.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public class SAML2LogoutActionBuilderTests {

    private static final String LOGOUT_URL = "https://idp.example.org/logout";

    private final CallContext ctx = new CallContext(MockWebContext.create(), null);
    private final SAML2Client client = new SAML2Client(new SAML2Configuration());
    private final SAMLContextProvider contextProvider = Mockito.mock(SAMLContextProvider.class);
    private final SAML2MessageContext samlContext = Mockito.mock(SAML2MessageContext.class);
    private final SAML2LogoutRequestMessageSender sender = Mockito.mock(SAML2LogoutRequestMessageSender.class);
    private final Pac4jSAMLResponse response = Mockito.mock(Pac4jSAMLResponse.class);
    private final SAML2Profile profile = new SAML2Profile();

    @BeforeEach
    void setUp() {
        profile.setId("user");
        Mockito.when(contextProvider.buildContext(ctx, client)).thenReturn(samlContext);
        val endpoint = new SingleLogoutServiceBuilder().buildObject();
        endpoint.setLocation(LOGOUT_URL);
        Mockito.when(samlContext.getIDPSingleLogoutService(Mockito.anyString())).thenReturn(endpoint);
        val self = new SAMLSelfEntityContext();
        self.setEntityId("urn:pac4j:sp");
        Mockito.when(samlContext.getSAMLSelfEntityContext()).thenReturn(self);
        Mockito.when(samlContext.getProfileRequestContextOutboundMessageTransportResponse()).thenReturn(response);
    }

    @Test
    public void returnsTheFormForPostSimpleSign() {
        client.getConfiguration().setSpLogoutRequestBindingType(SAMLConstants.SAML2_POST_SIMPLE_SIGN_BINDING_URI);
        client.setContextProvider(contextProvider).setStateGenerator(context -> "state").setLogoutRequestMessageSender(sender);
        val form = """
            <body onload="document.forms[0].submit()">
                <form action="https://idp.example.org/logout" method="post">
                    <input type="hidden" name="SAMLRequest" value="request"/>
                    <input type="hidden" name="Signature" value="signature"/>
                    <input type="hidden" name="SigAlg" value="algorithm"/>
                </form>
            </body>
            """;
        Mockito.when(response.getOutgoingContent()).thenReturn(form);
        val action = new SAML2LogoutActionBuilder(client).getLogoutAction(ctx, profile, null).orElseThrow();
        assertEquals(form, assertInstanceOf(WithContentAction.class, action).getContent());
    }

    @Test
    public void usesTheSenderAndStateGeneratorInstalledAfterConstruction() {
        client.getConfiguration().setSpLogoutRequestBindingType(SAMLConstants.SAML2_REDIRECT_BINDING_URI);
        val builder = new SAML2LogoutActionBuilder(client);
        client.setContextProvider(contextProvider).setStateGenerator(context -> "state").setLogoutRequestMessageSender(sender);
        Mockito.when(response.getRedirectUrl()).thenReturn(LOGOUT_URL);
        val action = builder.getLogoutAction(ctx, profile, null).orElseThrow();
        assertEquals(LOGOUT_URL, assertInstanceOf(WithLocationAction.class, action).getLocation());
        Mockito.verify(sender).sendMessage(Mockito.eq(samlContext), Mockito.any(LogoutRequest.class), Mockito.eq("state"));
    }
}
