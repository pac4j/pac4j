package org.pac4j.saml.sso.impl;

import lombok.val;
import net.shibboleth.shared.resolver.CriteriaSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.opensaml.saml.common.messaging.context.SAMLPeerEntityContext;
import org.opensaml.saml.saml2.core.Audience;
import org.opensaml.saml.saml2.core.AudienceRestriction;
import org.opensaml.saml.saml2.core.AuthnContext;
import org.opensaml.saml.saml2.core.AuthnRequest;
import org.opensaml.saml.saml2.core.AuthnStatement;
import org.opensaml.saml.saml2.core.Response;
import org.opensaml.saml.saml2.core.SubjectConfirmation;
import org.opensaml.saml.saml2.core.impl.NameIDBuilder;
import org.opensaml.saml.saml2.encryption.Decrypter;
import org.opensaml.saml.saml2.metadata.AssertionConsumerService;
import org.opensaml.saml.saml2.metadata.Endpoint;
import org.opensaml.saml.saml2.metadata.SPSSODescriptor;
import org.opensaml.security.SecurityException;
import org.opensaml.xmlsec.signature.Signature;
import org.opensaml.xmlsec.signature.support.SignatureTrustEngine;
import org.pac4j.core.config.properties.KeystoreProperties;
import org.pac4j.core.config.properties.ResourceProperties;
import org.pac4j.core.context.CallContext;
import org.pac4j.test.context.session.MockSessionStore;
import org.pac4j.core.logout.handler.DefaultSessionLogoutHandler;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.context.SAML2MessageContext;
import org.pac4j.saml.credentials.SAML2AuthenticationCredentials;
import org.pac4j.saml.crypto.SAML2SignatureTrustEngineProvider;
import org.pac4j.saml.exceptions.*;
import org.pac4j.saml.replay.InMemoryReplayCacheProvider;
import org.pac4j.saml.store.SAMLMessageStore;
import org.pac4j.saml.util.Configuration;
import org.pac4j.saml.util.ExcludingParametersURIComparator;
import org.pac4j.test.context.MockWebContext;
import org.springframework.core.io.FileSystemResource;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class SAML2DefaultResponseValidatorTests {

    private static final String SAMPLE_RESPONSE_FILE_NAME = "sample_authn_response.xml";

    private static SAML2AuthnResponseValidator createResponseValidatorWithSigningValidationOf(final SAML2Configuration saml2Configuration) {
        val trustEngineProvider = mock(SAML2SignatureTrustEngineProvider.class);
        val engine = mock(SignatureTrustEngine.class);

        try {
            when(engine.validate(any(Signature.class), any(CriteriaSet.class))).thenReturn(true);
        } catch (final SecurityException ex) {
            fail();
        }
        when(trustEngineProvider.build()).thenReturn(engine);
        val decrypter = mock(Decrypter.class);
        return new SAML2AuthnResponseValidator(
            trustEngineProvider,
            decrypter,
            new InMemoryReplayCacheProvider(),
            saml2Configuration,
            new DefaultSessionLogoutHandler());
    }

    protected static SAML2Configuration getSaml2Configuration(final boolean wantsAssertionsSigned, final boolean wantsResponsesSigned) {
        val cfg = new SAML2Configuration(
            new KeystoreProperties("target/samlKeystore.jks").setKeystorePassword("pac4j-demo-passwd")
                .setPrivateKeyPassword("pac4j-demo-passwd").setForceKeystoreGeneration(true),
            new ResourceProperties("classpath:testshib-providers.xml"));

        cfg.setMaximumAuthenticationLifetime(3600);
        cfg.setServiceProviderEntityId("urn:mace:saml:pac4j.org");
        cfg.setForceServiceProviderMetadataGeneration(true);
        cfg.setWantsAssertionsSigned(wantsAssertionsSigned);
        cfg.setWantsResponsesSigned(wantsResponsesSigned);
        cfg.getServiceProviderMetadata().setResource(new FileSystemResource(new File("target", "sp-metadata.xml").getAbsolutePath()));
        return cfg;
    }

    private static Response getResponse() throws Exception {
        val file = new File(SAML2DefaultResponseValidatorTests.class.getClassLoader().
            getResource(SAMPLE_RESPONSE_FILE_NAME).getFile());

        val xmlObject = XMLObjectSupport.unmarshallFromReader(
            Configuration.getParserPool(),
            new InputStreamReader(new FileInputStream(file), Charset.defaultCharset()));

        val response = (Response) xmlObject;
        response.setIssueInstant(Instant.now());
        response.getAssertions().forEach(assertion -> {
            assertion.setIssueInstant(Instant.now());
            assertion.getSubject().getSubjectConfirmations().get(0).setMethod(SubjectConfirmation.METHOD_BEARER);
            assertion.getSubject().getSubjectConfirmations().get(0).
                getSubjectConfirmationData().setNotOnOrAfter(Instant.now());
            assertion.getConditions().setNotOnOrAfter(Instant.now());
            assertion.getAuthnStatements().forEach(authnStatement -> authnStatement.setAuthnInstant(
                Instant.now()));
        });
        return response;
    }

    @Test
    public void testDoesNotWantAssertionsSignedWithNullSPSSODescriptor() {
        var saml2Configuration = getSaml2Configuration(false, false);
        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(saml2Configuration);
        assertNull(context.getSPSSODescriptor(), "Expected SPSSODescriptor to be null");
        assertFalse(validator.wantsAssertionsSigned(context), "Expected wantAssertionsSigned == false");
    }

    @Test
    public void testWantsAssertionsSignedWithNullSPSSODescriptor() {
        var saml2Configuration = getSaml2Configuration(true, false);
        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(saml2Configuration);
        assertNull(context.getSPSSODescriptor(), "Expected SPSSODescriptor to be null");
        assertTrue(validator.wantsAssertionsSigned(context), "Expected wantAssertionsSigned == true");
    }

    @Test
    public void testDoesNotWantAssertionsSignedWithValidSPSSODescriptor() {
        var saml2Configuration = getSaml2Configuration(false, false);
        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(saml2Configuration);

        val samlSelfMetadataContext = context.getSAMLSelfMetadataContext();
        val roleDescriptor = mock(SPSSODescriptor.class);
        when(roleDescriptor.getWantAssertionsSigned()).thenReturn(false);
        samlSelfMetadataContext.setRoleDescriptor(roleDescriptor);

        assertNotNull(context.getSPSSODescriptor(), "Expected SPSSODescriptor to not be null");
        assertFalse(validator.wantsAssertionsSigned(context), "Expected wantAssertionsSigned == false");
    }

    @Test
    public void testWantsAssertionsSignedWithValidSPSSODescriptor() {
        var saml2Configuration = getSaml2Configuration(true, false);
        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(saml2Configuration);

        val samlSelfMetadataContext = context.getSAMLSelfMetadataContext();
        val roleDescriptor = mock(SPSSODescriptor.class);
        when(roleDescriptor.getWantAssertionsSigned()).thenReturn(true);
        samlSelfMetadataContext.setRoleDescriptor(roleDescriptor);

        assertNotNull(context.getSPSSODescriptor(), "Expected SPSSODescriptor to not be null");
        assertTrue(validator.wantsAssertionsSigned(context), "Expected wantAssertionsSigned == true");
    }

    @Test
    public void testNameIdAsAttribute() throws Exception {
        val saml2Configuration = getSaml2Configuration(false, false);
        saml2Configuration.setUriComparator(new ExcludingParametersURIComparator());
        saml2Configuration.setAllSignatureValidationDisabled(true);
        saml2Configuration.setNameIdAttribute("email");

        val response = getResponse();
        response.setSignature(null);
        response.getAssertions().get(0).setSignature(null);
        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(saml2Configuration);
        context.getMessageContext().setMessage(response);

        val samlSelfEntityContext = context.getSAMLSelfEntityContext();
        samlSelfEntityContext.setEntityId("https://auth.izslt.it");
        val samlSelfMetadataContext = context.getSAMLSelfMetadataContext();
        val roleDescriptor = mock(SPSSODescriptor.class);
        when(roleDescriptor.getWantAssertionsSigned()).thenReturn(false);
        samlSelfMetadataContext.setRoleDescriptor(roleDescriptor);

        val samlEndpointContext = context.getSAMLEndpointContext();
        val endpoint = mock(Endpoint.class);
        when(endpoint.getLocation()).thenReturn("https://auth.izslt.it/cas/login?client_name=idptest");
        samlEndpointContext.setEndpoint(endpoint);

        var credentials = (SAML2AuthenticationCredentials) validator.validate(context);
        assertEquals("longosibilla@libero.it", credentials.getNameId().getValue());
    }

    @Test
    public void usesTheSubjectNameIdWhenTheConfiguredAttributeHasNoValue() {
        val configuration = getSaml2Configuration(false, false);
        configuration.setNameIdAttribute("email");
        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(configuration);
        val subjectNameId = new NameIDBuilder().buildObject();
        subjectNameId.setValue("subject-123");
        context.getSAMLSubjectNameIdentifierContext().setSubjectNameIdentifier(subjectNameId);
        val attribute = new SAML2AuthenticationCredentials.SAMLAttribute().setName("email");
        val validator = createResponseValidatorWithSigningValidationOf(configuration);
        assertEquals(subjectNameId.getValue(), validator.determineNameID(context, List.of(attribute)).getValue());
    }

    @Test
    public void testAuthnContextClassRefValidation() throws Exception {
        val saml2Configuration = getSaml2Configuration(false, false);
        saml2Configuration.setUriComparator(new ExcludingParametersURIComparator());
        saml2Configuration.setAllSignatureValidationDisabled(true);
        saml2Configuration.getAuthnContextClassRefs().add(AuthnContext.PASSWORD_AUTHN_CTX);
        saml2Configuration.getAuthnContextClassRefs().add(AuthnContext.PPT_AUTHN_CTX);

        val response = getResponse();
        response.setSignature(null);
        response.getAssertions().get(0).setSignature(null);
        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(saml2Configuration);
        context.getMessageContext().setMessage(response);

        val samlSelfEntityContext = context.getSAMLSelfEntityContext();
        samlSelfEntityContext.setEntityId("https://auth.izslt.it");
        val samlSelfMetadataContext = context.getSAMLSelfMetadataContext();
        val roleDescriptor = mock(SPSSODescriptor.class);
        when(roleDescriptor.getWantAssertionsSigned()).thenReturn(false);
        samlSelfMetadataContext.setRoleDescriptor(roleDescriptor);

        val samlEndpointContext = context.getSAMLEndpointContext();
        val endpoint = mock(Endpoint.class);
        when(endpoint.getLocation()).thenReturn("https://auth.izslt.it/cas/login?client_name=idptest");
        samlEndpointContext.setEndpoint(endpoint);

        assertThrows(SAMLAuthnContextClassRefException.class, () -> validator.validate(context));
    }

    @Test
    public void acceptsTheSameRequiredClassReferenceConfiguredTwice() {
        val configuration = getSaml2Configuration(false, false);
        configuration.setAuthnContextClassRefs(List.of(AuthnContext.PPT_AUTHN_CTX, AuthnContext.PPT_AUTHN_CTX));
        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(configuration);
        val validator = createResponseValidatorWithSigningValidationOf(configuration);
        assertDoesNotThrow(() -> validator.validateAuthnContextClassRefs(context, List.of(AuthnContext.PPT_AUTHN_CTX)));
    }

    @Test
    public void findsTheSessionIndexWhenAnEarlierStatementOmitsIt() throws Exception {
        val assertion = getResponse().getAssertions().getFirst();
        val statement = assertion.getAuthnStatements().getFirst();
        val withIndex = XMLObjectSupport.cloneXMLObject(statement);
        assertion.getAuthnStatements().add(withIndex);
        statement.setSessionIndex(null);
        val validator = createResponseValidatorWithSigningValidationOf(getSaml2Configuration(false, false));
        assertNotNull(withIndex.getSessionIndex());
        assertEquals(withIndex.getSessionIndex(), validator.getSessionIndex(assertion));
    }

    private static final String REQUEST_ID = "_5815d22eaf804954b84ce1418f16edad3018926";

    private static SAML2MessageContext buildInResponseToContext(final SAML2Configuration saml2Configuration, final Response response) {
        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(saml2Configuration);
        context.getMessageContext().setMessage(response);
        context.getSAMLSelfEntityContext().setEntityId("https://auth.izslt.it");
        val roleDescriptor = mock(SPSSODescriptor.class);
        when(roleDescriptor.getWantAssertionsSigned()).thenReturn(false);
        context.getSAMLSelfMetadataContext().setRoleDescriptor(roleDescriptor);
        val endpoint = mock(AssertionConsumerService.class);
        when(endpoint.getLocation()).thenReturn("https://auth.izslt.it/cas/login?client_name=idptest");
        context.getSAMLEndpointContext().setEndpoint(endpoint);
        return context;
    }

    private static SAMLMessageStore storeWithRequest() {
        val request = mock(AuthnRequest.class);
        when(request.getID()).thenReturn(REQUEST_ID);
        val store = mock(SAMLMessageStore.class);
        when(store.get(REQUEST_ID)).thenReturn(Optional.of(request));
        return store;
    }

    private static Response getUnsignedResponse(final String outerInResponseTo, final String subjectInResponseTo) throws Exception {
        val response = getResponse();
        response.setSignature(null);
        response.setInResponseTo(outerInResponseTo);
        val assertion = response.getAssertions().get(0);
        assertion.setSignature(null);
        assertion.getSubject().getSubjectConfirmations().get(0).getSubjectConfirmationData().setInResponseTo(subjectInResponseTo);
        return response;
    }

    private static SAML2Configuration getInResponseToConfiguration() {
        val saml2Configuration = getSaml2Configuration(false, false);
        saml2Configuration.setUriComparator(new ExcludingParametersURIComparator());
        saml2Configuration.setAllSignatureValidationDisabled(true);
        saml2Configuration.setNameIdAttribute("email");
        return saml2Configuration;
    }

    @Test
    public void testSolicitedResponse() throws Exception {
        val saml2Configuration = getInResponseToConfiguration();
        val context = buildInResponseToContext(saml2Configuration, getUnsignedResponse(REQUEST_ID, REQUEST_ID));
        context.setSamlMessageStore(storeWithRequest());

        assertNotNull(createResponseValidatorWithSigningValidationOf(saml2Configuration).validate(context));
        assertEquals(REQUEST_ID, context.getInResponseToRequest().getID());
    }

    @Test
    public void testSubjectConfirmationInResponseToMismatch() throws Exception {
        val saml2Configuration = getInResponseToConfiguration();
        val context = buildInResponseToContext(saml2Configuration, getUnsignedResponse(REQUEST_ID, "_otherRequest"));
        context.setSamlMessageStore(storeWithRequest());

        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        assertThrows(SAMLSubjectConfirmationException.class, () -> validator.validate(context));
    }

    @Test
    public void testNoResponseInResponseToAndUnknownSubjectConfirmationInResponseTo() throws Exception {
        val saml2Configuration = getInResponseToConfiguration();
        val context = buildInResponseToContext(saml2Configuration, getUnsignedResponse(null, "_otherRequest"));
        context.setSamlMessageStore(storeWithRequest());

        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        assertThrows(SAMLSubjectConfirmationException.class, () -> validator.validate(context));
    }

    @Test
    public void testNoResponseInResponseToAndKnownSubjectConfirmationInResponseTo() throws Exception {
        val saml2Configuration = getInResponseToConfiguration();
        val context = buildInResponseToContext(saml2Configuration, getUnsignedResponse(null, REQUEST_ID));
        context.setSamlMessageStore(storeWithRequest());

        assertNotNull(createResponseValidatorWithSigningValidationOf(saml2Configuration).validate(context));
        assertEquals(REQUEST_ID, context.getInResponseToRequest().getID());
    }

    @Test
    public void testUnsolicitedResponseAllowedByDefault() throws Exception {
        val saml2Configuration = getInResponseToConfiguration();
        val context = buildInResponseToContext(saml2Configuration, getUnsignedResponse(null, null));
        context.setSamlMessageStore(storeWithRequest());

        assertNotNull(createResponseValidatorWithSigningValidationOf(saml2Configuration).validate(context));
        assertNull(context.getInResponseToRequest());
    }

    @Test
    public void testUnsolicitedResponseRejected() throws Exception {
        val saml2Configuration = getInResponseToConfiguration();
        saml2Configuration.setAllowUnsolicitedResponses(false);
        val context = buildInResponseToContext(saml2Configuration, getUnsignedResponse(null, null));
        context.setSamlMessageStore(storeWithRequest());

        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        assertThrows(SAMLInResponseToMismatchException.class, () -> validator.validate(context));
    }

    @Test
    public void checksTheAssertionSignatureBeforeTheSubject() throws Exception {
        val saml2Configuration = getInResponseToConfiguration();
        saml2Configuration.setAllSignatureValidationDisabled(false);
        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        val store = storeWithRequest();

        // the same assertion twice, in two responses: the replay cache must not know it the second time
        for (val responseId : List.of("_response1", "_response2")) {
            val response = getUnsignedResponse(null, REQUEST_ID);
            response.setID(responseId);
            val context = buildInResponseToContext(saml2Configuration, response);
            context.setSamlMessageStore(store);
            assertThrows(SAMLSignatureRequiredException.class, () -> validator.validate(context));
        }
        verify(store, never()).get(any());
    }

    @Test
    public void testAuthenticatedResponseAndAssertionWithoutSignatureThrowsException() {
        val saml2Configuration = getSaml2Configuration(true, false);
        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(saml2Configuration);
        val peerEntityContext = new SAMLPeerEntityContext();
        peerEntityContext.setAuthenticated(true);
        context.getMessageContext().addSubcontext(peerEntityContext);
        assertThrows(SAMLException.class, () -> validator.validateAssertionSignature(null, context, null));
    }

    @Test
    public void testResponseWithoutSignatureThrowsException() {
        val saml2Configuration = getSaml2Configuration(false, false);
        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(saml2Configuration);
        val peerEntityContext = new SAMLPeerEntityContext();
        peerEntityContext.setAuthenticated(false);
        context.getMessageContext().addSubcontext(peerEntityContext);
        assertThrows(SAMLException.class, () -> validator.validateAssertionSignature(null, context, null));
        // expected no exceptions
    }

    @Test
    public void testNotSignedAuthenticatedResponseThrowsException() throws Exception {
        val file = new File(SAML2DefaultResponseValidatorTests.class.getClassLoader().
            getResource(SAMPLE_RESPONSE_FILE_NAME).getFile());

        val xmlObject = XMLObjectSupport.unmarshallFromReader(
            Configuration.getParserPool(),
            new InputStreamReader(new FileInputStream(file), Charset.defaultCharset()));

        val response = (Response) xmlObject;
        response.setSignature(null);

        var saml2Configuration = getSaml2Configuration(false, true);
        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(saml2Configuration);
        val peerEntityContext = new SAMLPeerEntityContext();
        peerEntityContext.setAuthenticated(true);
        context.getMessageContext().addSubcontext(peerEntityContext);
        assertThrows(SAMLSignatureValidationException.class, () -> validator.validateSamlProtocolResponse(response, context, null));
    }

    @Test
    public void testThatInResponseToPropertyCanBeEmpty() throws Exception {
        val saml2Configuration = getSaml2Configuration(false, false);
        saml2Configuration.setAllSignatureValidationDisabled(true);

        val response = getResponse();
        response.setSignature(null);
        response.getAssertions().get(0).setSignature(null);

        // In case of an IdP initiated login flow, the `InResponseTo` property can be omitted.
        // (See SAML protocol specification, paragraph 3.2.2, line 1542)
        response.setInResponseTo(null);

        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(saml2Configuration);
        context.getMessageContext().setMessage(response);

        val samlSelfEntityContext = context.getSAMLSelfEntityContext();
        samlSelfEntityContext.setEntityId("https://auth.izslt.it");

        val endpoint = mock(Endpoint.class);
        when(endpoint.getLocation()).thenReturn("https://auth.izslt.it/cas/login?client_name=idptest");

        val samlEndpointContext = context.getSAMLEndpointContext();
        samlEndpointContext.setEndpoint(endpoint);

        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        var credentials = validator.validate(context);

        assertNotNull(credentials);
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://sp.example.org/acs", "https://sp.example.org/response"})
    public void acceptsEitherAdvertisedEndpointLocation(final String destination) throws Exception {
        val configuration = getSaml2Configuration(false, false);
        val validator = createResponseValidatorWithSigningValidationOf(configuration);
        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(configuration);
        val endpoint = mock(Endpoint.class);
        when(endpoint.getLocation()).thenReturn("https://sp.example.org/acs");
        when(endpoint.getResponseLocation()).thenReturn("https://sp.example.org/response");
        context.getSAMLEndpointContext().setEndpoint(endpoint);
        val response = getResponse();
        response.setSignature(null);
        response.setDestination(destination);
        context.getSAMLPeerEntityContext().setEntityId(response.getIssuer().getValue());

        assertDoesNotThrow(() -> validator.validateSamlProtocolResponse(response, context, null));
    }

    @Test
    public void reportsMissingInstantsWithTheirSamlExceptions() throws Exception {
        val configuration = getSaml2Configuration(false, false);
        val validator = createResponseValidatorWithSigningValidationOf(configuration);
        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(configuration);
        val response = getResponse();
        response.setSignature(null);
        response.setIssueInstant(null);
        val statement = mock(AuthnStatement.class);
        assertAll(
            () -> assertThrows(SAMLIssueInstantException.class, () -> validator.validateSamlProtocolResponse(response, context, null)),
            () -> assertThrows(SAMLAuthnInstantException.class,
                () -> validator.validateAuthenticationStatements(List.of(statement), context))
        );
    }

    @Test
    public void testThatResponseDestinationThrowsExceptionWhenNull() throws Exception {
        val saml2Configuration = getSaml2Configuration(false, false);
        saml2Configuration.setAllSignatureValidationDisabled(true);

        val response = getResponse();
        response.setSignature(null);
        response.getAssertions().get(0).setSignature(null);

        // The `Destination` attribute can be omitted.
        // (See SAML protocol specification, paragraph 3.2.2, line 1554)
        // But the default SAML configuration forbids this case.
        response.setDestination(null);

        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(saml2Configuration);
        context.getMessageContext().setMessage(response);

        val samlSelfEntityContext = context.getSAMLSelfEntityContext();
        samlSelfEntityContext.setEntityId("https://auth.izslt.it");

        val endpoint = mock(Endpoint.class);
        when(endpoint.getLocation()).thenReturn("https://auth.izslt.it/cas/login?client_name=idptest");

        val samlEndpointContext = context.getSAMLEndpointContext();
        samlEndpointContext.setEndpoint(endpoint);

        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        assertThrows(SAMLEndpointMismatchException.class, () -> validator.validate(context));
    }

    @Test
    public void testThatResponseDestinationCanBeNull() throws Exception {
        val saml2Configuration = getSaml2Configuration(false, false);
        saml2Configuration.setAllSignatureValidationDisabled(true);
        saml2Configuration.setResponseDestinationAttributeMandatory(false);

        val response = getResponse();
        response.setSignature(null);
        response.getAssertions().get(0).setSignature(null);

        // The `Destination` attribute can be omitted.
        // (See SAML protocol specification, paragraph 3.2.2, line 1554)
        // But this SAML configuration tolerates it.
        response.setDestination(null);

        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(saml2Configuration);
        context.getMessageContext().setMessage(response);

        val samlSelfEntityContext = context.getSAMLSelfEntityContext();
        samlSelfEntityContext.setEntityId("https://auth.izslt.it");

        val endpoint = mock(Endpoint.class);
        when(endpoint.getLocation()).thenReturn("https://auth.izslt.it/cas/login?client_name=idptest");

        val samlEndpointContext = context.getSAMLEndpointContext();
        samlEndpointContext.setEndpoint(endpoint);

        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        var credentials = validator.validate(context);

        assertNotNull(credentials);
    }

    @Test
    public void testAuthnInstantValidationDisabled() throws Exception {
        val saml2Configuration = getSaml2Configuration(false, false);
        saml2Configuration.setAllSignatureValidationDisabled(true);
        saml2Configuration.setResponseDestinationAttributeMandatory(false);
        saml2Configuration.setMaximumAuthenticationLifetime(-1);

        val response = getResponse();
        // Move the authn-instant back many years to simulate an "expired" assertion.
        response.getAssertions().forEach(assertion ->
            assertion.getAuthnStatements().forEach(authnStatement -> authnStatement.setAuthnInstant(
                Instant.now().minus(10 * 365, ChronoUnit.DAYS))));
        response.setSignature(null);
        response.getAssertions().get(0).setSignature(null);

        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(saml2Configuration);
        context.getMessageContext().setMessage(response);

        val samlSelfEntityContext = context.getSAMLSelfEntityContext();
        samlSelfEntityContext.setEntityId("https://auth.izslt.it");

        val endpoint = mock(Endpoint.class);
        when(endpoint.getLocation()).thenReturn("https://auth.izslt.it/cas/login?client_name=idptest");

        val samlEndpointContext = context.getSAMLEndpointContext();
        samlEndpointContext.setEndpoint(endpoint);

        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        var credentials = validator.validate(context);

        assertNotNull(credentials);
    }

    @Test
    public void testInvalidAuthnInstant() throws Exception {
        val saml2Configuration = getSaml2Configuration(false, false);
        saml2Configuration.setAllSignatureValidationDisabled(true);
        saml2Configuration.setResponseDestinationAttributeMandatory(false);

        // set max auth to 1 hour
        saml2Configuration.setMaximumAuthenticationLifetime(3600);

        val response = getResponse();
        // Move the authn-instant back many years to simulate an "expired" assertion.
        response.getAssertions().forEach(assertion ->
            assertion.getAuthnStatements().forEach(authnStatement -> authnStatement.setAuthnInstant(
                Instant.now().minus(10 * 365, ChronoUnit.DAYS))));
        response.setSignature(null);
        response.getAssertions().get(0).setSignature(null);

        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(saml2Configuration);
        context.getMessageContext().setMessage(response);

        val samlSelfEntityContext = context.getSAMLSelfEntityContext();
        samlSelfEntityContext.setEntityId("https://auth.izslt.it");

        val endpoint = mock(Endpoint.class);
        when(endpoint.getLocation()).thenReturn("https://auth.izslt.it/cas/login?client_name=idptest");

        val samlEndpointContext = context.getSAMLEndpointContext();
        samlEndpointContext.setEndpoint(endpoint);

        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        assertThrows(SAMLAuthnInstantException.class, () -> validator.validate(context));
    }

    @Test
    public void testValidAuthnInstant() throws Exception {
        val saml2Configuration = getSaml2Configuration(false, false);
        saml2Configuration.setAllSignatureValidationDisabled(true);
        saml2Configuration.setResponseDestinationAttributeMandatory(false);

        // set max auth to 1 hour
        saml2Configuration.setMaximumAuthenticationLifetime(3600);

        val response = getResponse();

        // authn instant is valid by just a single minute
        response.getAssertions().forEach(assertion ->
            assertion.getAuthnStatements().forEach(authnStatement -> authnStatement.setAuthnInstant(
                Instant.now().minus(59, ChronoUnit.MINUTES))));
        response.setSignature(null);
        response.getAssertions().get(0).setSignature(null);

        val context = new SAML2MessageContext(new CallContext(MockWebContext.create(), new MockSessionStore()));
        context.setSaml2Configuration(saml2Configuration);
        context.getMessageContext().setMessage(response);

        val samlSelfEntityContext = context.getSAMLSelfEntityContext();
        samlSelfEntityContext.setEntityId("https://auth.izslt.it");

        val endpoint = mock(Endpoint.class);
        when(endpoint.getLocation()).thenReturn("https://auth.izslt.it/cas/login?client_name=idptest");

        val samlEndpointContext = context.getSAMLEndpointContext();
        samlEndpointContext.setEndpoint(endpoint);

        val validator = createResponseValidatorWithSigningValidationOf(saml2Configuration);
        validator.validate(context);
    }

    private static final String SP_ENTITY_ID = "urn:mace:saml:pac4j.org";

    private static AudienceRestriction audienceRestriction(final String... uris) {
        val restriction = (AudienceRestriction) XMLObjectSupport.buildXMLObject(AudienceRestriction.DEFAULT_ELEMENT_NAME);
        for (val uri : uris) {
            val audience = (Audience) XMLObjectSupport.buildXMLObject(Audience.DEFAULT_ELEMENT_NAME);
            audience.setURI(uri);
            restriction.getAudiences().add(audience);
        }
        return restriction;
    }

    private static void validateAudiences(final AudienceRestriction... restrictions) {
        createResponseValidatorWithSigningValidationOf(getSaml2Configuration(false, false))
            .validateAudienceRestrictions(List.of(restrictions), SP_ENTITY_ID);
    }

    @Test
    public void testAudienceInSingleRestriction() {
        validateAudiences(audienceRestriction("urn:other:sp", SP_ENTITY_ID));
    }

    @Test
    public void testAudienceNotInSingleRestriction() {
        assertThrows(SAMLAssertionAudienceException.class, () -> validateAudiences(audienceRestriction("urn:other:sp")));
    }

    @Test
    public void testAudienceInEachRestriction() {
        validateAudiences(audienceRestriction(SP_ENTITY_ID), audienceRestriction("urn:other:sp", SP_ENTITY_ID));
    }

    @Test
    public void testAudienceInOnlyOneRestriction() {
        assertThrows(SAMLAssertionAudienceException.class,
            () -> validateAudiences(audienceRestriction(SP_ENTITY_ID), audienceRestriction("urn:other:sp")));
    }

    @Test
    public void testEmptyAudienceRestriction() {
        assertThrows(SAMLAssertionAudienceException.class,
            () -> validateAudiences(audienceRestriction(SP_ENTITY_ID), audienceRestriction()));
    }

    @Test
    public void testNoAudienceRestriction() {
        assertThrows(SAMLAssertionAudienceException.class, () -> validateAudiences());
    }
}
