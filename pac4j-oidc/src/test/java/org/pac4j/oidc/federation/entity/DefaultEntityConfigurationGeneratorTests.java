package org.pac4j.oidc.federation.entity;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.gen.OctetKeyPairGenerator;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.SignedJWT;
import com.nimbusds.oauth2.sdk.auth.ClientAuthenticationMethod;
import com.nimbusds.oauth2.sdk.auth.PrivateKeyJWT;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.keystore.generation.FileSystemKeystoreGenerator;
import org.pac4j.oidc.client.OidcClient;
import org.pac4j.oidc.config.OidcConfiguration;
import org.pac4j.oidc.config.method.ClientSecretJwtClientAuthnMethodConfig;
import org.pac4j.oidc.config.method.PrivateKeyJwtClientAuthnMethodConfig;
import org.pac4j.oidc.federation.config.OidcFederationProperties;
import org.pac4j.oidc.federation.config.OidcTrustAnchorProperties;
import org.pac4j.oidc.metadata.IOidcOpMetadataResolver;
import org.springframework.core.io.FileSystemResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests {@link DefaultEntityConfigurationGenerator}.
 *
 * @author Jerome LELEU
 * @since 6.4.0
 */
public final class DefaultEntityConfigurationGeneratorTests {
    private static final String CALLBACK_URL = "https://client.example.org/callback";
    private static final String REDIRECT_URI = CALLBACK_URL + "?client_name=OidcClient";

    @TempDir
    public Path tmp;
    private OidcFederationProperties federation;

    @BeforeEach
    public void beforeEach() {
        federation = new OidcFederationProperties();
    }

    private DefaultEntityConfigurationGenerator newGenerator() {
        return newGenerator(config -> {});
    }

    private DefaultEntityConfigurationGenerator newGenerator(final Consumer<OidcConfiguration> configCustomizer) {
        val config = new OidcConfiguration();
        config.setClientAuthenticationMethod(ClientAuthenticationMethod.PRIVATE_KEY_JWT);
        config.setFederation(federation);
        configCustomizer.accept(config);
        val opResolver = mock(IOidcOpMetadataResolver.class);
        config.setOpMetadataResolver(opResolver);
        val clientAuth = mock(PrivateKeyJWT.class);
        when(clientAuth.getMethod()).thenReturn(ClientAuthenticationMethod.PRIVATE_KEY_JWT);
        when(opResolver.getClientAuthenticationTokenEndpoint()).thenReturn(clientAuth);

        val client = new OidcClient();
        client.setConfiguration(config);
        client.setCallbackUrl(CALLBACK_URL);

        return new DefaultEntityConfigurationGenerator(client);
    }

    @Test
    public void testGetContentType() {
        val generator = newGenerator();
        assertEquals("application/entity-statement+jwt", generator.getContentType());
    }

    @Test
    public void testShouldNotInitializeAgainWhenAlreadyInitializedAndNotExpired() throws Exception {
        val jwksFile = tmp.resolve("not-expired.jwks");
        federation.getJwks().setResource(new FileSystemResource(jwksFile.toFile()));
        val generator = newGenerator();

        val firstEntityStatement = generator.generateEntityStatement();
        assertEquals(1, generator.getNbAttempts());

        generator.setExpirationDate(new Date(System.currentTimeMillis() + 60_000L));
        assertFalse(generator.shouldInitialize(false));

        val secondEntityStatement = generator.generateEntityStatement();
        assertEquals(firstEntityStatement, secondEntityStatement);
        assertEquals(1, generator.getNbAttempts());
    }

    @Test
    public void testShouldInitializeAgainWhenAlreadyInitializedAndExpired() throws Exception {
        val jwksFile = tmp.resolve("expired.jwks");
        federation.getJwks().setResource(new FileSystemResource(jwksFile.toFile()));
        val generator = newGenerator();

        val firstEntityStatement = generator.generateEntityStatement();
        assertEquals(1, generator.getNbAttempts());

        generator.setExpirationDate(new Date(System.currentTimeMillis() - 1_000L));
        assertTrue(generator.shouldInitialize(false));

        val secondEntityStatement = generator.generateEntityStatement();
        assertNotEquals(firstEntityStatement, secondEntityStatement);
        assertEquals(2, generator.getNbAttempts());
    }

