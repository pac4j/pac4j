package org.pac4j.saml.crypto;

import lombok.val;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.opensaml.saml.saml2.metadata.impl.SPSSODescriptorBuilder;
import org.opensaml.security.credential.BasicCredential;
import org.opensaml.xmlsec.SignatureSigningParameters;
import org.pac4j.core.config.properties.KeystoreProperties;
import org.pac4j.core.config.properties.ResourceProperties;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.util.Configuration;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests key information and signature parameters created by the SAML credential providers.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public class CredentialProviderTests {

    @BeforeAll
    static void initializeOpenSaml() {
        assertNotNull(Configuration.getBuilderFactory());
    }

    private final SAML2Configuration configuration = new SAML2Configuration(
        new KeystoreProperties("classpath:samlKeystore.jks")
            .setKeystorePassword("pac4j-demo-passwd").setPrivateKeyPassword("pac4j-demo-passwd"),
        new ResourceProperties("classpath:testshib-providers.xml"));

    @Test
    public void returnsTheSigningParametersProvidedByTheHook() {
        val descriptor = new SPSSODescriptorBuilder().buildObject();
        val replacement = new DefaultSignatureSigningParametersProvider(configuration).build(descriptor);
        val provider = new DefaultSignatureSigningParametersProvider(configuration) {
            @Override
            protected SignatureSigningParameters augmentSignatureSigningParameters(final SignatureSigningParameters params) {
                return replacement;
            }
        };
        assertSame(replacement, provider.build(descriptor));
    }

    @Test
    public void generatesKeyInfoForTheSuppliedPublicKeyCredential() {
        val provider = new KeyStoreCredentialProvider(configuration);
        val credential = new BasicCredential(provider.getCredential().getPublicKey());
        val keyInfo = provider.generateKeyInfoForCredential(credential);
        assertNotNull(keyInfo);
        assertEquals(1, keyInfo.getKeyValues().size());
        assertEquals(1, provider.getKeyInfo().getX509Datas().size());
    }
}
