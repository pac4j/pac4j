package org.pac4j.saml.metadata;

import lombok.Setter;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import net.shibboleth.shared.component.ComponentInitializationException;
import net.shibboleth.shared.resolver.CriteriaSet;
import net.shibboleth.shared.resolver.ResolverException;
import net.shibboleth.shared.xml.XMLParserException;
import org.opensaml.core.criterion.EntityIdCriterion;
import org.opensaml.core.xml.XMLObject;
import org.opensaml.saml.metadata.IterableMetadataSource;
import org.opensaml.saml.metadata.resolver.MetadataResolver;
import org.opensaml.saml.metadata.resolver.filter.impl.EntityRoleFilter;
import org.opensaml.saml.metadata.resolver.impl.DOMMetadataResolver;
import org.opensaml.saml.metadata.resolver.index.impl.RoleMetadataIndex;
import org.opensaml.saml.saml2.metadata.EntityDescriptor;
import org.opensaml.saml.saml2.metadata.IDPSSODescriptor;
import org.apache.commons.lang3.Strings;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.resource.SpringResourceHelper;
import org.pac4j.core.resource.SpringResourceLoader;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.exceptions.SAMLException;
import org.pac4j.saml.util.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLSocketFactory;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Resolve and download idp metadata to form a metadata resolver.
 * <p>
 * The resolver supports proxies using {@link Proxy} when fetching metadata over URL resources.
 *
 * @author Misagh Moayyed
 * @since 1.7
 */
@Slf4j
@Accessors(chain = true)
public class SAML2IdentityProviderMetadataResolver extends SpringResourceLoader<MetadataResolver> implements SAML2MetadataResolver {

    @Setter
    private Proxy proxy = Proxy.NO_PROXY;
    @Setter
    private HostnameVerifier hostnameVerifier;
    @Setter
    private SSLSocketFactory sslSocketFactory;

    private final SAML2Configuration configuration;

    public SAML2IdentityProviderMetadataResolver(final SAML2Configuration configuration) {
        super(configuration.getIdentityProviderMetadata().getResource());
        if (configuration.getSslSocketFactory() != null) {
            setSslSocketFactory(configuration.getSslSocketFactory());
        }
        if (configuration.getHostnameVerifier() != null) {
            setHostnameVerifier(configuration.getHostnameVerifier());
        }
        this.configuration = configuration;
    }

    @Override
    public final MetadataResolver resolve(final boolean force) {
        if (force || loaded == null) {
            init(force);
        }
        return load();
    }

    protected void internalLoad() {
        val t0 = System.currentTimeMillis();
        try {
            this.loaded = initializeMetadataResolver();
        } finally {
            val t1 = System.currentTimeMillis();
            LOGGER.debug("Metadata resolution took: {} ms", t1 - t0);
        }

    }

    protected DOMMetadataResolver initializeMetadataResolver() {
        val metadata = configuration.getIdentityProviderMetadata().getResource();
        if (metadata instanceof UrlResource urlResource) {
            val url = urlResource.getURL();
            if (Strings.CI.equalsAny(url.getProtocol(), HttpConstants.SCHEME_HTTP, HttpConstants.SCHEME_HTTPS)) {
                try {
                    val size = getRangeDownloadSize(url);
                    if (size > 0) {
                        return downloadMetadata(size, urlResource);
                    }
                } catch (final Exception e) {
                    throw CommonHelper.withCauseAndRestoreInterrupt(new TechnicalException("Error downloading idp metadata"), e);
                }
            }
        }
        return loadMetadataFromResource(metadata);
    }

    private HttpURLConnection openConnection(final URL url) throws IOException {
        val connection = (HttpURLConnection) (proxy == null ? url.openConnection() : url.openConnection(proxy));
        connection.setConnectTimeout(configuration.getIdentityProviderMetadataConnectTimeout());
        connection.setReadTimeout(configuration.getIdentityProviderMetadataReadTimeout());
        if (connection instanceof HttpsURLConnection https) {
            if (hostnameVerifier != null) {
                https.setHostnameVerifier(hostnameVerifier);
            }
            if (sslSocketFactory != null) {
                https.setSSLSocketFactory(sslSocketFactory);
            }
        }
        return connection;
    }

    private long getRangeDownloadSize(final URL url) throws IOException {
        val connection = openConnection(url);
        try {
            connection.setRequestMethod("HEAD");
            return "bytes".equalsIgnoreCase(connection.getHeaderField("Accept-Ranges")) ? connection.getContentLengthLong() : -1;
        } finally {
            connection.disconnect();
        }
    }