    @Test
    public void testRetriesExpiredStatementAfterRequestObjectKeyBecomesAvailableAgain() throws Exception {
        federation.getJwks().setPath(tmp.resolve("federation.jwks").toString());
        val rpKeyFile = tmp.resolve("rp.jwks");
        val generator = newGenerator(config -> {
            config.getRpJwks().setPath(rpKeyFile.toString());
            config.setRequestObjectSigningAlgorithm(JWSAlgorithm.RS256);
        });
        val first = generator.generateEntityStatement();
        generator.setExpirationDate(new Date(0));
        val originalKeys = Files.readString(rpKeyFile);
        Files.writeString(rpKeyFile, "{\"keys\":[]}");
        assertThrows(TechnicalException.class, generator::generateEntityStatement);

        Files.writeString(rpKeyFile, originalKeys);
        assertNotEquals(first, generator.generateEntityStatement());
    }

    @Test
    public void testGenerateEntityStatementWithoutJwksAndWithoutKeystore() {
        federation.setJwks(null);
        federation.setKeystore(null);
        val generator = newGenerator();
        assertThrows(TechnicalException.class, generator::generateEntityStatement);
    }

    @Test
    public void testGenerateEntityStatementWithJwksNotExistingCreatesFileAndDefaultsEntityIdToCallbackUrl() throws Exception {
        val jwksFile = tmp.resolve("entity.jwks");
        assertFalse(Files.exists(jwksFile));
        federation.getJwks().setResource(new FileSystemResource(jwksFile.toFile()));
        federation.setEntityId(CALLBACK_URL);
        val generator = newGenerator();

        val serializedJwt = generator.generateEntityStatement();
        assertTrue(Files.exists(jwksFile));

        val jwkSetFromFile = JWKSet.parse(Files.readString(jwksFile));
        assertEquals(1, jwkSetFromFile.getKeys().size());
        assertTrue(jwkSetFromFile.getKeys().get(0).isPrivate());

        val signed = SignedJWT.parse(serializedJwt);
        val claims = signed.getJWTClaimsSet();
        assertEquals(CALLBACK_URL, claims.getIssuer());
        assertEquals(CALLBACK_URL, claims.getSubject());
        assertTrue(claims.getAudience().isEmpty());

        assertEquals("entity-statement+jwt", signed.getHeader().getType().toString());
        assertJwksClaimContainsSinglePublicKey(claims.getClaim("jwks"));
        assertRedirectUrisClaim(claims.getClaim("metadata"), REDIRECT_URI);
        val relyingParty = (Map<?, ?>) claims.getJSONObjectClaim("metadata").get("openid_relying_party");
        assertFalse(relyingParty.containsKey("client_name"));
    }

    @Test
    public void testGenerateEntityStatementWithJwksExistingUsesKidAndUsesConfiguredEntityId() throws Exception {
        val jwksFile = tmp.resolve("existing.jwks");
        federation.getJwks().setResource(new FileSystemResource(jwksFile.toFile()));
        federation.getJwks().setKid("my-kid");
        federation.setEntityId("https://entity.example.org");

        val signingKey = new OctetKeyPairGenerator(Curve.Ed25519)
            .keyID("my-kid")
            .keyUse(KeyUse.SIGNATURE)
            .generate();
        Files.writeString(jwksFile, new JWKSet(signingKey).toString(false));

        val jwksOriginal = Files.readString(jwksFile);
        val generator = newGenerator();

        val serializedJwt = generator.generateEntityStatement();

        assertEquals(jwksOriginal, Files.readString(jwksFile));

        val signed = SignedJWT.parse(serializedJwt);
        val claims = signed.getJWTClaimsSet();
        assertEquals("https://entity.example.org", claims.getIssuer());
        assertEquals("https://entity.example.org", claims.getSubject());
        assertTrue(claims.getAudience().isEmpty());

        assertEquals("my-kid", signed.getHeader().getKeyID());
        assertJwksClaimContainsSinglePublicKey(claims.getClaim("jwks"));
        assertRedirectUrisClaim(claims.getClaim("metadata"), REDIRECT_URI);
    }

