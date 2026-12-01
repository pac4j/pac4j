package org.pac4j.saml.client;

import lombok.val;
import org.opensaml.saml.saml2.core.NameID;
import org.pac4j.core.config.properties.KeystoreProperties;
import org.pac4j.core.config.properties.ResourceProperties;
import org.pac4j.test.util.TestsConstants;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.metadata.SAML2ServiceProviderRequestedAttribute;
import org.pac4j.saml.store.HttpSessionStoreFactory;
import org.pac4j.saml.util.Configuration;
import org.springframework.core.io.FileSystemResource;

import java.io.File;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Abstract class to test the {@link SAML2Client}.
 */
public abstract class AbstractSAML2ClientTests implements TestsConstants {

    protected AbstractSAML2ClientTests() {
        assertNotNull(Configuration.getParserPool());
        assertNotNull(Configuration.getMarshallerFactory());
        assertNotNull(Configuration.getUnmarshallerFactory());
        assertNotNull(Configuration.getBuilderFactory());
    }

    protected final SAML2Client getClient() {
        val cfg = getSaml2Configuration();
        val saml2Client = new SAML2Client(cfg);
        saml2Client.setCallbackUrl(getCallbackUrl());
        return saml2Client;
    }

    protected SAML2Configuration getSaml2Configuration() {
        val cfg = new SAML2Configuration(
            new KeystoreProperties("target/samlKeystore.jks").setKeystorePassword("pac4j-demo-passwd")
                .setPrivateKeyPassword("pac4j-demo-passwd").setForceKeystoreGeneration(true),
            new ResourceProperties("classpath:testshib-providers.xml"));

        cfg.setMaximumAuthenticationLifetime(3600);
        cfg.setAuthnRequestBindingType(getAuthnRequestBindingType());
        cfg.setServiceProviderEntityId("urn:mace:saml:pac4j.org");
        cfg.setForceServiceProviderMetadataGeneration(true);
        cfg.getServiceProviderMetadata().setResource(new FileSystemResource(new File("target", "sp-metadata.xml").getAbsolutePath()));
        cfg.setSamlMessageStoreFactory(new HttpSessionStoreFactory());
        cfg.setAuthnRequestSubjectNameId("user@example.org");
        cfg.setAuthnRequestSubjectNameIdFormat(NameID.EMAIL);

        val attribute =
            new SAML2ServiceProviderRequestedAttribute("urn:oid:1.3.6.1.4.1.5923.1.1.1.6", "eduPersonPrincipalName");
        attribute.setServiceLang("fr");
        attribute.setServiceName("MySAML2ServiceProvider");
        cfg.getRequestedServiceProviderAttributes().add(attribute);

        return cfg;
    }

    protected abstract String getCallbackUrl();

    protected abstract String getAuthnRequestBindingType();
}
