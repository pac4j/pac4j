package org.pac4j.saml.transport;

import lombok.val;
import org.apache.hc.core5.net.URLEncodedUtils;
import org.junit.jupiter.api.Test;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.opensaml.messaging.context.MessageContext;
import org.opensaml.saml.common.SAMLObject;
import org.opensaml.saml.common.binding.SAMLBindingSupport;
import org.opensaml.saml.common.messaging.context.SAMLBindingContext;
import org.opensaml.saml.saml2.core.impl.AuthnRequestImpl;
import org.opensaml.security.credential.CredentialSupport;
import org.opensaml.xmlsec.SignatureSigningParameters;
import org.opensaml.xmlsec.context.SecurityParametersContext;
import org.opensaml.xmlsec.signature.support.SignatureConstants;
import org.pac4j.core.context.CallContext;
import org.pac4j.test.context.session.MockSessionStore;
import org.pac4j.saml.util.Configuration;
import org.pac4j.test.context.MockWebContext;

import java.io.StringReader;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link Pac4jHTTPRedirectDeflateDecoder}.
 *
 * @author Jerome Leleu
 * @since 3.4.0
 */
public class Pac4jHTTPRedirectDeflateDecoderTest {

    private static final String AUTHN_REQUEST = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><saml2p:AuthnRequest "
        + "xmlns:saml2p=\"urn:oasis:names:tc:SAML:2.0:protocol\" AssertionConsumerServiceURL=\"http://localhost:8081/callback"
        + "?client_name=SAML2Client\" ForceAuthn=\"false\" IssueInstant=\"2018-10-05T14:52:47.084Z\" "
        + "ProtocolBinding=\"urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST\" Version=\"2.0\"><saml2:Issuer "
        + "xmlns:saml2=\"urn:oasis:names:tc:SAML:2.0:assertion\">http://localhost:8081/callback</saml2:Issuer><saml2p:NameIDPolicy "
        + "AllowCreate=\"true\"/></saml2p:AuthnRequest>";

    private static final String ENDPOINT_URL_WITH_QUERY_PARAMS = "https://localhost/some/path?" +
        "qp=0000&" +
        "SAMLRequest=fakeRequest&" +
        "RelayState=RelayStateShouldBeRemoved&" +
        "SigAlg=SigAlgShouldBeRemoved&" +
        "Signature=SignatureShouldBeRemoved";

    @Test
    public void testEncodeDecode() throws Exception {
        val webContext = MockWebContext.create();

        val xmlObject = XMLObjectSupport.unmarshallFromReader(Configuration.getParserPool(), new StringReader(AUTHN_REQUEST));

        val encoder =
            new Pac4jHTTPRedirectDeflateEncoder(new DefaultPac4jSAMLResponse(webContext), false);
        val message = encoder.deflateAndBase64Encode((SAMLObject) xmlObject);

        webContext.addRequestParameter("SAMLResponse", message);
        val decoder = new Pac4jHTTPRedirectDeflateDecoder(new CallContext(webContext, new MockSessionStore()));
        decoder.setParserPool(Configuration.getParserPool());
        decoder.initialize();
        decoder.decode();

        assertTrue(decoder.getMessageContext().getMessage() instanceof AuthnRequestImpl);
        assertFalse(decoder.getMessageContext().getSubcontext(SAMLBindingContext.class).hasBindingSignature());
    }

    @Test
    public void testBuildRedirectUrlWithExistingQueryParameters() throws Exception {
        val webContext = MockWebContext.create();

        val xmlObject = XMLObjectSupport.unmarshallFromReader(Configuration.getParserPool(), new StringReader(AUTHN_REQUEST));

        val encoder =
            new Pac4jHTTPRedirectDeflateEncoder(new DefaultPac4jSAMLResponse(webContext), false);
        val messageContext = new MessageContext();
        messageContext.setMessage(xmlObject);

        val encodedMessage = encoder.deflateAndBase64Encode((SAMLObject) xmlObject);
        val redirectURL = encoder.buildRedirectURL(messageContext, ENDPOINT_URL_WITH_QUERY_PARAMS, encodedMessage);

        assertTrue(redirectURL.contains("qp=0000"));
        assertTrue(redirectURL.contains("SAMLRequest"));
        assertFalse(redirectURL.contains("SAMLRequest=fakeRequest"));
        assertFalse(redirectURL.contains("RelayState"));
        assertFalse(redirectURL.contains("SigAlg"));
        assertFalse(redirectURL.contains("Signature"));
    }

    @Test
    public void signsTheBindingParametersWhenTheEndpointHasAQuery() throws Exception {
        val keyPair = KeyPairGenerator.getInstance("RSA").generateKeyPair();
        val signing = new SignatureSigningParameters();
        signing.setSigningCredential(CredentialSupport.getSimpleCredential(keyPair.getPublic(), keyPair.getPrivate()));
        signing.setSignatureAlgorithm(SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256);
        val context = new MessageContext();
        context.ensureSubcontext(SecurityParametersContext.class).setSignatureSigningParameters(signing);
        val request = XMLObjectSupport.unmarshallFromReader(Configuration.getParserPool(), new StringReader(AUTHN_REQUEST));
        context.setMessage(request);
        SAMLBindingSupport.setRelayState(context, "state");
        val encoder = new Pac4jHTTPRedirectDeflateEncoder(new DefaultPac4jSAMLResponse(MockWebContext.create()), true);

        val target = encoder.buildRedirectURL(context, ENDPOINT_URL_WITH_QUERY_PARAMS, encoder.deflateAndBase64Encode(request));
        val query = URI.create(target).getRawQuery();
        assertTrue(query.startsWith("qp=0000&SAMLRequest="));
        val signed = query.substring(query.indexOf("SAMLRequest="), query.indexOf("&Signature="));
        val signature = URLDecoder.decode(query.substring(query.indexOf("&Signature=") + "&Signature=".length()), StandardCharsets.UTF_8);
        val verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(keyPair.getPublic());
        verifier.update(signed.getBytes(StandardCharsets.UTF_8));
        assertTrue(verifier.verify(Base64.getDecoder().decode(signature)));

        val web = MockWebContext.create();
        URLEncodedUtils.parse(query, StandardCharsets.UTF_8).forEach(field -> web.addRequestParameter(field.getName(), field.getValue()));
        val decoder = new Pac4jHTTPRedirectDeflateDecoder(new CallContext(web, new MockSessionStore()));
        decoder.setParserPool(Configuration.getParserPool());
        decoder.initialize();
        decoder.decode();
        val binding = decoder.getMessageContext().getSubcontext(SAMLBindingContext.class);
        assertTrue(binding.hasBindingSignature());
        assertTrue(binding.isIntendedDestinationEndpointURIRequired());
    }

}