    @Test
    public void testGenerateEntityStatementIncludesFederationPropertiesInJwtClaims() throws Exception {
        val jwksFile = tmp.resolve("props.jwks");
        federation.getJwks().setResource(new FileSystemResource(jwksFile.toFile()));

        federation.setEntityId("https://entity.example.org");
        federation.setValidityInDays(7);
        federation.setApplicationType("native");
        federation.setResponseTypes(List.of("code", "id_token"));
        federation.setGrantTypes(List.of("authorization_code", "refresh_token"));
        federation.setScopes(List.of("openid", "email"));
        federation.setContactName("pac4j test client");
        federation.setContactEmails(List.of("ops@example.org", "security@example.org"));
        val tokenEndpointAuthSigningAlg = JWSAlgorithm.PS256;
        val requestObjectSigningAlg = JWSAlgorithm.ES256;
        val privateKeyJwtConfig = mock(PrivateKeyJwtClientAuthnMethodConfig.class);
        val privateKeyJwtJwk = new RSAKeyGenerator(2048)
            .keyUse(KeyUse.SIGNATURE)
            .algorithm(tokenEndpointAuthSigningAlg)
            .keyID("private-key-jwt-kid")
            .generate();
        when(privateKeyJwtConfig.getJwsAlgorithm()).thenReturn(tokenEndpointAuthSigningAlg);
        when(privateKeyJwtConfig.getJwk()).thenReturn(privateKeyJwtJwk);
        val generator = newGenerator(config -> {
            config.setClientAuthenticationMethod(new ClientAuthenticationMethod("private_key_jwt"));
            config.setPrivateKeyJwtClientAuthnMethodConfig(privateKeyJwtConfig);
            config.setRequestObjectSigningAlgorithm(requestObjectSigningAlg);
        });

        val serializedJwt = generator.generateEntityStatement();
        val signed = SignedJWT.parse(serializedJwt);
        val claims = signed.getJWTClaimsSet();

        assertEquals("https://entity.example.org", claims.getIssuer());

        val validityMs = 7L * 24 * 60 * 60 * 1000L;
        assertNotNull(claims.getIssueTime());
        assertNotNull(claims.getExpirationTime());
        assertEquals(validityMs, claims.getExpirationTime().getTime() - claims.getIssueTime().getTime());

        assertRelyingPartyMetadata(
            claims.getClaim("metadata"),
            REDIRECT_URI,
            "native",
            List.of("code", "id_token"),
            List.of("authorization_code", "refresh_token"),
            "openid email",
            ClientAuthenticationMethod.PRIVATE_KEY_JWT.getValue());

        val metadataClaim = (Map<String, Object>) claims.getClaim("metadata");
        assertNotNull(metadataClaim);
        val openIdRelyingParty = (Map<String, Object>) metadataClaim.get("openid_relying_party");
        assertNotNull(openIdRelyingParty);
        assertEquals("pac4j test client", openIdRelyingParty.get("client_name"));
        assertEquals(List.of("ops@example.org", "security@example.org"), openIdRelyingParty.get("contacts"));
        assertEquals(tokenEndpointAuthSigningAlg.getName(), openIdRelyingParty.get("token_endpoint_auth_signing_alg"));
        assertEquals(requestObjectSigningAlg.getName(), openIdRelyingParty.get("request_object_signing_alg"));

        val authnJwks = (Map<String, Object>) openIdRelyingParty.get("jwks");
        assertNotNull(authnJwks);
        val authnKeys = (List<Map<String, Object>>) authnJwks.get("keys");
        assertNotNull(authnKeys);
        assertEquals(1, authnKeys.size());
        assertEquals("private-key-jwt-kid", authnKeys.get(0).get("kid"));
        assertFalse(authnKeys.get(0).containsKey("d"));
    }

