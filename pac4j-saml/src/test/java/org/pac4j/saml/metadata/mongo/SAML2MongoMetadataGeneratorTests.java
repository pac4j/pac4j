package org.pac4j.saml.metadata.mongo;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.event.CommandListener;
import com.mongodb.event.CommandStartedEvent;
import lombok.val;
import net.shibboleth.shared.resolver.CriteriaSet;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opensaml.core.criterion.EntityIdCriterion;
import org.opensaml.xmlsec.signature.support.SignatureValidator;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.exceptions.SAMLException;
import org.pac4j.saml.util.ConfigurationManager;
import org.pac4j.saml.util.DefaultConfigurationManager;
import org.pac4j.test.mongo.MongoServer;
import org.pac4j.test.util.TestsConstants;
import org.springframework.core.io.ClassPathResource;

import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Updates.set;
import static org.junit.jupiter.api.Assertions.*;

/**
 * This is {@link SAML2MongoMetadataGeneratorTests}.
 *
 * @author Misagh Moayyed
 * @since 5.7.0
 */
public class SAML2MongoMetadataGeneratorTests implements TestsConstants {
    private static final int PORT = 37018;
    private static final String ENTITY_ID = "org:pac4j:example";

    private final MongoServer mongoServer = new MongoServer();

    private MongoClient mongo;
    private SAML2MongoMetadataGenerator mongoMetadataGenerator;

    @BeforeEach
    public void setUp() {
        mongoServer.start(PORT);

        mongo = MongoClients.create(connectionString());
        val db = mongo.getDatabase("saml2");
        db.createCollection("metadata");

        mongoMetadataGenerator = new SAML2MongoMetadataGenerator(mongo, ENTITY_ID);
    }

    @AfterEach
    public void tearDown() {
        mongo.close();
        mongoServer.stop();
    }

    private static String connectionString() {
        return "mongodb://localhost:" + PORT;
    }

    @Test
    public void buildsMetadataForTheConstructorEntityId() throws Exception {
        val entity = mongoMetadataGenerator.buildEntityDescriptor();
        assertEquals(ENTITY_ID, entity.getEntityID());
        assertTrue(mongoMetadataGenerator.storeMetadata(mongoMetadataGenerator.getMetadata(entity), false));
    }

    @Test
    public void keepsTheStorageIdWhenConfigurationSpecifiesADifferentEntity() throws Exception {
        mongoMetadataGenerator.setEntityId("urn:pac4j:another");
        val entity = mongoMetadataGenerator.buildEntityDescriptor();
        val metadata = mongoMetadataGenerator.getMetadata(entity);
        assertThrows(SAMLException.class, () -> mongoMetadataGenerator.storeMetadata(metadata, false));
    }

    @Test
    public void preservesAConcurrentChangeToAnotherField() throws Exception {
        val collection = mongo.getDatabase("saml2").getCollection("metadata");
        val filter = eq("entityId", ENTITY_ID);
        collection.insertOne(new Document("entityId", ENTITY_ID).append("owner", "first team"));
        val settings = MongoClientSettings.builder().applyConnectionString(new ConnectionString(connectionString()))
            .addCommandListener(new CommandListener() {
                @Override
                public void commandStarted(final CommandStartedEvent event) {
                    if ("update".equals(event.getCommandName())) {
                        collection.updateOne(filter, set("owner", "second team"));
                    }
                }
            }).build();
        try (val writer = MongoClients.create(settings)) {
            val generator = new SAML2MongoMetadataGenerator(writer, ENTITY_ID);
            generator.setEntityId(ENTITY_ID);
            val metadata = generator.getMetadata(generator.buildEntityDescriptor());
            assertTrue(generator.storeMetadata(metadata, false));
            val stored = collection.find(filter).first();
            assertNotNull(stored);
            assertEquals(metadata, stored.getString("metadata"));
            assertEquals("second team", stored.getString("owner"));
        }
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
        configuration.setMetadataGenerator(this.mongoMetadataGenerator);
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
