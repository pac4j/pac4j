package org.pac4j.core.keystore.generation;

import lombok.val;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.openssl.PEMParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pac4j.core.config.properties.KeystoreProperties;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.time.Period;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the files produced by {@link FileSystemKeystoreGenerator}.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class FileSystemKeystoreGeneratorTests {

    @Test
    void exportsStandardPemObjects(@TempDir final Path directory) throws Exception {
        val storeFile = directory.resolve("store.p12");
        val properties = new KeystoreProperties(storeFile.toString())
            .setKeystorePassword("test-store").setPrivateKeyPassword("test-key")
            .setKeyStoreType("PKCS12").setKeyStoreAlias("signing").setCertificatePrefix("signing")
            .setCertificateExpirationPeriod(Period.ofYears(1));
        new FileSystemKeystoreGenerator(properties).generate();

        val store = KeyStore.getInstance(storeFile.toFile(), "test-store".toCharArray());
        try (val certificateReader = new PEMParser(Files.newBufferedReader(directory.resolve("signing.pem")));
             val keyReader = new PEMParser(Files.newBufferedReader(directory.resolve("signing.key")))) {
            val certificate = assertInstanceOf(X509CertificateHolder.class, certificateReader.readObject());
            assertArrayEquals(store.getCertificate("signing").getEncoded(), certificate.getEncoded());
            val key = assertInstanceOf(PrivateKeyInfo.class, keyReader.readObject());
            assertTrue(MessageDigest.isEqual(store.getKey("signing", "test-key".toCharArray()).getEncoded(), key.getEncoded()));
        }
    }
}