    @Test
    public void testPublishesConfiguredClientSecretJwtSigningAlgorithm() throws Exception {
        federation.getJwks().setPath(tmp.resolve("federation.jwks").toString());
        val generator = newGenerator(config -> {
            config.setClientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_JWT);
            config.setClientSecretJwtClientAuthnMethodConfig(
                new ClientSecretJwtClientAuthnMethodConfig().setJwsAlgorithm(JWSAlgorithm.HS384));
        });
        val metadata = SignedJWT.parse(generator.generateEntityStatement()).getJWTClaimsSet().getJSONObjectClaim("metadata");
        val relyingParty = (Map<?, ?>) metadata.get("openid_relying_party");
        assertEquals("HS384", relyingParty.get("token_endpoint_auth_signing_alg"));
        assertFalse(relyingParty.containsKey("jwks"));
    }

    @Test
    public void testPublishesRequestObjectKeyWhenFederationNegotiatesSigningAlgorithm() throws Exception {
        federation.setTargetOp("https://op.example.org");
        federation.getJwks().setPath(tmp.resolve("federation.jwks").toString());
        val generator = newGenerator(config -> {
            config.setClientAuthenticationMethod(null);
            config.getRpJwks().setKid("request-object-key").setPath(tmp.resolve("rp.jwks").toString());
        });
        val statement = generator.generateEntityStatement();
        val metadata = SignedJWT.parse(statement).getJWTClaimsSet().getJSONObjectClaim("metadata");
        val relyingParty = (Map<?, ?>) metadata.get("openid_relying_party");
        assertFalse(relyingParty.containsKey("request_object_signing_alg"));
        val keys = getOpenIdRelyingPartyJwksKeys(statement);
        assertEquals(1, keys.size());
        assertEquals("request-object-key", keys.get(0).get("kid"));
        assertFalse(keys.get(0).containsKey("d"));
    }

    @ParameterizedTest
    @CsvSource({"none,true", "client_secret_basic,false", "client_secret_post,false", "private_key_jwt,false"})
    public void testSkipsUnusedRequestObjectKey(final String authMethod, final boolean par) {
        federation.setTargetOp("https://op.example.org");
        federation.getJwks().setPath(tmp.resolve("federation.jwks").toString());
        val rpKeyFile = tmp.resolve("unused.jwks");
        val generator = newGenerator(config -> {
            config.setPushedAuthorizationRequest(par);
            config.setSecret("client-secret").setClientAuthenticationMethodAsString(authMethod);
            config.getRpJwks().setPath(rpKeyFile.toString());
        });
        generator.generateEntityStatement();
        assertFalse(Files.exists(rpKeyFile));
    }

    @Test
    public void testBuildConfigWithNullRequestObjectSigningAlgAndPrivateKeyJwtPublishesSingleClientAuthKey() throws Exception {
        val jwksFile = tmp.resolve("request-object-null.jwks");
        federation.getJwks().setResource(new FileSystemResource(jwksFile.toFile()));

        val privateKeyJwtConfig = mock(PrivateKeyJwtClientAuthnMethodConfig.class);
        val clientAuthJwk = new RSAKeyGenerator(2048)
            .keyUse(KeyUse.SIGNATURE)
            .keyID("client-auth-kid")
            .generate();
        when(privateKeyJwtConfig.getJwsAlgorithm()).thenReturn(JWSAlgorithm.RS256);
        when(privateKeyJwtConfig.getJwk()).thenReturn(clientAuthJwk);
        val generator = newGenerator(config -> config.setPrivateKeyJwtClientAuthnMethodConfig(privateKeyJwtConfig));

        val authnKeys = getOpenIdRelyingPartyJwksKeys(generator.generateEntityStatement());
        assertEquals(1, authnKeys.size());
        assertEquals("client-auth-kid", authnKeys.get(0).get("kid"));
        assertFalse(authnKeys.get(0).containsKey("d"));
    }

    @Test
    public void testBuildConfigWithRequestObjectSigningAlgAndPrivateKeyJwtUsingSameKeyPublishesSingleJwksKey() throws Exception {
        val jwksFile = tmp.resolve("same-key.jwks");
        federation.getJwks().setResource(new FileSystemResource(jwksFile.toFile()));

        val sharedJwk = new RSAKeyGenerator(2048)
            .keyUse(KeyUse.SIGNATURE)
            .keyID("shared-kid")
            .generate();
        Files.writeString(jwksFile, new JWKSet(sharedJwk).toString(false));

        val generator = newGenerator(config -> {
            config.getRpJwks().setResource(new FileSystemResource(jwksFile.toFile()));
            config.setPrivateKeyJwtClientAuthnMethodConfig(new PrivateKeyJwtClientAuthnMethodConfig(config.getRpJwks()));
            config.setRequestObjectSigningAlgorithm(JWSAlgorithm.RS256);
        });

        val authnKeys = getOpenIdRelyingPartyJwksKeys(generator.generateEntityStatement());
        assertEquals(1, authnKeys.size());
        assertEquals("shared-kid", authnKeys.get(0).get("kid"));
        assertFalse(authnKeys.get(0).containsKey("d"));
    }

    @Test
    public void testBuildConfigWithRequestObjectSigningAlgAndPrivateKeyJwtUsingDifferentKeysPublishesBothKeys() throws Exception {
        val signingJwksFile = tmp.resolve("different-keys-signing.jwks");
        federation.getJwks().setResource(new FileSystemResource(signingJwksFile.toFile()));

        val rpJwksFile = tmp.resolve("different-keys-rp.jwks");
        val requestObjectJwk = new RSAKeyGenerator(2048)
            .keyUse(KeyUse.SIGNATURE)
            .keyID("request-object-kid")
            .generate();
        Files.writeString(rpJwksFile, new JWKSet(requestObjectJwk).toString(false));

        val privateKeyJwtConfig = mock(PrivateKeyJwtClientAuthnMethodConfig.class);
        val clientAuthJwk = new RSAKeyGenerator(2048)
            .keyUse(KeyUse.SIGNATURE)
            .keyID("client-auth-kid")
            .generate();
        when(privateKeyJwtConfig.getJwsAlgorithm()).thenReturn(JWSAlgorithm.RS256);
        when(privateKeyJwtConfig.getJwk()).thenReturn(clientAuthJwk);

        val generator = newGenerator(config -> {
            config.setPrivateKeyJwtClientAuthnMethodConfig(privateKeyJwtConfig);
            config.getRpJwks().setResource(new FileSystemResource(rpJwksFile.toFile()));
            config.setRequestObjectSigningAlgorithm(JWSAlgorithm.ES256);
        });

        val authnKeys = getOpenIdRelyingPartyJwksKeys(generator.generateEntityStatement());
        assertEquals(2, authnKeys.size());
        val keyIds = authnKeys.stream().map(k -> (String) k.get("kid")).toList();
        assertTrue(keyIds.contains("client-auth-kid"));
        assertTrue(keyIds.contains("request-object-kid"));
    }

    @Test
    public void testGenerateEntityStatementWithKeystoreNotExistingGeneratesKeystore() throws Exception {
        val keystoreFile = tmp.resolve("signing.jks");
        assertFalse(Files.exists(keystoreFile));
        federation.getKeystore().setResource(new FileSystemResource(keystoreFile.toFile()));
        federation.getKeystore().setKeystorePassword("storepass");
        federation.getKeystore().setPrivateKeyPassword("keypass");

        val generatorSpy = spy((FileSystemKeystoreGenerator) federation.getKeystore().getKeystoreGenerator());
        federation.getKeystore().setKeystoreGenerator(generatorSpy);
        val generator = newGenerator();

        val serializedJwt = generator.generateEntityStatement();
        assertNotNull(serializedJwt);

        verify(generatorSpy).generate();

        assertTrue(Files.exists(keystoreFile));
        assertTrue(Files.exists(tmp.resolve("oidcfede-signing-cert.pem")));
        assertTrue(Files.exists(tmp.resolve("oidcfede-signing-cert.crt")));
        assertTrue(Files.exists(tmp.resolve("oidcfede-signing-cert.key")));

        val signed = SignedJWT.parse(serializedJwt);
        assertEquals("entity-statement+jwt", signed.getHeader().getType().toString());
        assertJwksClaimContainsSinglePublicKey(signed.getJWTClaimsSet().getClaim("jwks"));
    }

    @Test
    public void testGenerateEntityStatementWithKeystoreExistingDoesNotRegenerateKeystore() throws Exception {
        val keystoreFile = tmp.resolve("existing.jks");
        federation.getKeystore().setResource(new FileSystemResource(keystoreFile.toFile()));
        federation.getKeystore().setKeystorePassword("storepass");
        federation.getKeystore().setPrivateKeyPassword("keypass");

        val generatorSpy = spy(new FileSystemKeystoreGenerator(federation.getKeystore()));
        federation.getKeystore().setKeystoreGenerator(generatorSpy);

        generatorSpy.generate();
        reset(generatorSpy);

        assertTrue(Files.exists(keystoreFile));
        val generator = newGenerator();

        val serializedJwt = generator.generateEntityStatement();
        assertNotNull(serializedJwt);

        verify(generatorSpy, never()).generate();

        val signed = SignedJWT.parse(serializedJwt);
        assertEquals("entity-statement+jwt", signed.getHeader().getType().toString());
        assertJwksClaimContainsSinglePublicKey(signed.getJWTClaimsSet().getClaim("jwks"));
    }

    @Test
    public void testBuildConfigRequiresPrivateKeyPart() throws Exception {
        val generator = newGenerator();

        val signingKey = new RSAKeyGenerator(2048)
            .keyUse(KeyUse.SIGNATURE)
            .keyID("kid")
            .generate();

        val publicOnly = signingKey.toPublicJWK();
        assertThrows(TechnicalException.class, () -> generator.buildConfig(publicOnly));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testBuildConfigGeneratesSignedJwtWithExpectedClaimsAndPublicJwks() throws Exception {
        federation.setEntityId("https://entity.example.org");
        federation.setValidityInDays(7);
        federation.setApplicationType("native");
        federation.setResponseTypes(List.of("code", "id_token"));
        federation.getGrantTypes().add("refresh_token");
        federation.setScopes(List.of("openid", "email"));
        federation.setContactName("pac4j buildConfig client");
        federation.setContactEmails(List.of("build@example.org"));
        federation.setTargetOp("https://op.example.org");
        val generator = newGenerator();

        val signingKey = new RSAKeyGenerator(2048)
            .keyUse(KeyUse.SIGNATURE)
            .keyID("kid")
            .generate();

        val serializedJwt = generator.buildConfig(signingKey);
        val signed = SignedJWT.parse(serializedJwt);
        val claims = signed.getJWTClaimsSet();

        assertEquals(DefaultEntityConfigurationGenerator.ENTITY_STATEMENT_TYPE, signed.getHeader().getType().toString());
        assertEquals("kid", signed.getHeader().getKeyID());

        assertEquals("https://entity.example.org", claims.getIssuer());
        assertEquals("https://entity.example.org", claims.getSubject());
        assertEquals(federation.getTargetOp(), claims.getAudience().get(0));
        assertNotNull(claims.getJWTID());
        assertNotNull(claims.getIssueTime());
        assertNotNull(claims.getNotBeforeTime());
        assertNotNull(claims.getExpirationTime());
        assertEquals(claims.getIssueTime(), claims.getNotBeforeTime());
        assertEquals(7L * 24 * 60 * 60 * 1000L,
            claims.getExpirationTime().getTime() - claims.getIssueTime().getTime());
        assertNull(claims.getClaim("authority_hints"));

        val metadataClaim = (Map<String, Object>) claims.getClaim("metadata");
        assertNotNull(metadataClaim);
        val openIdRelyingParty = (Map<String, Object>) metadataClaim.get("openid_relying_party");
        assertNotNull(openIdRelyingParty);
        assertEquals(List.of(REDIRECT_URI), openIdRelyingParty.get("redirect_uris"));
        assertEquals("native", openIdRelyingParty.get("application_type"));
        assertEquals(List.of("code", "id_token"), openIdRelyingParty.get("response_types"));
        assertEquals(List.of("authorization_code", "refresh_token"), openIdRelyingParty.get("grant_types"));
        assertEquals("openid email", openIdRelyingParty.get("scope"));
        assertEquals(ClientAuthenticationMethod.PRIVATE_KEY_JWT.getValue(),
            openIdRelyingParty.get("token_endpoint_auth_method"));
        assertEquals(List.of("explicit", "automatic"), openIdRelyingParty.get("client_registration_types"));
        assertEquals("pac4j buildConfig client", openIdRelyingParty.get("client_name"));
        assertEquals(List.of("build@example.org"), openIdRelyingParty.get("contacts"));

        val jwksClaim = (Map<String, Object>) claims.getClaim("jwks");
        assertNotNull(jwksClaim);

        val keys = (List<Map<String, Object>>) jwksClaim.get("keys");
        assertNotNull(keys);
        assertEquals(1, keys.size());

        // The published JWKS must only expose the public key.
        assertEquals("kid", keys.get(0).get("kid"));
        assertFalse(keys.get(0).containsKey("d"));
    }
    @Test
    public void testBuildConfigIncludesAuthorityHintsWhenTrustAnchorsConfigured() throws Exception {
        federation.setEntityId("https://entity.example.org");
        federation.setTrustAnchors(List.of(
            new OidcTrustAnchorProperties().setIssuer("https://ta1.example.org"),
            new OidcTrustAnchorProperties().setIssuer("https://ta2.example.org")));
        val generator = newGenerator();

        val signingKey = new RSAKeyGenerator(2048)
            .keyUse(KeyUse.SIGNATURE)
            .keyID("kid")
            .generate();

        val serializedJwt = generator.buildConfig(signingKey);
        val claims = SignedJWT.parse(serializedJwt).getJWTClaimsSet();
        assertEquals(List.of("https://ta1.example.org", "https://ta2.example.org"), claims.getClaim("authority_hints"));
    }

    @SuppressWarnings("unchecked")
    private static void assertJwksClaimContainsSinglePublicKey(final Object jwksClaim) {
        assertNotNull(jwksClaim);
        val jwksMap = (Map<String, Object>) jwksClaim;
        val keys = (List<Map<String, Object>>) jwksMap.get("keys");
        assertNotNull(keys);
        assertEquals(1, keys.size());
        assertFalse(keys.get(0).containsKey("d"));
    }
    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> getOpenIdRelyingPartyJwksKeys(final String serializedJwt) throws Exception {
        val claims = SignedJWT.parse(serializedJwt).getJWTClaimsSet();
        val metadataClaim = (Map<String, Object>) claims.getClaim("metadata");
        assertNotNull(metadataClaim);

        val openIdRelyingParty = (Map<String, Object>) metadataClaim.get("openid_relying_party");
        assertNotNull(openIdRelyingParty);

        val authnJwks = (Map<String, Object>) openIdRelyingParty.get("jwks");
        assertNotNull(authnJwks);

        val authnKeys = (List<Map<String, Object>>) authnJwks.get("keys");
        assertNotNull(authnKeys);
        return authnKeys;
    }

    @SuppressWarnings("unchecked")
    private static void assertRedirectUrisClaim(final Object metadataClaim, final String expectedCallbackUrl) {
        assertNotNull(metadataClaim);
        val metadata = (Map<String, Object>) metadataClaim;

        val openIdRelyingParty = (Map<String, Object>) metadata.get("openid_relying_party");
        assertNotNull(openIdRelyingParty);

        val redirectUris = (List<String>) openIdRelyingParty.get("redirect_uris");
        assertEquals(List.of(expectedCallbackUrl), redirectUris);
    }

    @SuppressWarnings("unchecked")
    private static void assertRelyingPartyMetadata(final Object metadataClaim,
                                                   final String expectedCallbackUrl,
                                                   final String expectedApplicationType,
                                                   final List<String> expectedResponseTypes,
                                                   final List<String> expectedGrantTypes,
                                                   final String expectedScope,
                                                   final String expectedTokenEndpointAuthMethod) {
        assertNotNull(metadataClaim);
        val metadata = (Map<String, Object>) metadataClaim;

        val openIdRelyingParty = (Map<String, Object>) metadata.get("openid_relying_party");
        assertNotNull(openIdRelyingParty);

        assertEquals(List.of(expectedCallbackUrl), openIdRelyingParty.get("redirect_uris"));
        assertEquals(expectedApplicationType, openIdRelyingParty.get("application_type"));
        assertEquals(expectedResponseTypes, openIdRelyingParty.get("response_types"));
        assertEquals(expectedGrantTypes, openIdRelyingParty.get("grant_types"));
        assertEquals(expectedScope, openIdRelyingParty.get("scope"));
        assertEquals(expectedTokenEndpointAuthMethod, openIdRelyingParty.get("token_endpoint_auth_method"));
    }
}
