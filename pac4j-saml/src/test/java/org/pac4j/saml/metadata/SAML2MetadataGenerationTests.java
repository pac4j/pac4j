package org.pac4j.saml.metadata;

import lombok.val;
import net.shibboleth.shared.resolver.CriteriaSet;
import net.shibboleth.shared.xml.SerializeSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.opensaml.core.criterion.EntityIdCriterion;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.metadata.ContactPersonTypeEnumeration;
import org.opensaml.saml.saml2.metadata.EntityDescriptor;
import org.opensaml.saml.saml2.metadata.IDPSSODescriptor;
import org.opensaml.saml.saml2.metadata.SPSSODescriptor;
import org.opensaml.saml.saml2.metadata.impl.EntitiesDescriptorBuilder;
import org.opensaml.xmlsec.keyinfo.KeyInfoSupport;
import org.opensaml.xmlsec.signature.support.SignatureValidator;
import org.pac4j.core.config.properties.KeystoreProperties;
import org.pac4j.core.config.properties.ResourceProperties;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.util.Configuration;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.InputStreamResource;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests generation, merging and publication of SAML metadata.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public class SAML2MetadataGenerationTests {

    @Test
    public void marksTheConfiguredDefaultAcsByItsActualIndex() {
        val generator = new SAML2InMemoryMetadataGenerator();
        generator.setDefaultACSIndex(0);
        assertEquals(Boolean.TRUE, sp(generator.buildEntityDescriptor()).getAssertionConsumerServices().getFirst().isDefault());
        generator.setDefaultACSIndex(1);
        assertNotEquals(Boolean.TRUE, sp(generator.buildEntityDescriptor()).getAssertionConsumerServices().getFirst().isDefault());
    }

    @Test
    public void assignsAnIndexToTheGeneratedAttributeService() throws Exception {
        val generator = new SAML2InMemoryMetadataGenerator();
        generator.setRequestedAttributes(List.of(new SAML2ServiceProviderRequestedAttribute("urn:example:email", "email")
            .setServiceName("Email service").setServiceLang("en")));
        val xml = generator.getMetadata(generator.buildEntityDescriptor());
        val entity = (EntityDescriptor) Configuration.deserializeSamlObject(xml).orElseThrow();
        assertEquals(0, sp(entity).getAttributeConsumingServices().getFirst().getIndex());
    }

    @Test
    public void resolvesTheMetadataStoredInMemory() throws Exception {
        val generator = new SAML2InMemoryMetadataGenerator();
        generator.setEntityId("urn:pac4j:memory");
        val original = generator.buildEntityDescriptor();
        generator.storeMetadata(generator.getMetadata(original), true);
        val entity = generator.buildMetadataResolver().resolveSingle(new CriteriaSet(new EntityIdCriterion(original.getEntityID())));
        assertEquals(original.getID(), entity.getID());
    }

    @Test
    public void loadsMetadataFromAReadableResourceWithoutAFile() throws Exception {
        val generator = new SAML2InMemoryMetadataGenerator();
        generator.setEntityId("urn:pac4j:resource");
        val original = generator.buildEntityDescriptor();
        generator.storeMetadata(generator.getMetadata(original), true);
        val reader = new SAML2FileSystemMetadataGenerator(generator.getMetadataResource());
        val entity = reader.buildMetadataResolver().resolveSingle(new CriteriaSet(new EntityIdCriterion(original.getEntityID())));
        assertNotNull(entity);
        assertEquals(original.getID(), entity.getID());
    }

    @Test
    public void publishesCompleteMetadataOnConcurrentFirstReads(@TempDir final Path directory) throws Exception {
        val configuration = configuration(directory);
        configuration.setMetadataGenerator(new SAML2InMemoryMetadataGenerator());
        val resolver = new SAML2ServiceProviderMetadataResolver(configuration);
        val readers = 8;
        val start = new CyclicBarrier(readers);
        val results = new ArrayList<Future<String>>();
        try (val executor = Executors.newFixedThreadPool(readers)) {
            for (int i = 0; i < readers; i++) {
                results.add(executor.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return resolver.getMetadata();
                }));
            }
            for (val result : results) {
                val xml = result.get(10, TimeUnit.SECONDS);
                val descriptor = (EntityDescriptor) Configuration.deserializeSamlObject(xml).orElseThrow();
                assertEquals(1, sp(descriptor).getAssertionConsumerServices().size());
                assertEquals(4, sp(descriptor).getSingleLogoutServices().size());
            }
        }
    }

    @Test
    public void publishesTheCurrentConfigurationWhenTheMetadataFileExists(@TempDir final Path directory) throws Exception {
        new SAML2ServiceProviderMetadataResolver(configuration(directory));
        val file = directory.resolve("metadata.xml");
        val stored = Files.readString(file);

        // the application restarts with a new certificate and other options
        val configuration = configuration(directory);
        configuration.getKeystore().setResource(new FileSystemResource(directory.resolve("renewed.jks")));
        configuration.setAuthnRequestSigned(true).setWantsAssertionsSigned(true).setSignMetadata(true).reinit();
        val xml = new SAML2ServiceProviderMetadataResolver(configuration).getMetadata();

        verifySignature(configuration, xml);
        val descriptor = sp((EntityDescriptor) Configuration.deserializeSamlObject(xml).orElseThrow());
        val publishedKey = KeyInfoSupport.getCertificates(descriptor.getKeyDescriptors().getFirst().getKeyInfo()).getFirst().getPublicKey();
        assertAll(
            () -> assertEquals(configuration.getCredentialProvider().getCredential().getPublicKey(), publishedKey),
            () -> assertTrue(descriptor.isAuthnRequestsSigned()),
            () -> assertTrue(descriptor.getWantAssertionsSigned()),
            () -> assertEquals(stored, Files.readString(file)));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void reloadsMetadataFromASingleUseStream(final boolean explicitGenerator, @TempDir final Path directory) throws Exception {
        val configuration = configuration(directory);
        val generator = configuration.toMetadataGenerator();
        val original = generator.buildEntityDescriptor();
        val bytes = generator.getMetadata(original).getBytes(StandardCharsets.UTF_8);
        val resource = new InputStreamResource(new ByteArrayInputStream(bytes));
        configuration.getServiceProviderMetadata().setResource(resource);
        if (explicitGenerator) {
            configuration.setMetadataGenerator(new SAML2FileSystemMetadataGenerator(resource));
        }

        val resolver = new SAML2ServiceProviderMetadataResolver(configuration);
        assertEquals(original.getID(), ((EntityDescriptor) resolver.getEntityDescriptorElement()).getID());
        resolver.resolve(true);
        assertEquals(original.getID(), ((EntityDescriptor) resolver.getEntityDescriptorElement()).getID());
    }

    @Test
    public void writesMetadataWithAMatchingXmlEncoding(@TempDir final Path directory) throws Exception {
        val file = directory.resolve("metadata.xml");
        val generator = new SAML2FileSystemMetadataGenerator(new FileSystemResource(file));
        val xml = """
            <?xml version="1.0" encoding="ISO-8859-1"?>
            <EntityDescriptor xmlns="urn:oasis:names:tc:SAML:2.0:metadata" entityID="urn:pac4j:sp">
                <Organization><OrganizationName xml:lang="fr">café</OrganizationName></Organization>
            </EntityDescriptor>
            """;
        assertTrue(generator.storeMetadata(xml, true));
        try (val stream = Files.newInputStream(file)) {
            val document = Configuration.getParserPool().parse(stream);
            assertEquals("café", document.getElementsByTagNameNS("*", "OrganizationName").item(0).getTextContent());
        }
    }

    @Test
    public void preservesTheContactTypeUnderTurkishLocale() {
        val previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"));
            val contact = new SAML2MetadataContactPerson();
            contact.setType("BILLING");
            val generator = new SAML2InMemoryMetadataGenerator();
            generator.setContactPersons(List.of(contact));
            val person = sp(generator.buildEntityDescriptor()).getContactPersons().getFirst();
            assertEquals(ContactPersonTypeEnumeration.BILLING, person.getType());
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    public void mergesTheNewCallbackIntoTheStoredMetadata(@TempDir final Path directory) {
        val configuration = configuration(directory);
        configuration.setCallbackUrl("https://sp.example.org/first");
        new SAML2ServiceProviderMetadataResolver(configuration);
        configuration.setCallbackUrl("https://sp.example.org/second");
        val resolver = new SAML2ServiceProviderMetadataResolver(configuration);
        val descriptor = (EntityDescriptor) resolver.getEntityDescriptorElement();
        assertEquals(1, sp(descriptor).getAssertionConsumerServices().stream().filter(acs -> Boolean.TRUE.equals(acs.isDefault())).count());
        assertEquals(List.of("https://sp.example.org/first", "https://sp.example.org/second"),
            sp(descriptor).getAssertionConsumerServices().stream().map(service -> service.getLocation()).toList());
    }

    @Test
    public void signsTheMergedMetadata(@TempDir final Path directory) throws Exception {
        val configuration = configuration(directory);
        configuration.setSignMetadata(true);
        new SAML2ServiceProviderMetadataResolver(configuration);
        configuration.setCallbackUrl("https://sp.example.org/second");
        new SAML2ServiceProviderMetadataResolver(configuration);
        val xml = Files.readString(directory.resolve("metadata.xml"));
        val entity = (EntityDescriptor) Configuration.deserializeSamlObject(xml).orElseThrow();
        assertEquals(2, sp(entity).getAssertionConsumerServices().size());
        verifySignature(configuration, xml);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void mergesIntoMetadataSignedByAThirdParty(final boolean signGroup, @TempDir final Path directory) throws Exception {
        val configuration = configuration(directory);
        val entity = configuration.toMetadataGenerator().buildEntityDescriptor();
        val group = new EntitiesDescriptorBuilder().buildObject();
        if (signGroup) {
            group.getEntityDescriptors().add(entity);
        }
        val root = signGroup ? group : entity;
        new DefaultSAML2MetadataSigner(configuration).sign(root);
        val file = directory.resolve("metadata.xml");
        val signedXml = SerializeSupport.nodeToString(root.getDOM());
        Files.writeString(file, signedXml);

        new SAML2ServiceProviderMetadataResolver(configuration);
        assertEquals(signedXml, Files.readString(file));

        configuration.setCallbackUrl("https://sp.example.org/new-callback");
        new SAML2ServiceProviderMetadataResolver(configuration);
        val merged = (EntityDescriptor) Configuration.deserializeSamlObject(Files.readString(file)).orElseThrow();
        assertNull(merged.getSignature());
        assertEquals(List.of("https://sp.example.org/callback", "https://sp.example.org/new-callback"),
            sp(merged).getAssertionConsumerServices().stream().map(service -> service.getLocation()).toList());
    }

    @Test
    public void preservesTheSignatureOfStoredMetadata(@TempDir final Path directory) throws Exception {
        val configuration = configuration(directory);
        configuration.setSignMetadata(true);
        val resolver = new SAML2ServiceProviderMetadataResolver(configuration);
        verifySignature(configuration, Files.readString(directory.resolve("metadata.xml")));
        verifySignature(configuration, resolver.getMetadata());
    }

    @Test
    public void preservesTheSignatureWhenSerializingAnOpenSamlObject(@TempDir final Path directory) throws Exception {
        val configuration = configuration(directory);
        configuration.setSignMetadata(true);
        val descriptor = configuration.toMetadataGenerator().buildEntityDescriptor();
        verifySignature(configuration, Configuration.serializeSamlObject(descriptor).toString());
    }

    @Test
    public void preservesTheSignatureOfTheSuppliedDescriptor(@TempDir final Path directory) throws Exception {
        val configuration = configuration(directory);
        configuration.setSignMetadata(true);
        val descriptor = configuration.toMetadataGenerator().buildEntityDescriptor();
        verifySignature(configuration, new SAML2DelegatingMetadataResolver(descriptor).getMetadata());
    }

    @Test
    public void preservesTheSignatureOfSingleRoleIdentityProviderMetadata(@TempDir final Path directory) throws Exception {
        val configuration = configuration(directory);
        val metadata = new ClassPathResource("idp-metadata.xml").getContentAsString(StandardCharsets.UTF_8);
        val entity = (EntityDescriptor) Configuration.deserializeSamlObject(metadata).orElseThrow();
        entity.getRoleDescriptors().removeIf(role -> !(role instanceof IDPSSODescriptor));
        new DefaultSAML2MetadataSigner(configuration).sign(entity);
        val signed = SerializeSupport.nodeToString(entity.getDOM());
        verifySignature(configuration, signed);
        configuration.getIdentityProviderMetadata().setResource(new ByteArrayResource(signed.getBytes(StandardCharsets.UTF_8)));
        val resolver = new SAML2IdentityProviderMetadataResolver(configuration);
        resolver.resolve();
        verifySignature(configuration, resolver.getMetadata());
    }

    @Test
    public void generatesSignedMetadataWhenAnExternalResolverReleasedTheDom(@TempDir final Path directory) throws Exception {
        val configuration = configuration(directory);
        configuration.setSignMetadata(true);
        val external = configuration.toMetadataGenerator().buildEntityDescriptor();
        external.releaseDOM();
        external.releaseChildrenDOM(true);
        val resolver = new SAML2ServiceProviderMetadataResolver(configuration) {
            @Override
            public EntityDescriptor getEntityDescriptorElement() {
                return external;
            }
        };
        verifySignature(configuration, resolver.getMetadata());
    }

    @Test
    public void returnsVerifiableSignedXml(@TempDir final Path directory) throws Exception {
        val configuration = configuration(directory);
        val generator = configuration.toMetadataGenerator();
        val metadata = generator.getMetadata(generator.buildEntityDescriptor());
        verifySignature(configuration, new DefaultSAML2MetadataSigner(configuration).sign(metadata));
    }

    private static SAML2Configuration configuration(final Path directory) {
        val configuration = new SAML2Configuration(new KeystoreProperties("classpath:samlKeystore.jks")
            .setKeystorePassword("pac4j-demo-passwd").setPrivateKeyPassword("pac4j-demo-passwd"),
            new ResourceProperties("classpath:idp-metadata.xml"));
        configuration.setServiceProviderEntityId("urn:pac4j:sp");
        configuration.setCallbackUrl("https://sp.example.org/callback");
        configuration.getServiceProviderMetadata().setResource(new FileSystemResource(directory.resolve("metadata.xml")));
        configuration.init();
        return configuration;
    }

    private static SPSSODescriptor sp(final EntityDescriptor descriptor) {
        return descriptor.getSPSSODescriptor(SAMLConstants.SAML20P_NS);
    }

    private static void verifySignature(final SAML2Configuration configuration, final String xml) throws Exception {
        val descriptor = (EntityDescriptor) Configuration.deserializeSamlObject(xml).orElseThrow();
        assertNotNull(descriptor.getSignature());
        SignatureValidator.validate(descriptor.getSignature(), configuration.getCredentialProvider().getCredential());
    }
}