    private DOMMetadataResolver downloadMetadata(final long size, final UrlResource resource) throws Exception {
        val threads = (int) Math.min(Runtime.getRuntime().availableProcessors(), size);
        val partSize = size / threads;
        val file = Files.createTempFile("idpmetadata", ".xml");
        try (val executor = Executors.newFixedThreadPool(threads)) {
            val futures = new ArrayList<Future<Boolean>>();
            for (var i = 0; i < threads; i++) {
                val start = i * partSize;
                val end = i == threads - 1 ? size - 1 : start + partSize - 1;
                futures.add(executor.submit(() -> downloadRange(resource.getURL(), file, start, end)));
            }
            boolean allPartial = true;
            for (val future : futures) {
                if (!future.get()) {
                    allPartial = false;
                }
            }
            return loadMetadataFromResource(allPartial ? new FileSystemResource(file) : resource);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private boolean downloadRange(final URL url, final Path file, final long start, final long end) throws IOException {
        val connection = openConnection(url);
        try {
            connection.setRequestProperty("Range", "bytes=" + start + '-' + end);
            val status = connection.getResponseCode();
            if (status == HttpURLConnection.HTTP_OK) {
                return false;
            }
            if (status != HttpURLConnection.HTTP_PARTIAL) {
                throw new IOException("Unexpected HTTP status for metadata range: " + status);
            }
            try (var in = connection.getInputStream(); var out = new RandomAccessFile(file.toFile(), "rw")) {
                out.seek(start);
                val buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) != -1) {
                    out.write(buffer, 0, count);
                }
                if (out.getFilePointer() != end + 1) {
                    throw new IOException("Unexpected size for metadata range " + start + "-" + end);
                }
            }
            return true;
        } finally {
            connection.disconnect();
        }
    }

    private DOMMetadataResolver loadMetadataFromResource(final Resource resource) {
        LOGGER.debug("Loading idp metadata from {}", resource);
        try (var in = SpringResourceHelper.getResourceInputStream(
            resource,
            proxy,
            sslSocketFactory,
            hostnameVerifier,
            configuration.getIdentityProviderMetadataConnectTimeout(),
            configuration.getIdentityProviderMetadataReadTimeout()
        )) {
            var parsedInput = Configuration.getParserPool().parse(in);
            var metadataRoot = parsedInput.getDocumentElement();
            var resolver = new SAML2DOMMetadataResolver(metadataRoot);
            resolver.setIndexes(Collections.singleton(new RoleMetadataIndex()));
            resolver.setParserPool(Configuration.getParserPool());
            resolver.setFailFastInitialization(true);
            resolver.setRequireValidMetadata(true);
            resolver.setId(resolver.getClass().getCanonicalName());

            var entityRoleFilter = new EntityRoleFilter(List.of(IDPSSODescriptor.DEFAULT_ELEMENT_NAME));
            entityRoleFilter.initialize();

            resolver.setMetadataFilter(entityRoleFilter);
            resolver.initialize();
            return resolver;
        } catch (final FileNotFoundException e) {
            throw new TechnicalException("Error loading idp metadata", e);
        } catch (final ComponentInitializationException e) {
            throw new TechnicalException("Error initializing idp metadata resolver", e);
        } catch (final XMLParserException e) {
            throw new TechnicalException("Error parsing idp metadata", e);
        } catch (final IOException e) {
            throw new TechnicalException("Error getting idp metadata resource", e);
        }
    }

    /**
     * If no idpEntityId declared, select first EntityDescriptor entityId as our IDP.
     *
     * @return entity id of the idp
     */
    protected String determineIdentityProviderEntityId() {
        var idpEntityId = configuration.getIdentityProviderEntityId();
        if (idpEntityId == null) {
            var it = ((IterableMetadataSource) loaded).iterator();
            if (it.hasNext()) {
                var entityDescriptor = it.next();
                idpEntityId = entityDescriptor.getEntityID();
            }
        }

        if (idpEntityId == null) {
            throw new SAMLException("No idp entityId found");
        }
        return idpEntityId;
    }

    @Override
    public String getEntityId() {
        val md = getEntityDescriptorElement();
        if (md instanceof EntityDescriptor entity) {
            return entity.getEntityID();
        }
        throw new SAMLException("No idp entityId found");
    }

    @Override
    public String getMetadata() {
        val entity = getEntityDescriptorElement();
        if (entity != null) {
            return SAML2DOMMetadataResolver.serializeMetadata(entity);
        }
        throw new TechnicalException("Metadata cannot be retrieved because entity descriptor is null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final XMLObject getEntityDescriptorElement() {
        try {
            val resolver = resolve();
            var idpEntityId = determineIdentityProviderEntityId();
            return resolver.resolveSingle(new CriteriaSet(new EntityIdCriterion(idpEntityId)));
        } catch (final ResolverException e) {
            throw new SAMLException("Error initializing idpMetadataProvider", e);
        }
    }
}
