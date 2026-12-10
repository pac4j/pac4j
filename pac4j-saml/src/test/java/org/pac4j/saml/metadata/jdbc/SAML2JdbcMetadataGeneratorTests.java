package org.pac4j.saml.metadata.jdbc;

import lombok.val;
import net.shibboleth.shared.resolver.CriteriaSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opensaml.core.criterion.EntityIdCriterion;
import org.opensaml.xmlsec.signature.support.SignatureValidator;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.exceptions.SAMLException;
import org.pac4j.saml.util.ConfigurationManager;
import org.pac4j.saml.util.DefaultConfigurationManager;
import org.pac4j.test.util.TestsConstants;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This is {@link SAML2JdbcMetadataGeneratorTests}.
 *
 * @author Misagh Moayyed
 * @since 5.7.0
 */
public class SAML2JdbcMetadataGeneratorTests implements TestsConstants {
    private static final String ENTITY_ID = "org:pac4j:example";

    private EmbeddedDatabase dataSource;
    private JdbcTemplate template;
    private SAML2JdbcMetadataGenerator jdbcMetadataGenerator;

    @BeforeEach
    public void setUp() {
        dataSource = new EmbeddedDatabaseBuilder()
            .generateUniqueName(true)
            .setType(EmbeddedDatabaseType.H2)
            .build();
        template = new JdbcTemplate(dataSource);
        template.execute("CREATE TABLE sp_metadata (entityId VARCHAR(255), metadata CHARACTER LARGE OBJECT)");
        jdbcMetadataGenerator = new SAML2JdbcMetadataGenerator(template, ENTITY_ID);
    }

    @AfterEach
    public void tearDown() {
        dataSource.shutdown();
    }

    @Test
    public void buildsMetadataForTheConstructorEntityId() throws Exception {
        val entity = jdbcMetadataGenerator.buildEntityDescriptor();
        assertEquals(ENTITY_ID, entity.getEntityID());
        assertTrue(jdbcMetadataGenerator.storeMetadata(jdbcMetadataGenerator.getMetadata(entity), false));
    }

    @Test
    public void keepsTheStorageIdWhenConfigurationSpecifiesADifferentEntity() throws Exception {
        jdbcMetadataGenerator.setEntityId("urn:pac4j:another");
        val entity = jdbcMetadataGenerator.buildEntityDescriptor();
        val metadata = jdbcMetadataGenerator.getMetadata(entity);
        assertThrows(SAMLException.class, () -> jdbcMetadataGenerator.storeMetadata(metadata, false));
    }

    @Test
    public void storesAndUpdatesAnEntityIdWithAnApostrophe() throws Exception {
        val id = "https://sp.example.org/o'connor";
        val generator = new SAML2JdbcMetadataGenerator(template, id);
        generator.setEntityId(id);
        val entity = generator.buildEntityDescriptor();
        assertTrue(generator.storeMetadata(generator.getMetadata(entity), false));
        val updated = generator.buildEntityDescriptor();
        assertTrue(generator.storeMetadata(generator.getMetadata(updated), false));
        val result = generator.buildMetadataResolver().resolveSingle(new CriteriaSet(new EntityIdCriterion(id)));
        assertNotNull(result);
        assertEquals(updated.getID(), result.getID());
    }

    @Test
    public void testMetadata() throws Exception {
        ConfigurationManager mgr = new DefaultConfigurationManager();
        mgr.configure();

        val configuration = new SAML2Configuration();
        configuration.getKeystore().setForceKeystoreGeneration(true)
            .setPath("target/keystore.jks")
            .setKeystorePassword("pac4j")
            .setPrivateKeyPassword("pac4j");
        configuration.setSignMetadata(true);
        configuration.setServiceProviderEntityId(ENTITY_ID);
        configuration.setMetadataGenerator(this.jdbcMetadataGenerator);
        configuration.getIdentityProviderMetadata().setResource(new ClassPathResource("idp-metadata.xml"));
        configuration.init();

        var metadataGenerator = configuration.toMetadataGenerator();
        val entity = metadataGenerator.buildEntityDescriptor();
        assertNotNull(entity);
        val metadata = metadataGenerator.getMetadata(entity);
        assertNotNull(metadata);

        assertTrue(metadataGenerator.storeMetadata(metadata, true));
        var resolver = metadataGenerator.buildMetadataResolver();
        assertNotNull(resolver);
        var entityDescriptor = resolver.resolveSingle(new CriteriaSet(new EntityIdCriterion(configuration.getServiceProviderEntityId())));
        assertNotNull(entityDescriptor);

        assertEquals(entity.getID(), entityDescriptor.getID());
        assertNotNull(entityDescriptor.getSignature());
        SignatureValidator.validate(entityDescriptor.getSignature(), configuration.getCredentialProvider().getCredential());

        // now update
        assertTrue(metadataGenerator.storeMetadata(metadata, true));
    }
}
