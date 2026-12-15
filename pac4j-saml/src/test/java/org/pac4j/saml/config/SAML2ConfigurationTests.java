package org.pac4j.saml.config;

import lombok.val;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.pac4j.core.config.properties.KeystoreProperties;
import org.pac4j.core.config.properties.ResourceProperties;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.saml.crypto.KeyStoreCredentialProvider;
import org.pac4j.saml.exceptions.SAMLException;
import org.pac4j.saml.metadata.SAML2FileSystemMetadataGenerator;
import org.pac4j.saml.metadata.SAML2InMemoryMetadataGenerator;
import org.pac4j.saml.metadata.SAML2MetadataResolver;
import org.pac4j.saml.util.SAML2UrlResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.FileUrlResource;
import org.springframework.core.io.UrlResource;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.io.File;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Period;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This is {@link SAML2ConfigurationTests}.
 *
 * @author Misagh Moayyed
 */
public class SAML2ConfigurationTests {
    @Test
    public void verifySigningCertExported() {
        val configuration = new SAML2Configuration();
        configuration.getKeystore().setForceKeystoreGeneration(true)
            .setPath("target/keystore.jks")
            .setKeystorePassword("pac4j")
            .setPrivateKeyPassword("pac4j");
        configuration.getServiceProviderMetadata().setResource(new FileSystemResource("target/out.xml"));
        configuration.getIdentityProviderMetadata().setResource(new ClassPathResource("idp-metadata.xml"));
        configuration.init();
        val signingCertPem = new File("target/saml-signing-cert.pem");
        assertTrue(signingCertPem.exists());
        val signingCert = new File("target/saml-signing-cert.crt");
        assertTrue(signingCert.exists());
        val signingCertKey = new File("target/saml-signing-cert.key");
        assertTrue(signingCertKey.exists());
    }

    @Test
    public void verifySigningCertNamedExported() {
        val certNamePart = "id-09 _*#AD";
        val certNameResult = "id-09_AD";
        val configuration = new SAML2Configuration();
        configuration.getKeystore().setForceKeystoreGeneration(true)
            .setPath("target/keystore.jks")
            .setCertificateNameToAppend(certNamePart)
            .setKeystorePassword("pac4j")
            .setPrivateKeyPassword("pac4j");
        configuration.getServiceProviderMetadata().setResource(new FileSystemResource("target/out.xml"));
        configuration.getIdentityProviderMetadata().setResource(new ClassPathResource("idp-metadata.xml"));
        configuration.init();
        val signingCertPem = new File("target/saml-signing-cert-" + certNameResult + ".pem");
        assertTrue(signingCertPem.exists());
        val signingCert = new File("target/saml-signing-cert-" + certNameResult + ".crt");
        assertTrue(signingCert.exists());
        val signingCertKey = new File("target/saml-signing-cert-" + certNameResult + ".key");
        assertTrue(signingCertKey.exists());
    }

    @Test
    @Disabled("Depends on the TLS response from expired.badssl.com")
    public void verifyIdentityProviderMetadataUrlWithBadSslCert() throws Exception {
        val metadataUrl = "https://expired.badssl.com/";
        val configuration = new SAML2Configuration(
            new KeystoreProperties("target/keystore.jks").setKeystorePassword("pac4j")
                .setPrivateKeyPassword("pac4j").setForceKeystoreGeneration(true),
            new ResourceProperties(metadataUrl));
        configuration.getServiceProviderMetadata().setResource(new FileSystemResource("target/out.xml"));
        configuration.init();
        var metadataResolver = configuration.getIdentityProviderMetadataResolver().resolve();
        assertNull(metadataResolver);
        configuration.setSslSocketFactory(disabledSslContext().getSocketFactory());
        configuration.setHostnameVerifier((s, sslSession) -> true);
        // a forced reload bypasses the graceful degradation of load() and surfaces the failure
        assertThrows(TechnicalException.class, () -> configuration.getIdentityProviderMetadataResolver().resolve(true));
    }

    @Test
    public void shouldBeAbleToUseAnIdpMetadataResourceWithTheDefaultMetadataResolver() {
        var configuration = new SAML2Configuration();
        configuration.getKeystore().setPath("target/keystore.jks")
            .setKeystorePassword("pac4j")
            .setPrivateKeyPassword("pac4j");
        configuration.getServiceProviderMetadata().setResource(new FileSystemResource("target/out.xml"));

        configuration.getIdentityProviderMetadata().setResource(new ClassPathResource("idp-metadata.xml"));
        configuration.init();

        var idpMetadataResolver = configuration.getIdentityProviderMetadataResolver();
        idpMetadataResolver.resolve();

        var result = idpMetadataResolver.getMetadata();
        assertNotNull(result);
    }

