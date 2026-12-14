package org.pac4j.saml.client;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.metadata.EntityDescriptor;
import org.opensaml.saml.saml2.metadata.IDPSSODescriptor;
import org.pac4j.core.config.properties.KeystoreProperties;
import org.pac4j.core.config.properties.ResourceProperties;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.authenticator.Authenticator;
import org.pac4j.core.credentials.extractor.CredentialsExtractor;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.exception.http.AutomaticFormPostAction;
import org.pac4j.core.exception.http.WithLocationAction;
import org.pac4j.core.redirect.RedirectionActionBuilder;
import org.pac4j.core.util.generator.ValueGenerator;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.context.SAML2ContextProvider;
import org.pac4j.saml.context.SAML2MessageContext;
import org.pac4j.saml.credentials.SAML2AuthenticationCredentials;
import org.pac4j.saml.credentials.SAML2Credentials;
import org.pac4j.saml.credentials.authenticator.SAML2Authenticator;
import org.pac4j.saml.credentials.extractor.SAML2CredentialsExtractor;
import org.pac4j.saml.crypto.CredentialProvider;
import org.pac4j.saml.crypto.KeyStoreCredentialProvider;
import org.pac4j.saml.logout.impl.SAML2LogoutValidator;
import org.pac4j.saml.metadata.SAML2InMemoryMetadataGenerator;
import org.pac4j.saml.metadata.SAML2MetadataResolver;
import org.pac4j.saml.profile.SAML2Profile;
import org.pac4j.saml.profile.SAML2ProfileDefinition;
import org.pac4j.saml.profile.api.SAML2ResponseValidator;
import org.pac4j.saml.replay.ReplayCacheProvider;
import org.pac4j.saml.sso.artifact.SOAPPipelineProvider;
import org.pac4j.saml.store.SAMLMessageStore;
import org.pac4j.saml.util.Configuration;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;

import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Generic tests on the {@link SAML2Client}.
 */
public final class SAML2ClientTests {

    public SAML2ClientTests() {
        assertNotNull(Configuration.getParserPool());
        assertNotNull(Configuration.getMarshallerFactory());
        assertNotNull(Configuration.getUnmarshallerFactory());
        assertNotNull(Configuration.getBuilderFactory());
    }

    @Test
    public void testIdpMetadataParsing_fromFile() {
        internalTestIdpMetadataParsing(new ClassPathResource("testshib-providers.xml"));
    }

    @Test
    public void testIdpMetadataParsing_fromUrl() throws MalformedURLException {
        internalTestIdpMetadataParsing(new UrlResource("https://www.pac4j.org/testshib-providers.xml"));
    }

    @Test
    public void testSaml2ConfigurationOfKeyStore() throws IOException {
        final Resource rs = new FileSystemResource("testKeystore.jks");
        if (rs.exists() && !rs.getFile().delete()) {
            throw new TechnicalException("File could not be deleted");
        }

        val cfg =
            new SAML2Configuration(new KeystoreProperties("testKeystore.jks")
                .setKeystorePassword("pac4j-test-passwd")
                .setPrivateKeyPassword("pac4j-test-passwd"),
                new ResourceProperties("resource:testshib-providers.xml"));
        cfg.getServiceProviderMetadata().setResource(new FileSystemResource("target/out.xml"));
        cfg.init();

        CredentialProvider p = new KeyStoreCredentialProvider(cfg);
        assertNotNull(p.getKeyInfoGenerator());
        assertNotNull(p.getCredentialResolver());
        assertNotNull(p.getKeyInfo());
        assertNotNull(p.getKeyInfoCredentialResolver());
        assertNotNull(p.getCredential());
    }

