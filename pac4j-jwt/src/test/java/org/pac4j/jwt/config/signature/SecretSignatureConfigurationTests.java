package org.pac4j.jwt.config.signature;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.util.Base64;
import com.nimbusds.jwt.JWTClaimsSet;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.util.JwkHelper;
import org.pac4j.test.util.TestsHelper;
import org.pac4j.test.util.TestsConstants;

import java.io.UnsupportedEncodingException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests {@link SecretSignatureConfiguration}.
 *
 * @author Jerome Leleu
 * @since 1.9.2
 */
public final class SecretSignatureConfigurationTests implements TestsConstants {

    @Test
    public void testMissingSecret() {
        val config = new SecretSignatureConfiguration();
        TestsHelper.expectException(config::init, TechnicalException.class, "secret cannot be null");
    }

    @Test
    public void testUnsetAndClearedSecret() {
        val config = new SecretSignatureConfiguration();
        assertNull(config.getSecret());
        config.setSecret(MAC_SECRET);
        assertEquals(MAC_SECRET, config.getSecret());
        config.setSecret(null);
        assertNull(config.getSecret());
        TestsHelper.expectException(config::init, TechnicalException.class, "secret cannot be null");
    }

    @Test
    public void testClearSecretWhileReading() throws Exception {
        val config = new SecretSignatureConfiguration(VALUE);
        val start = new CountDownLatch(1);
        try (val executor = Executors.newSingleThreadExecutor()) {
            val writer = executor.submit(() -> {
                start.countDown();
                for (int i = 0; i < 100_000; i++) {
                    config.setSecret(VALUE);
                    config.setSecret(null);
                }
            });
            start.await();
            for (int i = 0; i < 100_000; i++) {
                val value = config.getSecret();
                assertTrue(value == null || VALUE.equals(value));
            }
            writer.get();
        }
        assertNull(config.getSecret());
    }

    @Test
    public void testClearAndRestoreSecretAfterInitialization() throws JOSEException {
        val config = new SecretSignatureConfiguration(MAC_SECRET);
        val claims = new JWTClaimsSet.Builder().subject(VALUE).build();
        val signedJwt = config.sign(claims);
        assertTrue(config.verify(signedJwt));

        config.setSecret(null);
        assertAll(
            () -> TestsHelper.expectException(() -> config.sign(claims), TechnicalException.class, "secret cannot be null"),
            () -> TestsHelper.expectException(() -> config.verify(signedJwt), TechnicalException.class, "secret cannot be null")
        );

        config.setSecret(MAC_SECRET);
        assertTrue(config.verify(config.sign(claims)));
    }

    @Test
    public void testTextConstructorsValidateMissingSecretAtInitialization() {
        val defaultConfig = new SecretSignatureConfiguration((String) null);
        val configured = new SecretSignatureConfiguration((String) null, JWSAlgorithm.HS512);
        assertEquals(JWSAlgorithm.HS256, defaultConfig.getAlgorithm());
        assertEquals(JWSAlgorithm.HS512, configured.getAlgorithm());
        TestsHelper.expectException(defaultConfig::init, TechnicalException.class, "secret cannot be null");
        TestsHelper.expectException(configured::init, TechnicalException.class, "secret cannot be null");
    }

    @Test
    public void testMissingAlgorithm() {
        val config = new SecretSignatureConfiguration(MAC_SECRET, null);
        TestsHelper.expectException(config::init, TechnicalException.class, "algorithm cannot be null");
    }

    @Test
    public void testBadAlgorithm() {
        val config = new SecretSignatureConfiguration(MAC_SECRET, JWSAlgorithm.ES256);
        TestsHelper.expectException(config::init, TechnicalException.class,
            "Only the HS256, HS384 and HS512 algorithms are supported for HMac signature");
    }

    @Test
    public void buildFromJwk() throws UnsupportedEncodingException {
        val json = new OctetSequenceKey.Builder(MAC_SECRET.getBytes("UTF-8")).build().toJSONString();
        JwkHelper.buildSecretFromJwk(json);
    }

    @Test
    public void testSignVerify() throws JOSEException {
        SignatureConfiguration config = new SecretSignatureConfiguration(MAC_SECRET);
        val claims = new JWTClaimsSet.Builder().subject(VALUE).build();
        val signedJwt = config.sign(claims);
        assertTrue(config.verify(signedJwt));
    }

    @Test
    public void testGetSecretInitializedWithByteArray(){
        var rndBytes = new byte[32];
        new SecureRandom().nextBytes(rndBytes);
        var secret = new String(rndBytes,UTF_8);
        assertEquals(new SecretSignatureConfiguration(rndBytes).getSecret(),secret);
    }

    @Test
    public void testSecretBase64(){
        var rndBytes = new byte[32];
        new SecureRandom().nextBytes(rndBytes);
        var secretSignatureConfiguration = new SecretSignatureConfiguration();
        var base64Secret = Base64.encode(rndBytes).toString();
        secretSignatureConfiguration.setSecretBase64(base64Secret);
        assertEquals(base64Secret,secretSignatureConfiguration.getSecretBase64());
    }

    @Test
    public void testSecretBytes(){
        var rndBytes = new byte[32];
        new SecureRandom().nextBytes(rndBytes);
        var secretSignatureConfiguration = new SecretSignatureConfiguration();
        var base64Secret = Base64.encode(rndBytes).toString();
        secretSignatureConfiguration.setSecretBytes(rndBytes);
        assertEquals(base64Secret,secretSignatureConfiguration.getSecretBase64());
        assertTrue(Arrays.equals(secretSignatureConfiguration.getSecretBytes(),rndBytes));
    }

    @Test
    public void testSignVerifyBase64() throws JOSEException {
        var config = new SecretSignatureConfiguration();
        config.setSecretBase64(BASE64_512_BIT_SIG_SECRET);
        val claims = new JWTClaimsSet.Builder().subject(VALUE).build();
        val signedJwt = config.sign(claims);
        assertTrue(config.verify(signedJwt));
    }

}
