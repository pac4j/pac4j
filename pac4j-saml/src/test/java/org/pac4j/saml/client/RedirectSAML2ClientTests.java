package org.pac4j.saml.client;

import lombok.val;
import org.apache.hc.core5.net.URLEncodedUtils;
import org.junit.jupiter.api.Test;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.core.AuthnContext;
import org.opensaml.saml.saml2.core.AuthnContextComparisonTypeEnumeration;
import org.opensaml.saml.saml2.metadata.Endpoint;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.WebContext;
import org.pac4j.test.context.session.MockSessionStore;
import org.pac4j.core.context.session.SessionStore;
import org.pac4j.core.exception.http.FoundAction;
import org.pac4j.core.exception.http.WithLocationAction;
import org.pac4j.saml.context.SAML2MessageContext;
import org.pac4j.saml.sso.impl.SAML2WebSSOMessageSender;
import org.pac4j.saml.state.SAML2StateGenerator;
import org.pac4j.test.context.MockWebContext;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Redirection tests on the {@link SAML2Client}.
 */
public final class RedirectSAML2ClientTests extends AbstractSAML2ClientTests {

    public RedirectSAML2ClientTests() {
        super();
    }

    @Test
    public void selectsTheEndpointUsingTheRequestConfiguration() {
        val client = getClient();
        client.init();
        client.setWebSsoMessageSender(new SAML2WebSSOMessageSender(client.getSignatureSigningParametersProvider(),
            getAuthnRequestBindingType(), true, false) {
            @Override
            protected Endpoint getEndpoint(final SAML2MessageContext context) {
                return context.getIDPSingleSignOnService(context.getSaml2Configuration().getAuthnRequestBindingType());
            }
        });

        val ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
        val action = (WithLocationAction) client.getRedirectionAction(ctx).orElseThrow();
        assertTrue(action.getLocation().startsWith("https://idp.testshib.org/idp/profile/SAML2/Redirect/SSO?"));
    }

    @Test
    public void testCustomSpEntityIdForRedirectBinding() {
        val client = getClient();
        client.getConfiguration().setServiceProviderEntityId("http://localhost:8080/callback");
        client.getConfiguration().setUseNameQualifier(true);

        WithLocationAction action = (FoundAction) client.getRedirectionAction(
            new CallContext(MockWebContext.create(), new MockSessionStore())).get();
        val inflated = getInflatedAuthnRequest(action.getLocation());

        val issuerJdk11 = "<saml2:Issuer "
                + "xmlns:saml2=\"urn:oasis:names:tc:SAML:2.0:assertion\" "
                + "Format=\"urn:oasis:names:tc:SAML:2.0:nameid-format:entity\" "
                + "NameQualifier=\"http://localhost:8080/callback\">http://localhost:8080/callback</saml2:Issuer>";
        assertTrue(inflated.contains(issuerJdk11));
    }

    @Test
    public void testStandardSpEntityIdForRedirectBinding() {
        val client = getClient();
        client.getConfiguration().setServiceProviderEntityId("http://localhost:8080/callback");

        WithLocationAction action = (FoundAction) client.getRedirectionAction(
            new CallContext(MockWebContext.create(), new MockSessionStore())).get();
        val inflated = getInflatedAuthnRequest(action.getLocation());

        val issuerJdk11 = "<saml2:Issuer "
            + "xmlns:saml2=\"urn:oasis:names:tc:SAML:2.0:assertion\" "
            + "Format=\"urn:oasis:names:tc:SAML:2.0:nameid-format:entity\">http://localhost:8080/callback</saml2:Issuer>";
        assertTrue(inflated.contains(issuerJdk11));
    }

    @Test
    public void testForceAuthIsSetForRedirectBinding() {
        val client = getClient();
        client.getConfiguration().setForceAuth(true);
        WithLocationAction action = (FoundAction) client.getRedirectionAction(
            new CallContext(MockWebContext.create(), new MockSessionStore())).get();
        assertTrue(getInflatedAuthnRequest(action.getLocation()).contains("ForceAuthn=\"true\""));
    }