    @Test
    public void testSaml2ConfigurationOfKeyStoreUsingResource() throws IOException {
        final Resource rs = new FileSystemResource("testKeystore.jks");
        if (rs.exists() && !rs.getFile().delete()) {
            throw new TechnicalException("File could not be deleted");
        }

        val cfg =
            new SAML2Configuration(new KeystoreProperties().setResource(new FileSystemResource("testKeystore.jks"))
                .setKeystorePassword("pac4j-test-passwd")
                .setPrivateKeyPassword("pac4j-test-passwd"),
                new ResourceProperties().setResource(new ClassPathResource("testshib-providers.xml")));
        cfg.getServiceProviderMetadata().setResource(new FileSystemResource("target/out.xml"));
        cfg.init();

        CredentialProvider p = new KeyStoreCredentialProvider(cfg);
        assertNotNull(p.getKeyInfoGenerator());
        assertNotNull(p.getCredentialResolver());
        assertNotNull(p.getKeyInfo());
        assertNotNull(p.getKeyInfoCredentialResolver());
        assertNotNull(p.getCredential());
    }

    @Test
    public void testMultipleSaml2ConfigurationsSharingMetadata() throws Exception {
        var keystore = Files.createTempFile("keystore", ".jks");
        final Resource rs = new FileSystemResource(keystore);
        if (rs.exists() && !rs.getFile().delete()) {
            throw new TechnicalException("File could not be deleted");
        }

        var spMetadata = Files.createTempFile("sp-metadata", ".xml").toFile();
        if (spMetadata.exists() && !spMetadata.delete()) {
            throw new TechnicalException("File could not be deleted");
        }
        var cfg1 = new SAML2Configuration(
            new KeystoreProperties("multiKeystore.jks")
                .setKeystorePassword("pac4j-test-passwd")
                .setPrivateKeyPassword("pac4j-test-passwd"),
            new ResourceProperties("classpath:testshib-providers.xml"));
        cfg1.setServiceProviderEntityId("urn:mace:saml:pac4j.org");
        cfg1.getServiceProviderMetadata().setResource(new FileSystemResource(spMetadata));

        var saml2Client1 = new SAML2Client(cfg1);
        saml2Client1.setName("SAML2Client1");
        saml2Client1.setCallbackUrl("https://example.org/auth");
        saml2Client1.init();

        var cfg2 = new SAML2Configuration(
            new KeystoreProperties("multiKeystore.jks")
                .setKeystorePassword("pac4j-test-passwd")
                .setPrivateKeyPassword("pac4j-test-passwd"),
            new ResourceProperties("classpath:testshib-providers.xml"));
        cfg2.setServiceProviderEntityId("urn:mace:saml:pac4j.org");
        cfg2.getServiceProviderMetadata().setResource(new FileSystemResource(spMetadata));

        var saml2Client2 = new SAML2Client(cfg2);
        saml2Client2.setName("SAML2Client2");
        saml2Client2.setCallbackUrl("https://example.org/auth");
        saml2Client2.init();

        var entityDescriptor = (EntityDescriptor) saml2Client1.getServiceProviderMetadataResolver().getEntityDescriptorElement();
        var sp = entityDescriptor.getSPSSODescriptor(SAMLConstants.SAML20P_NS);
        assertTrue(sp.getSingleLogoutServices().stream().anyMatch(service -> service.getLocation().contains("SAML2Client1")));
        assertFalse(sp.getSingleLogoutServices().stream().anyMatch(service -> service.getLocation().contains("SAML2Client2")));
        assertTrue(sp.getAssertionConsumerServices().stream().anyMatch(service -> service.getLocation().contains("SAML2Client1")));
        assertFalse(sp.getAssertionConsumerServices().stream().anyMatch(service -> service.getLocation().contains("SAML2Client2")));

        var totalSloServices = sp.getSingleLogoutServices().size();
        var totalAssertionConsumerServices = sp.getAssertionConsumerServices().size();

        saml2Client2.init(true);
        assertEquals(totalAssertionConsumerServices, sp.getAssertionConsumerServices().size());
        assertEquals(totalSloServices, sp.getSingleLogoutServices().size());
    }