    @Test
    public void verifyRequiredSettingsArePresent() {
        var configurationWithoutKeystore = newValidConfiguration();
        configurationWithoutKeystore.getKeystore().setResource(null);
        var keystoreException = assertThrows(SAMLException.class, configurationWithoutKeystore::init);
        assertEquals("SAML2Configuration is missing required settings: keystore resource/path.", keystoreException.getMessage());

        var configurationWithoutKeystorePassword = newValidConfiguration();
        configurationWithoutKeystorePassword.getKeystore().setKeystorePassword(null);
        var keystorePasswordException = assertThrows(SAMLException.class, configurationWithoutKeystorePassword::init);
        assertEquals("SAML2Configuration is missing required settings: keystore password.", keystorePasswordException.getMessage());

        var configurationWithoutPrivateKeyPassword = newValidConfiguration();
        configurationWithoutPrivateKeyPassword.getKeystore().setPrivateKeyPassword(null);
        var privateKeyPasswordException = assertThrows(SAMLException.class, configurationWithoutPrivateKeyPassword::init);
        assertEquals("SAML2Configuration is missing required settings: private key password.", privateKeyPasswordException.getMessage());

        var configurationWithoutIdentityProviderMetadata = newValidConfiguration();
        configurationWithoutIdentityProviderMetadata.getIdentityProviderMetadata().setResource(null);
        var identityProviderMetadataException = assertThrows(SAMLException.class, configurationWithoutIdentityProviderMetadata::init);
        assertEquals("SAML2Configuration is missing required settings: identity provider metadata resource/path.",
            identityProviderMetadataException.getMessage());
    }

    private static SAML2Configuration newValidConfiguration() {
        var configuration = new SAML2Configuration();
        configuration.getKeystore().setPath("target/keystore.jks")
            .setKeystorePassword("pac4j")
            .setPrivateKeyPassword("pac4j");
        configuration.getServiceProviderMetadata().setResource(new FileSystemResource("target/out.xml"));
        configuration.getIdentityProviderMetadata().setResource(new ClassPathResource("idp-metadata.xml"));
        return configuration;
    }

    @Test
    public void verifyConstructorAppliesKeystoreDefaults() {
        val keystore = new KeystoreProperties("target/keystore.jks");
        val configuration = new SAML2Configuration(keystore, new ResourceProperties("https://idp.example.org/metadata"));
        assertSame(keystore, configuration.getKeystore());
        assertEquals("pac4j-saml", configuration.getProviderName());
        assertEquals("saml-signing-cert", keystore.getCertificatePrefix());
        assertEquals(Period.ofYears(20), keystore.getCertificateExpirationPeriod());
        assertInstanceOf(SAML2UrlResource.class, configuration.getIdentityProviderMetadata().getResource());
    }

    @Test
    public void verifyConstructorKeepsKeystoreSettings() {
        val keystore = new KeystoreProperties().setCertificatePrefix("my-cert").setCertificateExpirationPeriod(Period.ofYears(1));
        new SAML2Configuration(keystore, new ResourceProperties("classpath:idp-metadata.xml"));
        assertEquals("my-cert", keystore.getCertificatePrefix());
        assertEquals(Period.ofYears(1), keystore.getCertificateExpirationPeriod());
    }

    @Test
    public void usesExplicitIdpResolverWithoutAMetadataResource() {
        val configuration = newValidConfiguration();
        val resolver = Mockito.mock(SAML2MetadataResolver.class);
        configuration.setIdentityProviderMetadataResolver(resolver);
        configuration.getIdentityProviderMetadata().setResource(null);
        configuration.init();
        assertSame(resolver, configuration.getIdentityProviderMetadataResolver());
    }

    @Test
    public void generatesAKeyStoreSuppliedBySetter(@TempDir final Path directory) {
        val configuration = newValidConfiguration();
        val file = directory.resolve("sp.jks");
        val keystore = new KeystoreProperties(file.toString()).setKeystorePassword("pac4j").setPrivateKeyPassword("pac4j");
        configuration.setKeystore(keystore);
        configuration.init();
        assertTrue(Files.isRegularFile(file));
        assertTrue(Files.isRegularFile(directory.resolve("saml-signing-cert.pem")));
        assertEquals(Period.ofYears(20), keystore.getCertificateExpirationPeriod());
    }

