package org.pac4j.jwt;

import com.fasterxml.jackson.databind.ObjectMapper;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.nimbusds.jose.EncryptionMethod;
import com.nimbusds.jose.JWEAlgorithm;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.JWTParser;
import com.nimbusds.jwt.PlainJWT;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.credentials.authenticator.Authenticator;
import org.pac4j.core.exception.CredentialsException;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.profile.Color;
import org.pac4j.core.profile.CommonProfile;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.profile.jwt.JwtClaims;
import org.pac4j.test.util.TestsHelper;
import org.pac4j.core.util.generator.StaticValueGenerator;
import org.pac4j.core.util.serializer.JsonSerializer;
import org.pac4j.jwt.config.encryption.ECEncryptionConfiguration;
import org.pac4j.jwt.config.encryption.EncryptionConfiguration;
import org.pac4j.jwt.config.encryption.RSAEncryptionConfiguration;
import org.pac4j.jwt.config.encryption.SecretEncryptionConfiguration;
import org.pac4j.jwt.config.signature.ECSignatureConfiguration;
import org.pac4j.jwt.config.signature.SecretSignatureConfiguration;
import org.pac4j.jwt.config.signature.SignatureConfiguration;
import org.pac4j.jwt.credentials.authenticator.JwtAuthenticator;
import org.pac4j.jwt.profile.JwtGenerator;
import org.pac4j.jwt.profile.JwtProfile;
import org.pac4j.oauth.profile.facebook.FacebookProfile;
import org.pac4j.oauth.profile.facebook.FacebookProfileDefinition;
import org.pac4j.oauth.profile.twitter.TwitterProfile;
import org.pac4j.oauth.profile.twitter.TwitterProfileDefinition;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.util.TestsConstants;
import org.slf4j.LoggerFactory;

import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.text.ParseException;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This class tests the {@link JwtGenerator} and {@link JwtAuthenticator}.
 *
 * @author Jerome Leleu
 * @since 1.8.0
 */
public final class JwtTests implements TestsConstants {

    private static final String KEY2 = "02ez4f7dsq==drrdz54z---++-6ef78=";

    private static final Collection<String> ROLES = new HashSet<>(Arrays.asList(new String[]{"role1", "role2"}));

    @Test
    public void quotesTheRealmInTheBearerChallenge() {
        val authenticator = new JwtAuthenticator().setRealmName("Team \"North\"\\Projects");
        val context = MockWebContext.create();
        val token = new JwtGenerator().generate(Map.of(JwtClaims.SUBJECT, ID));

        authenticator.validate(new CallContext(context, null), new TokenCredentials(token));

        assertEquals("Bearer realm=\"Team \\\"North\\\"\\\\Projects\"",
            context.getResponseHeader(HttpConstants.AUTHENTICATE_HEADER).orElseThrow());
    }

    @Test
    public void testAppendToConfigurationsProvidedAsLists() {
        val signature = new SecretSignatureConfiguration(MAC_SECRET);
        val encryption = new SecretEncryptionConfiguration(MAC_SECRET);
        val signatures = List.<SignatureConfiguration>of(signature);
        val encryptions = List.<EncryptionConfiguration>of(encryption);
        val fromSetter = new JwtAuthenticator();
        fromSetter.setSignatureConfigurations(signatures);
        fromSetter.setEncryptionConfigurations(encryptions);
        val fromSignatureList = new JwtAuthenticator(signatures);
        fromSignatureList.setEncryptionConfigurations(encryptions);

        val nextSignature = new SecretSignatureConfiguration(MAC_SECRET);
        val nextEncryption = new SecretEncryptionConfiguration(MAC_SECRET);
        for (val authenticator : List.of(fromSetter, fromSignatureList, new JwtAuthenticator(signatures, encryptions))) {
            authenticator.addSignatureConfiguration(nextSignature);
            authenticator.addEncryptionConfiguration(nextEncryption);
            assertEquals(List.of(signature, nextSignature), authenticator.getSignatureConfigurations());
            assertEquals(List.of(encryption, nextEncryption), authenticator.getEncryptionConfigurations());
        }
    }

    @Test
    public void testOptionalAuthenticatorExpirationLimit() {
        val authenticator = new JwtAuthenticator();
        assertNull(authenticator.getExpirationTime());
        val limit = tomorrow();
        val expected = new Date(limit.getTime());
        authenticator.setExpirationTime(limit);
        limit.setTime(0);
        authenticator.getExpirationTime().setTime(0);
        assertEquals(expected, authenticator.getExpirationTime());
        authenticator.setExpirationTime(null);
        assertNull(authenticator.getExpirationTime());
    }

    @Test
    public void testExpiredTokenHasNoClaims() {
        val signature = new SecretSignatureConfiguration(MAC_SECRET);
        val token = new JwtGenerator(signature).generate(Map.of(JwtClaims.SUBJECT, ID, JwtClaims.EXPIRATION_TIME, yesterday()));
        assertNull(new JwtAuthenticator(signature).validateTokenAndGetClaims(token));
    }

