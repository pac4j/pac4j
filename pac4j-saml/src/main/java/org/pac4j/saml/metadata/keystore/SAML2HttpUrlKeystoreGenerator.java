package org.pac4j.saml.metadata.keystore;

import lombok.val;
import org.apache.commons.io.IOUtils;
import org.apache.hc.client5.http.HttpResponseException;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpStatus;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.pac4j.core.keystore.generation.BaseKeystoreGenerator;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.exceptions.SAMLException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.Base64;

/**
 * This is {@link SAML2HttpUrlKeystoreGenerator}.
 *
 * @author Misagh Moayyed
 * @since 4.0.1
 */
public class SAML2HttpUrlKeystoreGenerator extends BaseKeystoreGenerator {

    protected final SAML2Configuration saml2Configuration;

    /**
     * <p>Constructor for SAML2HttpUrlKeystoreGenerator.</p>
     *
     * @param configuration a {@link SAML2Configuration} object
     */
    public SAML2HttpUrlKeystoreGenerator(final SAML2Configuration configuration) {
        super(configuration.getKeystore());
        this.saml2Configuration = configuration;
    }

    @Override
    public boolean shouldGenerate() {
        return saml2Configuration.getKeystore().isForceKeystoreGeneration();
    }

    @Override
    public void generate() {
        try {
            validate();
            generate(saml2Configuration.getKeystore());
        } catch (final Exception e) {
            throw new SAMLException("Could not create keystore", e);
        }
    }

    /** {@inheritDoc} */
    @Override
    public InputStream retrieve() throws Exception {
        validate();

        val url = saml2Configuration.getKeystore().getResource().getURL().toExternalForm();
        logger.debug("Loading keystore from {}", url);
        ClassicHttpRequest httpGet = new HttpGet(url);
        httpGet.addHeader("Accept", ContentType.TEXT_PLAIN.getMimeType());
        httpGet.addHeader("Content-Type", ContentType.TEXT_PLAIN.getMimeType());
        return saml2Configuration.getHttpClient().execute(httpGet, response -> {
            if (response != null && response.getCode() == HttpStatus.SC_OK) {
                val results = IOUtils.toString(response.getEntity().getContent(), StandardCharsets.UTF_8);
                val bytes = Base64.getDecoder().decode(results);
                logger.info("Successfully retrieved keystore from {}", url);
                return new ByteArrayInputStream(bytes);
            }
            throw new SAMLException("Unable to retrieve keystore from " + url);
        });
    }

    /** {@inheritDoc} */
    @Override
    protected void store(final KeyStore ks, final X509Certificate certificate,
                         final PrivateKey privateKey) throws Exception {
        val keystore = saml2Configuration.getKeystore();
        validate();

        val out = new ByteArrayOutputStream();
        val password = keystore.getKeystorePassword().toCharArray();
        ks.store(out, password);
        val content = Base64.getEncoder().encodeToString(out.toByteArray());

        val url = keystore.getResource().getURL().toExternalForm();
        val httpPost = new HttpPost(url);
        httpPost.addHeader("Accept", ContentType.TEXT_PLAIN.getMimeType());
        httpPost.addHeader("Content-Type", ContentType.TEXT_PLAIN.getMimeType());
        httpPost.setEntity(new StringEntity(content, ContentType.TEXT_PLAIN));
        logger.debug("Submitting keystore to {}", url);

        val response = saml2Configuration.getHttpClient().execute(httpPost);
        try {
            if (response == null) {
                throw new SAMLException("No response when storing keystore at " + url);
            }
            val code = response.getCode();
            if (code == HttpStatus.SC_METHOD_NOT_ALLOWED || code == HttpStatus.SC_NOT_IMPLEMENTED) {
                logger.info("Storing keystore is not supported by {}", url);
            } else if (code == HttpStatus.SC_NOT_MODIFIED) {
                logger.info("Keystore was not modified/updated: {}", url);
            } else if (code >= HttpStatus.SC_SUCCESS && code < HttpStatus.SC_REDIRECTION) {
                logger.info("Successfully submitted keystore to {}", url);
            } else {
                throw new HttpResponseException(code, "Unable to store keystore at " + url);
            }
        } finally {
            if (response instanceof Closeable closeable) {
                closeable.close();
            }
        }
    }

    private void validate() {
        val keystore = saml2Configuration.getKeystore();
        CommonHelper.assertNotNull("keystoreResource", keystore.getResource());
        CommonHelper.assertNotBlank("keystorePassword", keystore.getKeystorePassword());
        CommonHelper.assertNotBlank("privateKeyPassword", keystore.getPrivateKeyPassword());
    }
}