    @Test
    public void reinitUsesTheUpdatedMessageStoreForCallbacks() throws IOException {
        val client = getPostCallbackClient();
        client.init();

        val store = Mockito.mock(SAMLMessageStore.class);
        client.getConfiguration().setSamlMessageStoreFactory((context, sessionStore) -> store);
        client.reinit();

        assertSame(store, extractPostCallbackContext(client).getSamlMessageStore());
    }

    @Test
    public void reinitKeepsTheCustomContextProviderForCallbacks() throws IOException {
        val client = getPostCallbackClient();
        client.init();
        val store = Mockito.mock(SAMLMessageStore.class);
        val idp = client.getIdentityProviderMetadataResolver();
        val sp = client.getServiceProviderMetadataResolver();
        val provider = new SAML2ContextProvider(idp, sp, (context, sessionStore) -> store);
        client.setContextProvider(provider);
        client.setCredentialsExtractor(new SAML2CredentialsExtractor(client, idp, sp, client.getSoapPipelineProvider()));

        client.reinit();

        assertSame(store, extractPostCallbackContext(client).getSamlMessageStore());
        assertSame(provider, client.getContextProvider());
    }

    @Test
    public void callbackKeepsItsConfigurationWhenTheClientReloadsDuringDecoding() throws IOException {
        val client = getPostCallbackClient();
        client.init();
        val original = client.getConfiguration();
        val replacement = getPostCallbackClient().getConfiguration().setServiceProviderEntityId("urn:example:second");
        val webContext = Mockito.spy(postCallbackRequest());
        // Reload after the initial context has been built, when the decoder reads the response.
        Mockito.doAnswer(invocation -> {
            client.setConfiguration(replacement);
            client.reinit();
            return invocation.callRealMethod();
        }).when(webContext).getRequestParameter("SAMLResponse");

        val current = extractPostCallbackContext(client, webContext);
        val next = extractPostCallbackContext(client);
        assertAll(
            () -> assertSame(original, current.getSaml2Configuration()),
            () -> assertEquals(original.getServiceProviderEntityId(), current.getSAMLSelfEntityContext().getEntityId()),
            () -> assertSame(replacement, next.getSaml2Configuration()),
            () -> assertEquals(replacement.getServiceProviderEntityId(), next.getSAMLSelfEntityContext().getEntityId()));
    }

    @Test
    public void logoutKeepsItsBindingWhenTheClientReloadsDuringStateGeneration() {
        val client = getLogoutClient(SAMLConstants.SAML2_REDIRECT_BINDING_URI);
        val replacement = getLogoutClient(SAMLConstants.SAML2_POST_BINDING_URI).getConfiguration();
        client.setStateGenerator(context -> {
            client.setStateGenerator(next -> "next");
            client.setConfiguration(replacement);
            client.reinit();
            return "current";
        });
        client.init();
        val originalBuilder = client.getLogoutActionBuilder();
        val profile = new SAML2Profile();
        profile.setId("user");
        val ctx = new CallContext(MockWebContext.create().setRequestMethod("GET"), new MockSessionStore());

        val current = client.getLogoutAction(ctx, profile, null).orElseThrow();
        val next = client.getLogoutAction(ctx, profile, null).orElseThrow();

        val location = assertInstanceOf(WithLocationAction.class, current).getLocation();
        assertNotNull(location);
        assertTrue(location.startsWith("https://idp.example.org/redirect?"));
        assertEquals("https://idp.example.org/post", assertInstanceOf(AutomaticFormPostAction.class, next).getUrl());

        // Another thread may already have looked up the old builder when reinit() replaced it.
        val delayed = originalBuilder.getLogoutAction(ctx, profile, null).orElseThrow();
        assertEquals("https://idp.example.org/post", assertInstanceOf(AutomaticFormPostAction.class, delayed).getUrl());
    }