    @Test
    public void usesTheNewSigningKeyAfterKeystoreRegeneration(@TempDir final Path directory) {
        val configuration = newValidConfiguration();
        val keystore = configuration.getKeystore().setPath(directory.resolve("sp.jks").toString()).setForceKeystoreGeneration(true);
        configuration.init();
        val originalProvider = configuration.getCredentialProvider();
        val previousKey = originalProvider.getCredential().getPublicKey();

        configuration.reinit();
        val replacement = configuration.getCredentialProvider();
        val currentKey = replacement.getCredential().getPublicKey();
        assertNotEquals(previousKey, currentKey);
        assertEquals(new KeyStoreCredentialProvider(configuration).getCredential().getPublicKey(), currentKey);
        assertSame(replacement, configuration.getCredentialProvider());

        keystore.setForceKeystoreGeneration(false);
        configuration.setCredentialProvider(originalProvider);
        configuration.reinit();
        assertSame(originalProvider, configuration.getCredentialProvider());
    }

    @Test
    public void derivesTheEntityIdFromTheFirstCallback() {
        val configuration = new SAML2Configuration();
        configuration.setCallbackUrl("https://sp.example.org/first?client=saml");
        assertEquals("https://sp.example.org/first", configuration.getServiceProviderEntityId());
        configuration.setCallbackUrl("https://sp.example.org/second?client=saml");
        assertEquals("https://sp.example.org/first", configuration.getServiceProviderEntityId());
    }

    @Test
    public void keepsTheConfiguredEntityId() {
        val configuration = new SAML2Configuration().setServiceProviderEntityId("urn:pac4j:sp");
        configuration.setCallbackUrl("https://sp.example.org/first?client=saml");
        assertEquals("urn:pac4j:sp", configuration.getServiceProviderEntityId());
    }

    @Test
    public void usesFileGeneratorsForFileUrls(@TempDir final Path directory) throws Exception {
        val configuration = newValidConfiguration();
        val keystore = directory.resolve("sp.jks");
        configuration.getKeystore().setResource(new FileUrlResource(keystore.toUri().toURL()));
        configuration.getServiceProviderMetadata().setResource(new FileUrlResource(directory.resolve("sp.xml").toUri().toURL()));
        configuration.init();
        assertAll(
            () -> assertTrue(Files.isRegularFile(keystore)),
            () -> assertInstanceOf(SAML2FileSystemMetadataGenerator.class, configuration.getMetadataGenerator()));
    }

    @Test
    public void usesConfiguredTlsForMetadataChangesWhenUrlIsSetAfterConstruction() throws Exception {
        val configuration = newValidConfiguration();
        val connection = Mockito.mock(HttpsURLConnection.class);
        val url = URL.of(URI.create("https://idp.example.org/metadata"), new URLStreamHandler() {
            @Override
            protected URLConnection openConnection(final URL ignored) {
                return connection;
            }
        });
        val sslSocketFactory = SSLContext.getDefault().getSocketFactory();
        configuration.setSslSocketFactory(sslSocketFactory);
        configuration.getIdentityProviderMetadata().setResource(new UrlResource(url));
        configuration.init();

        configuration.getIdentityProviderMetadata().getResource().lastModified();
        Mockito.verify(connection).setSSLSocketFactory(sslSocketFactory);
    }

    @Test
    public void withMetadataGeneratorReplacesTheGeneratorOnTheCopy() {
        val first = new SAML2InMemoryMetadataGenerator();
        val second = new SAML2InMemoryMetadataGenerator();
        val configuration = new SAML2Configuration().setMetadataGenerator(first);

        val copy = configuration.withMetadataGenerator(second);

        assertSame(first, configuration.getMetadataGenerator());
        assertSame(second, copy.getMetadataGenerator());
    }

    private static SSLContext disabledSslContext() throws Exception {
        var trustAllCerts = new TrustManager[]{new X509TrustManager() {
            @Override
            public void checkClientTrusted(X509Certificate[] x509Certificates, String s) {
            }

            @Override
            public void checkServerTrusted(X509Certificate[] x509Certificates, String s) {
            }

            @Override
            public X509Certificate[] getAcceptedIssuers() {
                return null;
            }
        }};

        var sc = SSLContext.getInstance("SSL");
        sc.init(null, trustAllCerts, new SecureRandom());
        return sc;
    }
}