    @Test
    public void testOptionalGeneratorExpiration() {
        val generator = new JwtGenerator();
        assertNull(generator.getExpirationTime());
        val expiration = tomorrow();
        val expected = new Date(expiration.getTime());
        generator.setExpirationTime(expiration);
        expiration.setTime(0);
        generator.getExpirationTime().setTime(0);
        assertEquals(expected, generator.getExpirationTime());
        generator.setExpirationTime(null);
        assertNull(generator.getExpirationTime());
    }

    @Test
    public void testConfiguredExpirationOverridesProfileAttribute() throws ParseException {
        val generator = new JwtGenerator();
        val attribute = new Date(1_900_000_000_000L);
        val configured = new Date(1_900_000_100_000L);
        val profile = createProfile();
        profile.addAttribute(JwtClaims.EXPIRATION_TIME, attribute);
        assertEquals(attribute, JWTParser.parse(generator.generate(profile)).getJWTClaimsSet().getExpirationTime());

        generator.setExpirationTime(configured);
        assertEquals(configured, JWTParser.parse(generator.generate(profile)).getJWTClaimsSet().getExpirationTime());
        assertEquals(attribute, profile.getAttribute(JwtClaims.EXPIRATION_TIME));
    }

    @Test
    public void testGenerateFromRestoredJwtProfileDates() throws ParseException {
        val profile = new JwtProfile();
        profile.setId(ID);
        val issuedAt = new Date(1_900_000_000_000L);
        val notBefore = new Date(1_900_000_010_000L);
        val expiration = new Date(1_900_000_100_000L);
        profile.addAttribute(JwtClaims.ISSUED_AT, issuedAt);
        profile.addAttribute(JwtClaims.NOT_BEFORE, notBefore);
        profile.addAttribute(JwtClaims.EXPIRATION_TIME, expiration);
        val serializer = new JsonSerializer(JwtProfile.class);
        val restored = (JwtProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
        val generator = new JwtGenerator();
        val claims = JWTParser.parse(generator.generate(restored)).getJWTClaimsSet();

        assertAll(
            () -> assertEquals(issuedAt, claims.getIssueTime()),
            () -> assertEquals(notBefore, claims.getNotBeforeTime()),
            () -> assertEquals(expiration, claims.getExpirationTime()));
        val numericClaims = Map.<String, Object>of(JwtClaims.EXPIRATION_TIME, expiration.getTime() / 1000);
        assertEquals(expiration, JWTParser.parse(generator.generate(numericClaims)).getJWTClaimsSet().getExpirationTime());
    }

    @Test
    public void testJwtProfileJsonRoundTrip() throws Exception {
        val profile = new JwtProfile();
        profile.setId(ID);
        profile.addAttribute(JwtClaims.JWT_ID, VALUE);
        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(profile);
        assertEquals(VALUE, mapper.readTree(json).get("jwtId").textValue());
        val restored = mapper.readValue(json, JwtProfile.class);
        assertEquals(ID, restored.getSubject());
        assertEquals(VALUE, restored.getJwtId());
    }

    @Test
    public void testGenericJwt() {
        val token = """
            eyJjdHkiOiJKV1QiLCJlbmMiOiJBMjU2R0NNIiwiYWxnIjoiZGlyIn0..NTvhJXwZ_sN4zYBK.exyLJWkOclCVcffz58CE-
            3XWWV24aYyGWR5HVrfm4HLQi1xgmwglLlEIiFlOSTOSZ_LeAwl2Z3VFh-5EidocjwGkAPGQA_4_KCLbK8Im7M25ZZvDzCJ1kKN1JrDIIrBWCcuI4Mbw0O
            _YGb8TfIECPkpeG7wEgBG30sb1kH-F_vg9yjYfB4MiJCSFmY7cRqN9-9O23tz3wYv3b-eJh5ACr2CGSVNj2KcMsOMJ6bbALgz6pzQTIWk_
            fhcE9QSfaSY7RuZ8cRTV-UTjYgZk1gbd1LskgchS.ijMQmfPlObJv7oaPG8LCEg""";
        val credentials = new TokenCredentials(token);
        Authenticator authenticator = new JwtAuthenticator(new SecretSignatureConfiguration(MAC_SECRET),
            new SecretEncryptionConfiguration(MAC_SECRET));
        authenticator.validate(null, credentials);
        assertNotNull(credentials.getUserProfile());
    }

    @Test
    public void testNestedClaimsJwt() {
        val generator = new JwtGenerator(new SecretSignatureConfiguration(MAC_SECRET));
        Map<String, Object> claimsMap = new HashMap<>();
        claimsMap.put("userData", Map.of("id", "123345", "name", "pac4j"));
        claimsMap.put("iss", "https://pac4j.org");
        claimsMap.put("jti", "JTI");
        claimsMap.put("iat", new Date().getTime());
        claimsMap.put("exp", new Date().getTime() + 10_000);
        claimsMap.put("sub", "pac4j");

        var token = generator.generate(claimsMap);
        val credentials = new TokenCredentials(token);
        Authenticator authenticator = new JwtAuthenticator(new SecretSignatureConfiguration(MAC_SECRET));
        authenticator.validate(null, credentials);
        assertNotNull(credentials.getUserProfile());
        assertTrue(credentials.getUserProfile().containsAttribute("id"));
        assertTrue(credentials.getUserProfile().containsAttribute("name"));
        assertTrue(credentials.getUserProfile().containsAttribute("userData"));
    }

    @Test
    public void testGenerateAuthenticateSub() {
        val generator = new JwtGenerator(new SecretSignatureConfiguration(MAC_SECRET));
        val profile = createProfile();
        profile.addAttribute(JwtClaims.SUBJECT, VALUE);
        val token = generator.generate(profile);
        profile.removeAttribute("sub");
        assertToken(profile, token, new JwtAuthenticator(new SecretSignatureConfiguration(MAC_SECRET)));
    }

    @Test
    public void testTypedAndFullProfileSubjects() throws ParseException {
        val signature = new SecretSignatureConfiguration(MAC_SECRET);
        val generator = new JwtGenerator(signature);
        val authenticator = new JwtAuthenticator(signature);
        val profile = createProfile();
        profile.setClientName("Facebook");
        profile.setId("42|user#1");

        val token = generator.generate(profile);
        assertEquals(profile.getTypedId(), JWTParser.parse(token).getJWTClaimsSet().getSubject());
        val fullIdToken = generator.generate(Map.of(JwtClaims.SUBJECT, profile.getFullId()));
        for (val jwt : List.of(token, fullIdToken)) {
            val restored = authenticator.validateToken(jwt);
            assertInstanceOf(FacebookProfile.class, restored);
            assertEquals(profile.getId(), restored.getId());
        }
    }

    @Test
    public void testPlainJwtWithSignatureConfigurations() {
        assertThrows(CredentialsException.class, () -> {
            val generator = new JwtGenerator();
            val profile = createProfile();
            val token = generator.generate(profile);
            assertToken(profile, token, new JwtAuthenticator(new SecretSignatureConfiguration(MAC_SECRET)));
        });
    }

    @Test
    public void testEncryptedJwtWithoutInnerSignatureMustBeRejectedWhenSignatureConfigurationsDefined() throws NoSuchAlgorithmException {
        val keyGen = KeyPairGenerator.getInstance("RSA");
        keyGen.initialize(2048);
        val keyPair = keyGen.generateKeyPair();

        val encryptionConfiguration = new RSAEncryptionConfiguration(keyPair, JWEAlgorithm.RSA_OAEP, EncryptionMethod.A128GCM);

        val claimsSet = new JWTClaimsSet.Builder()
            .subject("admin")
            .claim(JwtGenerator.INTERNAL_ROLES, List.of("ADMIN"))
            .build();
        val token = encryptionConfiguration.encrypt(new PlainJWT(claimsSet));

        val authenticator = new JwtAuthenticator();
        authenticator.addEncryptionConfiguration(encryptionConfiguration);
        authenticator.addSignatureConfiguration(new SecretSignatureConfiguration("this-should-not-matter"));

        val credentials = new TokenCredentials(token);
        assertThrows(CredentialsException.class, () -> authenticator.validate(null, credentials));
    }

    @Test
    public void testPlainJwtWithoutSignatureConfigurations() {
        val generator = new JwtGenerator();
        val profile = createProfile();
        val token = generator.generate(profile);
        assertToken(profile, token, new JwtAuthenticator());
    }

    @Test
    public void testAsymmetricEncryptionOnlyConfigurationRejected() {
        val configurations = List.of(
            List.<EncryptionConfiguration>of(new RSAEncryptionConfiguration()),
            List.<EncryptionConfiguration>of(new ECEncryptionConfiguration()),
            List.<EncryptionConfiguration>of(new RSAEncryptionConfiguration(), new ECEncryptionConfiguration()));
        for (val encryptionConfigurations : configurations) {
            for (val encryptionRequired : List.of(false, true)) {
                val authenticator = new JwtAuthenticator(List.of(), encryptionConfigurations);
                authenticator.setEncryptionRequired(encryptionRequired);
                val exception = assertThrows(TechnicalException.class, authenticator::init);
                assertEquals("A signature configuration is required when only asymmetric encryption configurations"
                    + " (RSA/EC) are defined", exception.getMessage());
                assertFalse(authenticator.isInitialized());
            }
        }
    }

    @Test
    public void testJwtForgedWithPublicKeyRejectedOnRepeatedValidation() throws NoSuchAlgorithmException {
        for (val encryptionConfiguration : buildAsymmetricEncryptionConfigurations()) {
            final EncryptionConfiguration publicConfiguration;
            if (encryptionConfiguration instanceof RSAEncryptionConfiguration rsaConfiguration) {
                val configuration = new RSAEncryptionConfiguration();
                configuration.setPublicKey(rsaConfiguration.getPublicKey());
                configuration.setAlgorithm(JWEAlgorithm.RSA_OAEP_256);
                configuration.setMethod(EncryptionMethod.A128GCM);
                publicConfiguration = configuration;
            } else {
                val configuration = new ECEncryptionConfiguration();
                configuration.setPublicKey(((ECEncryptionConfiguration) encryptionConfiguration).getPublicKey());
                configuration.setAlgorithm(JWEAlgorithm.ECDH_ES_A128KW);
                configuration.setMethod(EncryptionMethod.A128GCM);
                publicConfiguration = configuration;
            }
            val token = publicConfiguration.encrypt(new PlainJWT(new JWTClaimsSet.Builder().subject("admin").build()));
            val authenticator = new JwtAuthenticator(List.of(), List.of(encryptionConfiguration));
            authenticator.setMinTimeIntervalBetweenAttemptsInMilliseconds(Long.MAX_VALUE);
            for (var attempt = 0; attempt < 3; attempt++) {
                val credentials = new TokenCredentials(token);
                assertThrows(TechnicalException.class, () -> authenticator.validate(null, credentials));
                assertNull(credentials.getUserProfile());
            }
        }
    }

    @Test
    public void testSignedAndAsymmetricallyEncryptedJwtAccepted() throws NoSuchAlgorithmException {
        val signatureConfiguration = new SecretSignatureConfiguration(MAC_SECRET);
        val profile = createProfile();
        for (val encryptionConfiguration : buildAsymmetricEncryptionConfigurations()) {
            val token = new JwtGenerator(signatureConfiguration, encryptionConfiguration).generate(profile);
            val authenticator = new JwtAuthenticator(signatureConfiguration, encryptionConfiguration);
            authenticator.setEncryptionRequired(true);
            assertToken(profile, token, authenticator);
        }
    }

    @Test
    public void testMixedEncryptionConfigurationsWithoutSignatureAccepted() {
        val secretConfiguration = new SecretEncryptionConfiguration(MAC_SECRET);
        val profile = createProfile();
        val token = new JwtGenerator(null, secretConfiguration).generate(profile);
        val authenticator = new JwtAuthenticator(List.of(), List.of(new RSAEncryptionConfiguration(),
            new ECEncryptionConfiguration(), secretConfiguration));
        authenticator.setEncryptionRequired(true);
        assertToken(profile, token, authenticator);
    }

    @Test
    public void testJwtForgedWithPublicKeyRejectedEvenWithMixedEncryptionConfigurations() throws NoSuchAlgorithmException {
        val secretConfiguration = new SecretEncryptionConfiguration(MAC_SECRET);
        for (val encryptionConfiguration : buildAsymmetricEncryptionConfigurations()) {
            final EncryptionConfiguration publicConfiguration;
            if (encryptionConfiguration instanceof RSAEncryptionConfiguration rsaConfiguration) {
                val configuration = new RSAEncryptionConfiguration();
                configuration.setPublicKey(rsaConfiguration.getPublicKey());
                configuration.setAlgorithm(JWEAlgorithm.RSA_OAEP_256);
                configuration.setMethod(EncryptionMethod.A128GCM);
                publicConfiguration = configuration;
            } else {
                val configuration = new ECEncryptionConfiguration();
                configuration.setPublicKey(((ECEncryptionConfiguration) encryptionConfiguration).getPublicKey());
                configuration.setAlgorithm(JWEAlgorithm.ECDH_ES_A128KW);
                configuration.setMethod(EncryptionMethod.A128GCM);
                publicConfiguration = configuration;
            }
            // Attacker only ever touches the public key, forging an arbitrary subject.
            val forgedToken = publicConfiguration.encrypt(
                new PlainJWT(new JWTClaimsSet.Builder().subject("admin").build()));
            // The authenticator also accepts a legitimate symmetric encryption configuration and no
            // signature configuration -- the same setup testMixedEncryptionConfigurationsWithoutSignatureAccepted
            // exercises with a genuinely secret-encrypted token. Here the forged token is encrypted with the
            // asymmetric configuration instead, and must still be rejected even though other, symmetric
            // configurations are also present.
            val authenticator = new JwtAuthenticator(List.of(),
                List.of(encryptionConfiguration, secretConfiguration));
            val credentials = new TokenCredentials(forgedToken);
            val e = assertThrows(CredentialsException.class, () -> authenticator.validate(null, credentials));
            assertEquals("A JWT decrypted using an asymmetric (RSA/EC) encryption configuration "
                + "cannot be accepted without a signature configuration", e.getMessage());
            assertNull(credentials.getUserProfile());
        }
    }

    @Test
    public void testAsymmetricEncryptionOnlyConfigurationRejectedAfterInitialization() {
        val authenticator = new JwtAuthenticator();
        authenticator.init();
        authenticator.addEncryptionConfiguration(new RSAEncryptionConfiguration());
        val credentials = new TokenCredentials(new JwtGenerator().generate(createProfile()));
        assertThrows(TechnicalException.class, () -> authenticator.validate(null, credentials));
        assertNull(credentials.getUserProfile());
    }

    private List<EncryptionConfiguration> buildAsymmetricEncryptionConfigurations() throws NoSuchAlgorithmException {
        val rsaKeyGen = KeyPairGenerator.getInstance("RSA");
        rsaKeyGen.initialize(2048);
        val ecKeyGen = KeyPairGenerator.getInstance("EC");
        ecKeyGen.initialize(256);
        return List.of(
            new RSAEncryptionConfiguration(rsaKeyGen.generateKeyPair(), JWEAlgorithm.RSA_OAEP_256, EncryptionMethod.A128GCM),
            new ECEncryptionConfiguration(ecKeyGen.generateKeyPair(), JWEAlgorithm.ECDH_ES_A128KW, EncryptionMethod.A128GCM));
    }

    @Test
    public void testTwitterProfileJwt() {
        val generator = new JwtGenerator();
        UserProfile profile = new TwitterProfile();
        profile.addAttribute(TwitterProfileDefinition.PROFILE_LINK_COLOR, new Color(1, 2, 3));
        val token = generator.generate(profile);
        assertNotNull(token);
    }

    @ParameterizedTest
    @CsvSource({
        "exp, -3600, The JWT is expired",
        "exp, 7200, The JWT expiration exceeds the configured limit",
        "nbf, 3600, The JWT is not yet valid"
    })
    public void testValidateRejectsInvalidTokenDates(final String claim, final int secondsFromNow, final String reason) {
        val signature = new SecretSignatureConfiguration(MAC_SECRET);
        val token = new JwtGenerator(signature).generate(Map.of(JwtClaims.SUBJECT, ID, claim, inSeconds(secondsFromNow)));
        val authenticator = new JwtAuthenticator(signature);
        authenticator.setExpirationTime(inSeconds(3600));
        val credentials = new TokenCredentials(token);

        val error = assertThrows(CredentialsException.class, () -> authenticator.validate(null, credentials));
        assertEquals(reason, error.getMessage());
    }

    @Test
    public void testPlainJwtNotExpired() {
        val generator = new JwtGenerator();
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaims.SUBJECT, ID);
        claims.put(JwtClaims.EXPIRATION_TIME, tomorrow());
        val token = generator.generate(claims);
        var authenticator = new JwtAuthenticator();
        assertNotNull(authenticator.validateToken(token));
    }

