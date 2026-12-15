package org.pac4j.core.keystore.generation;

import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.bouncycastle.util.io.pem.PemObject;
import org.bouncycastle.util.io.pem.PemObjectGenerator;
import org.bouncycastle.util.io.pem.PemWriter;
import org.pac4j.core.config.properties.KeystoreProperties;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.core.util.FileHelper;
import org.pac4j.core.util.Pac4jConstants;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.regex.Pattern;

/**
 * This is {@link FileSystemKeystoreGenerator}.
 *
 * @author Jérôme LELEU
 * @since 6.4.0
 */
public class FileSystemKeystoreGenerator extends BaseKeystoreGenerator {

    private static final Pattern NORMALIZE_PATTERN = Pattern.compile("[^a-zA-Z0-9-_\\.]");

    /**
     * <p>Constructor for FileSystemKeystoreGenerator.</p>
     *
     * @param keystore a {@link KeystoreProperties} object
     */
    public FileSystemKeystoreGenerator(final KeystoreProperties keystore) {
        super(keystore);
    }

    /**
     * @param keystore the keystore settings
     * @param defaultAlias the alias to use when generating a key without a configured alias
     */
    public FileSystemKeystoreGenerator(final KeystoreProperties keystore, final String defaultAlias) {
        super(keystore, defaultAlias);
    }

    private void writePemToFile(final File file, final String type, final byte[] encoded) {
        if (file.exists()) {
            val res = file.delete();
            logger.debug("Deleted file [{}]:{}", file, res);
        }
        try (var pemWriter = new PemWriter(
            new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
            PemObjectGenerator pemObject = new PemObject(type, encoded);
            pemWriter.writeObject(pemObject);
        } catch (final Exception e) {
            logger.error(e.getMessage(), e);
        }
    }

    private void writePrivateKeyToFile(final File file, final PrivateKey privateKey) {
        val pem = new StringWriter();
        try (var pemWriter = new PemWriter(pem)) {
            pemWriter.writeObject(new PemObject("PRIVATE KEY", privateKey.getEncoded()));
            pemWriter.flush();
            Files.deleteIfExists(file.toPath());
            FileHelper.savePrivateFile(file.toPath(), pem.toString());
        } catch (final Exception e) {
            logger.error(e.getMessage(), e);
        }
    }

    private void writeBinaryCertificateToFile(final File file, final byte[] certificate) {
        if (file.exists()) {
            val res = file.delete();
            logger.debug("Deleted file [{}]:{}", file, res);
        }
        try (OutputStream fos = new FileOutputStream(file)) {
            fos.write(certificate);
            fos.flush();
        } catch (final Exception e) {
            logger.error(e.getMessage(), e);
        }
    }

    /** {@inheritDoc} */
    @Override
    public boolean shouldGenerate() {
        validate();
        val keystoreFile = keystore.getResource();
        return keystoreFile != null && !keystoreFile.exists() || super.shouldGenerate();
    }

    /** {@inheritDoc} */
    @Override
    public InputStream retrieve() throws Exception {
        validate();
        logger.debug("Retrieving keystore from {}", keystore.getResource());
        return keystore.getResource().getInputStream();
    }

    private void validate() {
        CommonHelper.assertNotNull("keystoreResource", keystore.getResource());
        CommonHelper.assertNotBlank("keystorePassword", keystore.getKeystorePassword());
        CommonHelper.assertNotBlank("certificatePrefix", keystore.getCertificatePrefix());
    }

    /** {@inheritDoc} */
    @Override
    protected void store(final KeyStore ks, final X509Certificate certificate,
                         final PrivateKey privateKey) throws Exception {
        validate();

        val keystoreFile = keystore.getResource().getFile();
        val parentFile = keystoreFile.getParentFile();
        if (parentFile != null && !parentFile.exists() && !parentFile.mkdirs()) {
            logger.warn("Could not construct the directory structure for keystore: {}", keystoreFile.getCanonicalPath());
        }
        val password = keystore.getKeystorePassword().toCharArray();
        val keystoreContent = new ByteArrayOutputStream();
        ks.store(keystoreContent, password);
        FileHelper.savePrivateFile(keystoreFile.getCanonicalFile().toPath(), keystoreContent.toByteArray());

        val signingCertEncoded = getSigningBase64CertificatePath();
        writePemToFile(signingCertEncoded, "CERTIFICATE", certificate.getEncoded());

        val signingCertBinary = getSigningBinaryCertificatePath();
        writeBinaryCertificateToFile(signingCertBinary, certificate.getEncoded());

        val signingKeyEncoded = getSigningKeyFile();
        writePrivateKeyToFile(signingKeyEncoded, privateKey);
    }

    /**
     * Sanitize String to use it as fileName for Signing Certificate Names
     */
    private String getNormalizedCertificateName() {
        val certName = new StringBuilder(keystore.getCertificatePrefix());
        if (StringUtils.isNotBlank(keystore.getCertificateNameToAppend())) {
            certName.append('-');
            certName.append(NORMALIZE_PATTERN.matcher(keystore.getCertificateNameToAppend())
                .replaceAll(Pac4jConstants.EMPTY_STRING));
        }
        return certName.toString();
    }

    private File getSigningBinaryCertificatePath() throws IOException {
        return new File(keystore.getResource().getFile().getParentFile(), getNormalizedCertificateName() + ".crt");
    }

    private File getSigningBase64CertificatePath() throws IOException {
        return new File(keystore.getResource().getFile().getParentFile(), getNormalizedCertificateName() + ".pem");
    }

    private File getSigningKeyFile() throws IOException {
        return new File(keystore.getResource().getFile().getParentFile(), getNormalizedCertificateName() + ".key");
    }
}
