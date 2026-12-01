package org.pac4j.saml.metadata.keystore;

import lombok.val;
import org.apache.commons.io.FileUtils;
import org.apache.commons.lang3.RandomStringUtils;
import org.junit.jupiter.api.Test;
import org.pac4j.core.keystore.generation.FileSystemKeystoreGenerator;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.crypto.CredentialProvider;
import org.pac4j.saml.crypto.KeyStoreCredentialProvider;
import org.pac4j.saml.util.ConfigurationManager;
import org.pac4j.saml.util.DefaultConfigurationManager;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * This is {@link FileSystemKeystoreGeneratorTests}.
 *
 * @author Misagh Moayyed
 */
public class FileSystemKeystoreGeneratorTests {

    @Test
    public void verifyKeystoreGenForNewDirectory() throws Exception {
        final ConfigurationManager mgr = new DefaultConfigurationManager();
        mgr.configure();

        val configuration = new SAML2Configuration();
        configuration.getKeystore().setCertificateSignatureAlg("SHA256withRSA")
            .setKeyStoreAlias("custom")
            .setForceKeystoreGeneration(true);

        val path = RandomStringUtils.randomAlphabetic(4);
        configuration.getKeystore().setPath(String.format("%s/%s/keystore.jks", FileUtils.getTempDirectoryPath(), path));

        configuration.getKeystore().setKeystorePassword("pac4j")
            .setPrivateKeyPassword("pac4j");
        configuration.getServiceProviderMetadata().setResource(new FileSystemResource("target/out.xml"));
        configuration.getIdentityProviderMetadata().setResource(new ClassPathResource("idp-metadata.xml"));
        configuration.init();

        assertInstanceOf(FileSystemKeystoreGenerator.class, configuration.getKeystore().getKeystoreGenerator());
        assertEquals("custom", configuration.getKeystore().getKeyStoreAlias());
        assertTrue(configuration.getKeystore().getResource().getFile().exists());
    }

    @Test
    public void verifyKeystoreGeneration() throws Exception {
        final ConfigurationManager mgr = new DefaultConfigurationManager();
        mgr.configure();

        val configuration = new SAML2Configuration();
        configuration.getKeystore().setCertificateSignatureAlg("SHA256withRSA")
            .setForceKeystoreGeneration(true)
            .setPath("target/keystore.jks")
            .setKeystorePassword("pac4j")
            .setPrivateKeyPassword("pac4j");
        configuration.getServiceProviderMetadata().setResource(new FileSystemResource("target/out.xml"));
        configuration.getIdentityProviderMetadata().setResource(new ClassPathResource("idp-metadata.xml"));
        configuration.init();

        assertInstanceOf(FileSystemKeystoreGenerator.class, configuration.getKeystore().getKeystoreGenerator());
        assertTrue(configuration.getKeystore().getResource().getFile().exists());

        assertEquals("SAML2FileSystemKeystoreGenerator", configuration.getKeystore().getKeyStoreAlias());
        final CredentialProvider provider = new KeyStoreCredentialProvider(configuration);
        assertNotNull(provider.getCredentialResolver());
        assertNotNull(provider.getCredential());
        assertNotNull(provider.getKeyInfo());
    }
}