    @Test
    public void testPlainJwtExpired() {
        val generator = new JwtGenerator();
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaims.SUBJECT, ID);
        claims.put(JwtClaims.EXPIRATION_TIME, yesterday());
        val token = generator.generate(claims);
        var authenticator = new JwtAuthenticator();
        assertNull(authenticator.validateToken(token));
    }

    @Test
    public void testPlainJwtExpired2() {
        val generator = new JwtGenerator();
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaims.SUBJECT, ID);
        generator.setExpirationTime(yesterday());
        val token = generator.generate(claims);
        var authenticator = new JwtAuthenticator();
        assertNull(authenticator.validateToken(token));
    }

    @Test
    public void testPlainJwtExpiredByAuthenticator() {
        val generator = new JwtGenerator();
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaims.SUBJECT, ID);
        claims.put(JwtClaims.EXPIRATION_TIME, tomorrow());
        val token = generator.generate(claims);
        var authenticator = new JwtAuthenticator();
        val expDate = new Date();
        expDate.setHours(-1);
        authenticator.setExpirationTime(expDate);
        assertNull(authenticator.validateToken(token));
    }

    @Test
    public void testSignedJwtNotYetValid() {
        val signatureConfiguration = new SecretSignatureConfiguration(MAC_SECRET);
        val generator = new JwtGenerator(signatureConfiguration);
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaims.SUBJECT, ID);
        claims.put(JwtClaims.NOT_BEFORE, tomorrow());
        val token = generator.generate(claims);
        val authenticator = new JwtAuthenticator(signatureConfiguration);
        assertNull(authenticator.validateToken(token));
    }

    @Test
    public void testSignedJwtAlreadyValid() {
        val signatureConfiguration = new SecretSignatureConfiguration(MAC_SECRET);
        val generator = new JwtGenerator(signatureConfiguration);
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaims.SUBJECT, ID);
        claims.put(JwtClaims.NOT_BEFORE, yesterday());
        val token = generator.generate(claims);
        val authenticator = new JwtAuthenticator(signatureConfiguration);
        assertNotNull(authenticator.validateToken(token));
    }

    @Test
    public void testSignedJwtNotYetValidWithinSkew() {
        val signatureConfiguration = new SecretSignatureConfiguration(MAC_SECRET);
        val generator = new JwtGenerator(signatureConfiguration);
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaims.SUBJECT, ID);
        claims.put(JwtClaims.NOT_BEFORE, inSeconds(30));
        val token = generator.generate(claims);
        val authenticator = new JwtAuthenticator(signatureConfiguration);
        assertNotNull(authenticator.validateToken(token));
        authenticator.setClockSkewSeconds(0);
        assertNull(authenticator.validateToken(token));
    }

    @Test
    public void testPlainJwtExpiredWithinSkew() {
        val generator = new JwtGenerator();
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaims.SUBJECT, ID);
        claims.put(JwtClaims.EXPIRATION_TIME, inSeconds(-30));
        val token = generator.generate(claims);
        var authenticator = new JwtAuthenticator();
        assertNotNull(authenticator.validateToken(token));
        authenticator.setClockSkewSeconds(0);
        assertNull(authenticator.validateToken(token));
    }

    @Test
    public void testPlainJwtNoSubject() {
        val generator = new JwtGenerator();
        val token = generator.generate(new HashMap<>());
        var authenticator = new JwtAuthenticator();
        TestsHelper.expectException(() -> authenticator.validateToken(token), TechnicalException.class,
            "The JWT must contain a subject or an id must be generated via the identifierGenerator");
    }

    @Test
    public void testPlainJwtNoSubjectButIdentifierGenerator() {
        val generator = new JwtGenerator();
        val token = generator.generate(new HashMap<>());
        var authenticator = new JwtAuthenticator();
        authenticator.setIdentifierGenerator(new StaticValueGenerator(VALUE));
        val profile = authenticator.validateToken(token);
        assertEquals(VALUE, profile.getId());
    }

    @Test
    public void testPemJwt() throws NoSuchAlgorithmException {
        val profile = createProfile();
        val signatureConfiguration = buildECSignatureConfiguration();
        val generator = new JwtGenerator(signatureConfiguration);
        val token = generator.generate(profile);
        val authenticator = new JwtAuthenticator();
        authenticator.addSignatureConfiguration(signatureConfiguration);
        assertToken(profile, token, authenticator);
    }

    @Test
    public void testGenerateAuthenticate() {
        val generator = new JwtGenerator(new SecretSignatureConfiguration(MAC_SECRET),
            new SecretEncryptionConfiguration(MAC_SECRET));
        val profile = createProfile();
        val token = generator.generate(profile);
        assertToken(profile, token, new JwtAuthenticator(new SecretSignatureConfiguration(MAC_SECRET),
            new SecretEncryptionConfiguration(MAC_SECRET)));
    }

    @Test
    public void testGenerateAuthenticateWithoutEncryption() {
        val generator = new JwtGenerator(new SecretSignatureConfiguration(MAC_SECRET));
        val profile = createProfile();
        profile.setLinkedId(VALUE);
        val token = generator.generate(profile);
        assertToken(profile, token, new JwtAuthenticator(new SecretSignatureConfiguration(MAC_SECRET)));
        assertEquals(VALUE, profile.getLinkedId());
    }

    @Test
    public void testDoubleGenerateAuthenticate() {
        val generator = new JwtGenerator(new SecretSignatureConfiguration(MAC_SECRET),
            new SecretEncryptionConfiguration(MAC_SECRET));
        val profile = createProfile();
        val token = generator.generate(profile);
        Authenticator authenticator = new JwtAuthenticator(new SecretSignatureConfiguration(MAC_SECRET),
            new SecretEncryptionConfiguration(MAC_SECRET));
        val credentials = new TokenCredentials(token);
        authenticator.validate(null, credentials);
        UserProfile profile2 = (FacebookProfile) credentials.getUserProfile();
        generator.generate(profile2);
    }

    @Test
    public void testGenerateAuthenticateClaims() {
        val generator = new JwtGenerator(new SecretSignatureConfiguration(MAC_SECRET),
            new SecretEncryptionConfiguration(MAC_SECRET));
        final Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaims.SUBJECT, VALUE);
        val tomorrow = tomorrow();
        claims.put(JwtClaims.EXPIRATION_TIME, tomorrow);
        val token = generator.generate(claims);
        val jwtAuthenticator = new JwtAuthenticator(new SecretSignatureConfiguration(MAC_SECRET),
            new SecretEncryptionConfiguration(MAC_SECRET));
        val profile = (JwtProfile) jwtAuthenticator.validateToken(token);
        assertEquals(VALUE, profile.getSubject());
        assertEquals(tomorrow.getTime() / 1000, profile.getExpirationDate().getTime() / 1000);
        val claims2 = jwtAuthenticator.validateTokenAndGetClaims(token);
        assertEquals(VALUE, claims2.get(JwtClaims.SUBJECT));
        assertEquals(tomorrow.getTime() / 1000, ((Date) claims2.get(JwtClaims.EXPIRATION_TIME)).getTime() / 1000);
    }

    private Date inSeconds(final int seconds) {
        return new Date(new Date().getTime() + seconds * 1000L);
    }

    private Date tomorrow() {
        val now = new Date();
        var tomorrow = now.getTime() + 24 * 3600 * 1000;
        return new Date(tomorrow);
    }

    private Date yesterday() {
        val now = new Date();
        var yesterday = now.getTime() - 24 * 3600 * 1000;
        return new Date(yesterday);
    }

    @Test
    public void testGenerateAuthenticateDifferentSecrets() {
        final SignatureConfiguration signatureConfiguration = new SecretSignatureConfiguration(MAC_SECRET);
        final EncryptionConfiguration encryptionConfiguration = new SecretEncryptionConfiguration(KEY2);
        val generator = new JwtGenerator(signatureConfiguration, encryptionConfiguration);
        val profile = createProfile();
        val token = generator.generate(profile);
        assertToken(profile, token, new JwtAuthenticator(signatureConfiguration, encryptionConfiguration));
    }

    @Test
    public void testGenerateAuthenticateUselessSignatureConfiguration() {
        final SignatureConfiguration signatureConfiguration = new SecretSignatureConfiguration(KEY2);
        final SignatureConfiguration signatureConfiguration2 = new SecretSignatureConfiguration(MAC_SECRET);
        final EncryptionConfiguration encryptionConfiguration = new SecretEncryptionConfiguration(MAC_SECRET);
        val generator = new JwtGenerator(signatureConfiguration, encryptionConfiguration);
        val profile = createProfile();
        val token = generator.generate(profile);
        val jwtAuthenticator = new JwtAuthenticator();
        jwtAuthenticator.addSignatureConfiguration(signatureConfiguration);
        jwtAuthenticator.addSignatureConfiguration(signatureConfiguration2);
        jwtAuthenticator.setEncryptionConfiguration(encryptionConfiguration);
        assertToken(profile, token, jwtAuthenticator);
    }

    @Test
    public void testGenerateAuthenticateSlightlyDifferentSignatureConfiguration() {
        val generator = new JwtGenerator(new SecretSignatureConfiguration(KEY2));
        val profile = createProfile();
        val token = generator.generate(profile);
        val jwtAuthenticator = new JwtAuthenticator();
        jwtAuthenticator.addSignatureConfiguration(new SecretSignatureConfiguration(MAC_SECRET));
        val e = TestsHelper.expectException(() -> assertToken(profile, token, jwtAuthenticator));
        assertEquals("JWT verification failed", e.getMessage());
    }

    @Test
    public void testRejectedTokenOnlyLoggedAtDebug() {
        val generator = new JwtGenerator(new SecretSignatureConfiguration(KEY2));
        val token = generator.generate(createProfile());
        val authenticator = new JwtAuthenticator(new SecretSignatureConfiguration(MAC_SECRET));
        val logger = (Logger) LoggerFactory.getLogger(JwtAuthenticator.class);
        val previousLevel = logger.getLevel();
        val appender = new ListAppender<ILoggingEvent>();
        appender.start();
        logger.addAppender(appender);
        try {
            logger.setLevel(Level.DEBUG);
            assertNull(authenticator.validateToken(token));
            assertEquals(List.of(Level.DEBUG), appender.list.stream()
                .filter(event -> event.getFormattedMessage().contains(token)).map(ILoggingEvent::getLevel).toList());
            assertEquals(List.of("Failed to retrieve or validate credentials: JWT verification failed"), appender.list.stream()
                .filter(event -> event.getLevel() == Level.WARN).map(ILoggingEvent::getFormattedMessage).toList());
        } finally {
            logger.detachAppender(appender);
            logger.setLevel(previousLevel);
            appender.stop();
        }
    }

    @Test
    public void testGenerateAuthenticateDifferentSignatureConfiguration() throws NoSuchAlgorithmException {
        val generator = new JwtGenerator(new SecretSignatureConfiguration(KEY2));
        val profile = createProfile();
        val token = generator.generate(profile);
        val jwtAuthenticator = new JwtAuthenticator();
        jwtAuthenticator.addSignatureConfiguration(buildECSignatureConfiguration());
        val e = TestsHelper.expectException(() -> assertToken(profile, token, jwtAuthenticator));
        assertEquals("No signature algorithm found for JWT", e.getMessage());
    }

    @Test
    public void testGenerateAuthenticateDifferentEncryptionConfiguration() {
        val generator = new JwtGenerator();
        generator.setEncryptionConfiguration(new SecretEncryptionConfiguration(KEY2));
        val profile = createProfile();
        val token = generator.generate(profile);
        val jwtAuthenticator = new JwtAuthenticator();
        jwtAuthenticator.addEncryptionConfiguration(new SecretEncryptionConfiguration(MAC_SECRET));
        val e = TestsHelper.expectException(() -> assertToken(profile, token, jwtAuthenticator));
        assertEquals("No encryption algorithm found for JWT", e.getMessage());
    }

    @Test
    public void testSignedJwtRejectedByDefaultWhenEncryptionConfigured() {
        val generator = new JwtGenerator(new SecretSignatureConfiguration(MAC_SECRET));
        val profile = createProfile();
        val token = generator.generate(profile);

        val authenticator = new JwtAuthenticator(new SecretSignatureConfiguration(MAC_SECRET),
            new SecretEncryptionConfiguration(MAC_SECRET));
        assertThrows(CredentialsException.class, () -> assertToken(profile, token, authenticator));
    }

    @Test
    public void testSignedJwtAcceptedWhenEncryptionExplicitlyOptional() {
        val generator = new JwtGenerator(new SecretSignatureConfiguration(MAC_SECRET));
        val profile = createProfile();
        val token = generator.generate(profile);

        val authenticator = new JwtAuthenticator(new SecretSignatureConfiguration(MAC_SECRET),
            new SecretEncryptionConfiguration(MAC_SECRET));
        authenticator.setEncryptionRequired(false);

        assertToken(profile, token, authenticator);
    }

    @Test
    public void testGenerateAuthenticateNotSigned() {
        val generator = new JwtGenerator();
        generator.setEncryptionConfiguration(new SecretEncryptionConfiguration(MAC_SECRET));

        val profile = createProfile();
        val token = generator.generate(profile);

        val authenticator = new JwtAuthenticator();
        authenticator.addEncryptionConfiguration(new SecretEncryptionConfiguration(MAC_SECRET));

        assertToken(profile, token, authenticator);
    }

    @Test
    public void testGenerateAuthenticateAndEncryptedWithRoles() {
        val generator = new JwtGenerator(new SecretSignatureConfiguration(MAC_SECRET));
        val profile = createProfile();
        profile.addRoles(ROLES);
        val token = generator.generate(profile);
        val profile2 = assertToken(profile, token, new JwtAuthenticator(new SecretSignatureConfiguration(MAC_SECRET)));
        assertEquals(ROLES, profile2.getRoles());
    }

    private UserProfile assertToken(final FacebookProfile profile, final String token, final Authenticator authenticator) {
        val credentials = new TokenCredentials(token);
        authenticator.validate(null, credentials);
        val profile2 = credentials.getUserProfile();
        assertTrue(profile2 instanceof FacebookProfile);
        val fbProfile = (FacebookProfile) profile2;
        assertEquals(profile.getTypedId(), fbProfile.getTypedId());
        assertEquals(profile.getFirstName(), fbProfile.getFirstName());
        assertEquals(profile.getDisplayName(), fbProfile.getDisplayName());
        assertEquals(profile.getFamilyName(), fbProfile.getFamilyName());
        assertEquals(profile.getVerified(), fbProfile.getVerified());
        return profile2;
    }

    private FacebookProfile createProfile() {
        val profile = new FacebookProfile();
        profile.setId(ID);
        profile.addAttribute(FacebookProfileDefinition.NAME, NAME);
        profile.addAttribute(FacebookProfileDefinition.VERIFIED, true);
        return profile;
    }

    @Test
    public void testAuthenticateFailed() {
        assertThrows(CredentialsException.class, () -> {
            Authenticator authenticator =
                new JwtAuthenticator(new SecretSignatureConfiguration(MAC_SECRET), new SecretEncryptionConfiguration(MAC_SECRET));
            val credentials = new TokenCredentials("fakeToken");
            authenticator.validate(null, credentials);
        });
    }

    @Test
    public void testJwtGenerationA256CBC() {
        val g = new JwtGenerator(new SecretSignatureConfiguration(MAC_SECRET + MAC_SECRET + MAC_SECRET
            + MAC_SECRET + MAC_SECRET + MAC_SECRET + MAC_SECRET + MAC_SECRET),
            new SecretEncryptionConfiguration(KEY2 + KEY2)
        );
        ((SecretEncryptionConfiguration) g.getEncryptionConfiguration()).setMethod(EncryptionMethod.A256CBC_HS512);
        val g1 = g.generate(new CommonProfile());
        assertNotNull(g1);
    }

    @Test
    public void testJwtGenerationA256GCM() {
        val g = new JwtGenerator(
            new SecretSignatureConfiguration(MAC_SECRET + MAC_SECRET + MAC_SECRET + MAC_SECRET + MAC_SECRET + MAC_SECRET
                + MAC_SECRET + MAC_SECRET),
            new SecretEncryptionConfiguration(MAC_SECRET)
        );
        ((SecretEncryptionConfiguration) g.getEncryptionConfiguration()).setMethod(EncryptionMethod.A256GCM);
        val g1 = g.generate(new CommonProfile());
        assertNotNull(g1);
    }

    private ECSignatureConfiguration buildECSignatureConfiguration() throws NoSuchAlgorithmException {
        val keyGen = KeyPairGenerator.getInstance("EC");
        val keyPair = keyGen.generateKeyPair();
        if (TestsHelper.getJdkVersion() > 17) {
            return new ECSignatureConfiguration(keyPair, JWSAlgorithm.ES384);
        } else {
            return new ECSignatureConfiguration(keyPair, JWSAlgorithm.ES256);
        }
    }
}
