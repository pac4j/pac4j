package org.pac4j.saml.metadata.mongo;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.opensaml.saml.metadata.resolver.impl.AbstractMetadataResolver;
import org.opensaml.saml.saml2.metadata.EntityDescriptor;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.saml.exceptions.SAMLException;
import org.pac4j.saml.metadata.BaseSAML2MetadataGenerator;
import org.pac4j.saml.util.Configuration;
import org.springframework.core.io.ByteArrayResource;

import java.nio.charset.StandardCharsets;

import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Projections.include;
import static com.mongodb.client.model.Updates.set;

/**
 * This is {@link SAML2MongoMetadataGenerator}
 * that stores service provider metadata in a MongoDb database.
 *
 * @author Misagh Moayyed
 * @since 5.7.0
 */
@Getter
@Setter
@Accessors(chain = true)
public class SAML2MongoMetadataGenerator extends BaseSAML2MetadataGenerator {
    private final MongoClient mongoClient;
    private final String entityId;

    private String metadataDatabase = "saml2";

    private String metadataCollection = "metadata";

    public SAML2MongoMetadataGenerator(final MongoClient mongoClient, final String entityId) {
        this.mongoClient = mongoClient;
        this.entityId = entityId;
        super.setEntityId(entityId);
    }

    /** {@inheritDoc} */
    @Override
    public AbstractMetadataResolver createMetadataResolver() throws Exception {
        val document = getCollection().find(buildMetadataDocumentFilter(entityId)).first();
        if (document == null) {
            throw new SAMLException("Unable to locate metadata document for " + entityId);
        }
        val metadata = document.getString("metadata");
        return readMetadataResource(new ByteArrayResource(metadata.getBytes(StandardCharsets.UTF_8)));
    }

    /**
     * <p>buildMetadataDocumentFilter.</p>
     *
     * @param entityId a {@link String} object
     * @return a {@link Bson} object
     */
    protected Bson buildMetadataDocumentFilter(final String entityId) {
        return eq("entityId", entityId);
    }

    /** {@inheritDoc} */
    @Override
    public boolean storeMetadata(final String metadata, final boolean force) {
        if (StringUtils.isBlank(metadata)) {
            logger.info("No metadata is provided");
            return false;
        }

        var metadataToUse = isSignMetadata() ? getMetadataSigner().sign(metadata) : metadata;
        CommonHelper.assertNotBlank("metadata", metadataToUse);

        var metadataEntityId = Configuration.deserializeSamlObject(metadataToUse)
            .map(EntityDescriptor.class::cast)
            .map(EntityDescriptor::getEntityID)
            .orElseThrow();
        if (!metadataEntityId.equals(this.entityId)) {
            throw new SAMLException("Entity id from metadata " + metadataEntityId
                + " does not match supplied entity id " + this.entityId);
        }

        val collection = getCollection();
        val filter = buildMetadataDocumentFilter(metadataEntityId);
        if (collection.find(filter).projection(include("_id")).first() == null) {
            val document = new Document("entityId", metadataEntityId).append("metadata", metadataToUse);
            return collection.insertOne(document).getInsertedId() != null;
        }
        return collection.updateOne(filter, set("metadata", metadataToUse)).getMatchedCount() == 1;
    }

    /**
     * <p>getCollection.</p>
     *
     * @return a {@link MongoCollection} object
     */
    protected MongoCollection<Document> getCollection() {
        val db = mongoClient.getDatabase(metadataDatabase);
        return db.getCollection(metadataCollection);
    }
}
