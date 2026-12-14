package org.pac4j.saml.metadata;

import lombok.RequiredArgsConstructor;
import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.opensaml.saml.metadata.resolver.impl.AbstractMetadataResolver;
import org.pac4j.core.config.properties.ResourceProperties;
import org.pac4j.saml.util.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.WritableResource;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;

/**
 * Generates metadata object with standard values and overridden user defined values.
 *
 * @author Misagh Moayyed
 * @since 4.0.1
 */
@RequiredArgsConstructor(staticName = "fromProperties")
public class SAML2FileSystemMetadataGenerator extends BaseSAML2MetadataGenerator {

    private final ResourceProperties metadataProperties;

    public SAML2FileSystemMetadataGenerator(final Resource metadataResource) {
        this(new ResourceProperties().setResource(metadataResource));
    }

    @Override
    protected AbstractMetadataResolver createMetadataResolver() throws Exception {
        // Merging and resolving the stored descriptor may read the same resource twice.
        metadataProperties.makeReadableMultipleTimes();
        val metadataResource = metadataProperties.getResource();
        if (metadataResource != null && metadataResource.isReadable()) {
            return readMetadataResource(metadataResource);
        }
        return null;
    }

    @Override
    public boolean storeMetadata(final String metadata, final boolean force) throws Exception {
        val metadataResource = metadataProperties.getResource();
        if (metadataResource == null || StringUtils.isBlank(metadata)) {
            logger.info("No metadata or resource is provided");
            return false;
        }
        if (!(metadataResource instanceof WritableResource)) {
            logger.warn("Unable to store metadata, as resource is not writable");
            return false;
        }

        if (metadataResource.exists() && !force) {
            logger.info("Metadata file already exists at {}.", metadataResource.getFile());
        } else {
            logger.info("Writing metadata to {}", metadataResource.getFilename());
            val parent = metadataResource.getFile().getParentFile();
            if (parent != null) {
                logger.debug("Attempting to create directory structure for: {}", parent.getCanonicalPath());
                if (!parent.exists() && !parent.mkdirs()) {
                    logger.warn("Could not construct the directory structure for metadata: {}", parent.getCanonicalPath());
                }
            }
            // Validate before opening the destination. Reformatting signed XML would invalidate its signature.
            val document = Configuration.getParserPool().parse(new StringReader(metadata));
            val xml = StringUtils.replaceOnce(metadata, document.getXmlEncoding(), StandardCharsets.UTF_8.name());

            val destination = WritableResource.class.cast(metadataResource);
            try (var spMetadataOutputStream = destination.getOutputStream()) {
                spMetadataOutputStream.write(xml.getBytes(StandardCharsets.UTF_8));
            }
            if (destination.exists()) {
                if (isSignMetadata()) {
                    getMetadataSigner().sign(metadataResource.getFile());
                }
                return true;
            }
        }
        return false;
    }
}