    @Test
    public void testSetComparisonTypeWithRedirectBinding() {
        val client = getClient();
        client.getConfiguration().getAuthnContextClassRefs().add(AuthnContext.PPT_AUTHN_CTX);
        client.getConfiguration().setComparisonType(AuthnContextComparisonTypeEnumeration.EXACT.toString());
        WithLocationAction action = (FoundAction) client.getRedirectionAction(
            new CallContext(MockWebContext.create(), new MockSessionStore())).get();
        assertTrue(getInflatedAuthnRequest(action.getLocation()).contains("Comparison=\"exact\""));
    }

    @Test
    public void testNameIdPolicyFormat() {
        val client = getClient();
        client.getConfiguration().setNameIdPolicyFormat("urn:oasis:names:tc:SAML:1.1:nameid-format:emailAddress");
        WithLocationAction action = (FoundAction) client.getRedirectionAction(
            new CallContext(MockWebContext.create(), new MockSessionStore())).get();
        val loc = action.getLocation();
        assertTrue(getInflatedAuthnRequest(loc).contains("<saml2p:NameIDPolicy AllowCreate=\"true\" " +
                "Format=\"urn:oasis:names:tc:SAML:1.1:nameid-format:emailAddress\"/></saml2p:AuthnRequest>"));
    }

    @Test
    public void testAuthnContextClassRef() {
        val client = getClient();
        client.getConfiguration().setComparisonType(AuthnContextComparisonTypeEnumeration.EXACT.toString());
        client.getConfiguration()
            .setAuthnContextClassRefs(List.of("urn:oasis:names:tc:SAML:2.0:ac:classes:PasswordProtectedTransport"));
        WithLocationAction action = (FoundAction) client.getRedirectionAction(
            new CallContext(MockWebContext.create(), new MockSessionStore())).get();

        val checkClass = "<saml2p:RequestedAuthnContext Comparison=\"exact\"><saml2:AuthnContextClassRef " +
                "xmlns:saml2=\"urn:oasis:names:tc:SAML:2.0:assertion\">" +
                "urn:oasis:names:tc:SAML:2.0:ac:classes:PasswordProtectedTransport</saml2:AuthnContextClassRef>" +
                "</saml2p:RequestedAuthnContext>";

        assertTrue(getInflatedAuthnRequest(action.getLocation()).contains(checkClass));
    }

    @Test
    public void testRelayState() {
        val client = getClient();
        final WebContext context = MockWebContext.create();
        final SessionStore sessionStore = new MockSessionStore();
        sessionStore.set(context, SAML2StateGenerator.SAML_RELAY_STATE_ATTRIBUTE, "relayState");
        WithLocationAction action = (FoundAction) client.getRedirectionAction(new CallContext(context, sessionStore)).get();
        assertTrue(action.getLocation().contains("RelayState=relayState"));
    }

    @Override
    protected String getCallbackUrl() {
        return "http://localhost:8080/callback?client_name=" + SAML2Client.class.getSimpleName();
    }

    @Override
    protected String getAuthnRequestBindingType() {
        return SAMLConstants.SAML2_REDIRECT_BINDING_URI;
    }

    private static String getInflatedAuthnRequest(final String location) {
        val pairs = URLEncodedUtils.parse(java.net.URI.create(location), StandardCharsets.UTF_8);
        val inflater = new Inflater(true);
        val decodedRequest = Base64.getDecoder().decode(pairs.get(0).getValue());
        val is = new ByteArrayInputStream(decodedRequest);
        val inputStream = new InflaterInputStream(is, inflater);
        val reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
        String line;
        val bldr = new StringBuilder();
        try {
            while ((line = reader.readLine()) != null) {
                bldr.append(line);
            }
        } catch (final IOException e) {
            throw new RuntimeException(e);
        }
        return bldr.toString();
    }
}