    private static SAML2Client getLogoutClient(final String binding) {
        val client = getClient();
        val configuration = client.getConfiguration();
        configuration.setMetadataGenerator(new SAML2InMemoryMetadataGenerator());
        configuration.setSpLogoutRequestBindingType(binding);
        val metadata = """
            <EntityDescriptor xmlns="urn:oasis:names:tc:SAML:2.0:metadata" entityID="urn:example:idp">
              <IDPSSODescriptor protocolSupportEnumeration="urn:oasis:names:tc:SAML:2.0:protocol">
                <SingleLogoutService Binding="urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect"
                                     Location="https://idp.example.org/redirect"/>
                <SingleLogoutService Binding="urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST"
                                     Location="https://idp.example.org/post"/>
                <SingleSignOnService Binding="urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect"
                                     Location="https://idp.example.org/login"/>
              </IDPSSODescriptor>
            </EntityDescriptor>
            """;
        configuration.getIdentityProviderMetadata().setResource(new ByteArrayResource(metadata.getBytes(StandardCharsets.UTF_8)));
        return client;
    }

    @Test
    public void callbackRetainsTheEntityMetadataAndProtocol() throws IOException {
        val client = getPostCallbackClient();
        client.init();

        val context = extractPostCallbackContext(client);
        val idp = (EntityDescriptor) client.getIdentityProviderMetadataResolver().getEntityDescriptorElement();
        val sp = client.getServiceProviderMetadataResolver().getEntityDescriptorElement();
        assertAll(
            () -> assertSame(idp, context.getSAMLPeerMetadataContext().getEntityDescriptor()),
            () -> assertSame(idp.getIDPSSODescriptor(SAMLConstants.SAML20P_NS), context.getIDPSSODescriptor()),
            () -> assertSame(sp, context.getSAMLSelfMetadataContext().getEntityDescriptor()),
            () -> assertEquals(IDPSSODescriptor.DEFAULT_ELEMENT_NAME, context.getSAMLPeerEntityContext().getRole()),
            () -> assertEquals(SAMLConstants.SAML20P_NS, context.getSAMLSelfProtocolContext().getProtocol()),
            () -> assertEquals(SAMLConstants.SAML20P_NS, context.getSAMLProtocolContext().getProtocol()),
            () -> assertEquals(SAMLConstants.SAML2_POST_BINDING_URI, context.getSAMLBindingContext().getBindingUri()),
            () -> assertEquals("state-123", context.getSAMLBindingContext().getRelayState()));
    }

    @Test
    public void installsACredentialsExtractorBeforeClientInitialization() throws IOException {
        val client = getPostCallbackClient();
        client.setCredentialsExtractor(new SAML2CredentialsExtractor(client, Mockito.mock(SAML2MetadataResolver.class),
            Mockito.mock(SAML2MetadataResolver.class), Mockito.mock(SOAPPipelineProvider.class)));
        client.init();
        assertSame(client.getConfiguration(), extractPostCallbackContext(client).getSaml2Configuration());
    }

    private static SAML2Client getPostCallbackClient() {
        val client = getClient();
        client.getConfiguration().setMetadataGenerator(new SAML2InMemoryMetadataGenerator());
        client.getConfiguration().setAssertionConsumerServiceUrl("https://auth.izslt.it/cas/login?client_name=idptest");
        return client;
    }

    private static MockWebContext postCallbackRequest() throws IOException {
        val response = new ClassPathResource("sample_authn_response.xml").getContentAsByteArray();
        return MockWebContext.create().setRequestMethod("POST")
            .addRequestParameter("SAMLResponse", Base64.getEncoder().encodeToString(response))
            .addRequestParameter("RelayState", "state-123");
    }

    private static SAML2MessageContext extractPostCallbackContext(final SAML2Client client) throws IOException {
        return extractPostCallbackContext(client, postCallbackRequest());
    }

    private static SAML2MessageContext extractPostCallbackContext(final SAML2Client client, final MockWebContext webContext) {
        val credentials = (SAML2Credentials) client.getCredentials(new CallContext(webContext, new MockSessionStore())).orElseThrow();
        return credentials.getContext();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void reinitResolvesTheNewCallbackInFileMetadata(final boolean regenerate, @TempDir final Path directory) {
        val client = getClient();
        val configuration = client.getConfiguration().setServiceProviderEntityId(null);
        configuration.getServiceProviderMetadata().setResource(new FileSystemResource(directory.resolve("sp.xml")));
        client.setCallbackUrl("https://sp.example.org/first");
        client.init();
        val firstCallback = configuration.resolveAssertionConsumerServiceUrl();

        configuration.setForceServiceProviderMetadataGeneration(regenerate);
        client.setCallbackUrl("https://sp.example.org/second");
        client.reinit();

        val ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
        val context = client.getContextProvider().buildServiceProviderContext(ctx, client);
        assertEquals(configuration.resolveAssertionConsumerServiceUrl(), context.getSPAssertionConsumerService().getLocation());
        if (!regenerate) {
            assertEquals(firstCallback, context.getSPAssertionConsumerService("0").getLocation());
        }
        assertEquals(regenerate ? "https://sp.example.org/second" : "https://sp.example.org/first",
            configuration.getServiceProviderEntityId());
    }

    @Test
    public void reinitDerivesANewEntityIdForANewMetadataFile(@TempDir final Path directory) {
        val client = getClient();
        val configuration = client.getConfiguration().setServiceProviderEntityId(null);
        configuration.getServiceProviderMetadata().setResource(new FileSystemResource(directory.resolve("first.xml")));
        client.setCallbackUrl("https://sp.example.org/first");
        client.init();

        configuration.getServiceProviderMetadata().setResource(new FileSystemResource(directory.resolve("second.xml")));
        client.setCallbackUrl("https://sp.example.org/second");
        client.reinit();

        assertEquals("https://sp.example.org/second", configuration.getServiceProviderEntityId());
        assertNotNull(client.getServiceProviderMetadataResolver().getEntityDescriptorElement());
    }

    @Test
    public void reinitAndMetadataCopiesCanReadASingleUseKeystore() throws IOException {
        val client = getClient();
        val configuration = client.getConfiguration().setMetadataGenerator(new SAML2InMemoryMetadataGenerator());
        val keystore = configuration.getKeystore();
        keystore.setResource(new InputStreamResource(keystore.getResource().getInputStream()));
        client.init();
        val original = configuration.getCredentialProvider().getCredential().getPublicKey();

        assertAll(
            () -> {
                val copy = configuration.withMetadataGenerator(new SAML2InMemoryMetadataGenerator());
                assertEquals(original, copy.getCredentialProvider().getCredential().getPublicKey());
            },
            () -> {
                client.reinit();
                assertEquals(original, configuration.getCredentialProvider().getCredential().getPublicKey());
            });
    }

    @Test
    public void reinitKeepsTheProfileDefinitionOnTheRefreshedAuthenticator() {
        val client = getClient();
        client.getConfiguration().setMetadataGenerator(new SAML2InMemoryMetadataGenerator());
        client.init();
        val original = (SAML2Authenticator) client.getAuthenticator();
        val definition = new SAML2ProfileDefinition();
        original.setProfileDefinition(definition);

        client.reinit();

        val refreshed = (SAML2Authenticator) client.getAuthenticator();
        assertNotSame(original, refreshed);
        assertSame(definition, refreshed.getProfileDefinition());
    }

    @Test
    public void reinitKeepsValidatorsAndMetadataResolversSetOnTheClient() {
        val client = getClient();
        client.getConfiguration().setMetadataGenerator(new SAML2InMemoryMetadataGenerator());
        val login = Mockito.mock(SAML2ResponseValidator.class);
        val logout = Mockito.mock(SAML2LogoutValidator.class);
        val idp = Mockito.mock(SAML2MetadataResolver.class);
        val sp = Mockito.mock(SAML2MetadataResolver.class);
        client.setAuthnResponseValidator(login).setLogoutValidator(logout);
        client.setIdentityProviderMetadataResolver(idp).setServiceProviderMetadataResolver(sp);
        client.init();

        client.reinit();

        assertAll(
            () -> assertSame(login, client.getAuthnResponseValidator()),
            () -> assertSame(logout, client.getLogoutValidator()),
            () -> assertSame(idp, client.getIdentityProviderMetadataResolver()),
            () -> assertSame(sp, client.getServiceProviderMetadataResolver()));
    }

    @Test
    public void reinitRefreshesDefaultValidatorsAndMetadataResolvers() {
        val client = getClient();
        client.getConfiguration().setMetadataGenerator(new SAML2InMemoryMetadataGenerator());
        client.init();
        val login = client.getAuthnResponseValidator();
        val logout = client.getLogoutValidator();
        val sp = client.getServiceProviderMetadataResolver();
        val idp = Mockito.mock(SAML2MetadataResolver.class);
        client.getConfiguration().setIdentityProviderMetadataResolver(idp);

        client.reinit();

        assertAll(
            () -> assertNotSame(login, client.getAuthnResponseValidator()),
            () -> assertNotSame(logout, client.getLogoutValidator()),
            () -> assertSame(idp, client.getIdentityProviderMetadataResolver()),
            () -> assertNotSame(sp, client.getServiceProviderMetadataResolver()));
    }

    @Test
    public void reinitUsesTheUpdatedProfileIdMapping() {
        val validator = Mockito.mock(SAML2ResponseValidator.class);
        val client = getClient();
        val configuration = client.getConfiguration();
        configuration.setMetadataGenerator(new SAML2InMemoryMetadataGenerator());
        client.setAuthnResponseValidator(validator);
        client.init();
        configuration.setAttributeAsId("employeeNumber");
        client.reinit();

        val ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
        val samlContext = new SAML2MessageContext(ctx);
        val credentials = new SAML2AuthenticationCredentials()
            .setNameId(new SAML2AuthenticationCredentials.SAMLNameID().setValue("Alice"))
            .setAttributes(List.of(new SAML2AuthenticationCredentials.SAMLAttribute()
                .setName("employeeNumber").setAttributeValues(List.of("1234"))));
        Mockito.when(validator.validate(samlContext)).thenReturn(credentials);
        val result = client.validateCredentials(ctx, new SAML2Credentials(samlContext)).orElseThrow();
        assertEquals("1234", result.getUserProfile().getId());
    }

    @Test
    public void reinitKeepsTheDefaultReplayCache() {
        val client = getClient();
        client.getConfiguration().setMetadataGenerator(new SAML2InMemoryMetadataGenerator());
        client.init();
        val cache = client.getReplayCache().get();
        client.reinit();
        assertSame(cache, client.getReplayCache().get());
    }

    @Test
    public void reinitKeepsConfiguredStrategies() {
        val client = getClient();
        client.getConfiguration().setMetadataGenerator(new SAML2InMemoryMetadataGenerator());
        client.init();
        val replay = Mockito.mock(ReplayCacheProvider.class);
        val state = Mockito.mock(ValueGenerator.class);
        val soap = Mockito.mock(SOAPPipelineProvider.class);
        val redirect = Mockito.mock(RedirectionActionBuilder.class);
        val extractor = Mockito.mock(CredentialsExtractor.class);
        val authenticator = Mockito.mock(Authenticator.class);
        client.setReplayCache(replay).setStateGenerator(state).setSoapPipelineProvider(soap);
        client.setRedirectionActionBuilder(redirect);
        client.setCredentialsExtractor(extractor);
        client.setAuthenticator(authenticator);
        client.reinit();
        assertAll(
            () -> assertSame(replay, client.getReplayCache()),
            () -> assertSame(state, client.getStateGenerator()),
            () -> assertSame(soap, client.getSoapPipelineProvider()),
            () -> assertSame(redirect, client.getRedirectionActionBuilder()),
            () -> assertSame(extractor, client.getCredentialsExtractor()),
            () -> assertSame(authenticator, client.getAuthenticator()));
    }

    @Test
    public void buildsServiceProviderContextWhenIdentityProviderIsUnavailable() {
        val client = getClient();
        client.getConfiguration().setMetadataGenerator(new SAML2InMemoryMetadataGenerator());
        client.init();
        val idp = Mockito.mock(SAML2MetadataResolver.class);
        Mockito.when(idp.resolve()).thenThrow(new TechnicalException("Identity provider metadata unavailable"));
        val provider = new SAML2ContextProvider(idp, client.getServiceProviderMetadataResolver(), null);
        val context = provider.buildServiceProviderContext(new CallContext(MockWebContext.create(), new MockSessionStore()), client);
        assertEquals(client.getConfiguration().resolveAssertionConsumerServiceUrl(), context.getSPAssertionConsumerService().getLocation());
    }

    @Test
    public void findsTheServiceProviderEntityInTheSecondSourceWhenMissingFromTheFirst() {
        val client = getClient();
        client.getConfiguration().setMetadataGenerator(new SAML2InMemoryMetadataGenerator());
        client.init();
        val sp = Mockito.mock(SAML2MetadataResolver.class);
        Mockito.when(sp.getEntityId()).thenReturn(client.getConfiguration().getServiceProviderEntityId());
        Mockito.when(sp.resolve()).thenReturn(client.getIdentityProviderMetadataResolver().resolve());
        val provider = new SAML2ContextProvider(client.getServiceProviderMetadataResolver(), sp, null);
        val context = provider.buildServiceProviderContext(new CallContext(MockWebContext.create(), new MockSessionStore()), client);
        assertEquals(client.getConfiguration().resolveAssertionConsumerServiceUrl(), context.getSPAssertionConsumerService().getLocation());
    }

    @Test
    public void findsTheRequestedRoleInTheSecondSourceWhenBothDescribeTheSameEntity() {
        val client = getClient();
        client.getConfiguration().setServiceProviderEntityId("https://idp.testshib.org/idp/shibboleth")
            .setMetadataGenerator(new SAML2InMemoryMetadataGenerator());
        client.init();
        val idp = client.getIdentityProviderMetadataResolver();
        val sp = client.getServiceProviderMetadataResolver();
        assertEquals(idp.getEntityId(), sp.getEntityId());

        // Each lookup encounters the right entity with the opposite role first.
        val provider = new SAML2ContextProvider(sp, idp, null);
        val context = provider.buildContext(new CallContext(MockWebContext.create(), new MockSessionStore()), client);

        assertSame(sp.getEntityDescriptorElement(), context.getSAMLSelfMetadataContext().getEntityDescriptor());
        assertSame(idp.getEntityDescriptorElement(), context.getSAMLPeerMetadataContext().getEntityDescriptor());
        assertNotNull(context.getSPSSODescriptor());
        assertNotNull(context.getIDPSSODescriptor());
    }

    private static void internalTestIdpMetadataParsing(final Resource resource) {
        val client = getClient();
        client.getConfiguration().getIdentityProviderMetadata().setResource(resource);
        client.init();

        client.getIdentityProviderMetadataResolver().resolve();
        val id = client.getIdentityProviderMetadataResolver().getEntityId();
        assertEquals("https://idp.testshib.org/idp/shibboleth", id);
    }

    private static SAML2Client getClient() {
        val cfg =
            new SAML2Configuration(new KeystoreProperties("classpath:samlKeystore.jks")
                .setKeystorePassword("pac4j-demo-passwd")
                .setPrivateKeyPassword("pac4j-demo-passwd"),
                new ResourceProperties("classpath:testshib-providers.xml"));
        cfg.setMaximumAuthenticationLifetime(3600);
        cfg.setServiceProviderEntityId("urn:mace:saml:pac4j.org");
        cfg.getServiceProviderMetadata().setResource(new FileSystemResource(new File("target", "sp-metadata.xml").getAbsolutePath()));

        val saml2Client = new SAML2Client(cfg);
        saml2Client.setCallbackUrl("http://localhost:8080/something");
        return saml2Client;
    }
}
