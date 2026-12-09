package org.pac4j.oidc.metadata.registration;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.oauth2.sdk.ResponseType;
import com.nimbusds.oauth2.sdk.auth.ClientAuthenticationMethod;
import com.nimbusds.oauth2.sdk.http.HTTPRequest;
import com.nimbusds.oauth2.sdk.http.HTTPResponse;
import com.nimbusds.openid.connect.sdk.federation.registration.ClientRegistrationType;
import com.nimbusds.openid.connect.sdk.op.OIDCProviderMetadata;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.util.JwkHelper;
import org.pac4j.oidc.config.OidcConfiguration;
import org.pac4j.oidc.exceptions.OidcException;
import org.pac4j.oidc.federation.entity.EntityConfigurationGenerator;
import org.pac4j.test.web.ServerResponse;
import org.pac4j.test.web.WebServer;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests {@link FederationClientRegister}.
 *
 * @author Jerome LELEU
 * @since 6.4.0
 */
public final class FederationClientRegisterTests {

    private static final String METADATA_CLIENT_SECRET_BASIC = """
        {
          "issuer": "https://op.example.org",
          "authorization_endpoint": "https://op.example.org/authorize",
          "token_endpoint": "https://op.example.org/token",
          "jwks_uri": "https://op.example.org/jwks",
          "response_types_supported": ["code"],
          "subject_types_supported": ["public"],
          "id_token_signing_alg_values_supported": ["RS256"],
          "token_endpoint_auth_methods_supported": ["client_secret_basic"]
        }
        """;

    private JWKSet federationJWKS;

    private FederationClientRegister register;

    @TempDir
    Path tmp;

    @BeforeEach
    public void setUp() {
        federationJWKS = new JWKSet();
        register = new FederationClientRegister();
    }

    @Test
    public void testAutomaticRegistrationSetsClientIdFromEntityId() throws Exception {
        val configuration = new OidcConfiguration();
        configuration.getFederation().setEntityId("https://rp.example.org");
        val metadata = OIDCProviderMetadata.parse(METADATA_CLIENT_SECRET_BASIC);
        metadata.setClientRegistrationTypes(List.of(ClientRegistrationType.AUTOMATIC));

        register.register(configuration, metadata, federationJWKS);

        assertEquals("https://rp.example.org", configuration.getClientId());
    }

    @Test
    public void testAutomaticRegistrationDoesNotSetClientIdWhenRpDoesNotSupportAutomatic() throws Exception {
        val configuration = new OidcConfiguration();
        configuration.getFederation().setEntityId("https://rp.example.org");
        configuration.getFederation().setClientRegistrationTypes(List.of(ClientRegistrationType.EXPLICIT.getValue()));
        val metadata = OIDCProviderMetadata.parse(METADATA_CLIENT_SECRET_BASIC);
        metadata.setClientRegistrationTypes(List.of(ClientRegistrationType.AUTOMATIC));

        register.register(configuration, metadata, federationJWKS);

        assertNull(configuration.getClientId());
    }

    @Test
    public void testExplicitRegistrationIsNotTriggeredWhenRpDoesNotSupportExplicit() throws Exception {
        val configuration = new OidcConfiguration();
        configuration.getFederation().setEntityId("https://rp.example.org");
        configuration.getFederation().setClientRegistrationTypes(List.of(ClientRegistrationType.AUTOMATIC.getValue()));
        val entityConfigurationGenerator = Mockito.mock(EntityConfigurationGenerator.class);
        configuration.getFederation().setEntityConfigurationGenerator(entityConfigurationGenerator);
        val metadata = OIDCProviderMetadata.parse(METADATA_CLIENT_SECRET_BASIC);
        metadata.setClientRegistrationTypes(List.of(ClientRegistrationType.EXPLICIT));

        register.register(configuration, metadata, federationJWKS);

        assertNull(configuration.getClientId());
        Mockito.verifyNoInteractions(entityConfigurationGenerator);
    }

    @Test
    public void testAutomaticRegistrationIsPreferredWhenBothRegistrationTypesAreSupported() throws Exception {
        val configuration = new OidcConfiguration();
        configuration.getFederation().setEntityId("https://rp.example.org");
        configuration.getFederation().setClientRegistrationTypes(List.of(
            ClientRegistrationType.EXPLICIT.getValue(),
            ClientRegistrationType.AUTOMATIC.getValue()));
        val entityConfigurationGenerator = Mockito.mock(EntityConfigurationGenerator.class);
        configuration.getFederation().setEntityConfigurationGenerator(entityConfigurationGenerator);
        val metadata = OIDCProviderMetadata.parse(METADATA_CLIENT_SECRET_BASIC);
        metadata.setClientRegistrationTypes(List.of(ClientRegistrationType.EXPLICIT, ClientRegistrationType.AUTOMATIC));

        register.register(configuration, metadata, federationJWKS);

        assertEquals("https://rp.example.org", configuration.getClientId());
        Mockito.verifyNoInteractions(entityConfigurationGenerator);
    }

    @Test
    public void testPerformExplicitRegistrationSetsClientId() throws Exception {
        val secretFile = tmp.resolve("federation-secret-for-client-id-test.txt");
        val configuration = new OidcConfiguration();
        configuration.setClientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC);
        configuration.getFederation().setEntityId("https://rp.example.org");
        configuration.getFederation().setSecretExportFile(secretFile.toString());

        val entityConfigurationGenerator = Mockito.mock(EntityConfigurationGenerator.class);
        Mockito.when(entityConfigurationGenerator.getContentType()).thenReturn("application/explicit-registration-response+jwt");
        Mockito.when(entityConfigurationGenerator.generateEntityStatement()).thenReturn("entity-configuration");
        configuration.getFederation().setEntityConfigurationGenerator(entityConfigurationGenerator);

        val signingKey = new RSAKeyGenerator(2048).keyID("registration-key").generate();
        val registrationResponse = buildRegistrationResponseJwt(signingKey, "registeredClient", "registeredSecret");

        val webServer = new WebServer(0)
            .defineResponse("ok", new ServerResponse(WebServer.Response.Status.CREATED,
                "application/explicit-registration-response+jwt", registrationResponse));
        webServer.start();
        try {
            val metadata = OIDCProviderMetadata.parse(METADATA_CLIENT_SECRET_BASIC);
            metadata.setClientRegistrationTypes(List.of(ClientRegistrationType.EXPLICIT));
            metadata.setFederationRegistrationEndpointURI(
                new URI("http://localhost:" + webServer.getListeningPort() + "/register?r=ok"));

            register.register(configuration, metadata, new JWKSet(signingKey.toPublicJWK()));

            assertEquals("registeredClient", configuration.getClientId());
        } finally {
            webServer.stop();
        }
    }

    @Test
    public void testPerformExplicitRegistrationWithSecretWithoutSecretExportFileReturnsError() throws Exception {
        val configuration = new OidcConfiguration();
        val metadata = Map.of("client_id", "registeredClient", "client_secret", "registeredSecret");
        val exception = assertThrows(OidcException.class, () -> registerResponse(configuration, metadata));
        assertEquals("Client secret export file is required", exception.getMessage());

        val secretFile = tmp.resolve("retried-registration.txt");
        configuration.getFederation().setSecretExportFile(secretFile.toString());
        registerResponse(configuration, metadata);
        assertEquals("registeredClient", configuration.getClientId());
        assertEquals("registeredSecret", Files.readString(secretFile));
    }

    @Test
    public void testPerformExplicitRegistrationWithSecretAndSecretExportFileSavesSecret() throws Exception {
        val secretFile = tmp.resolve("federation-secret.txt");
        val configuration = new OidcConfiguration();
        configuration.setClientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC);
        configuration.getFederation().setEntityId("https://rp.example.org");
        configuration.getFederation().setSecretExportFile(secretFile.toString());

        val entityConfigurationGenerator = Mockito.mock(EntityConfigurationGenerator.class);
        Mockito.when(entityConfigurationGenerator.getContentType()).thenReturn("application/explicit-registration-response+jwt");
        Mockito.when(entityConfigurationGenerator.generateEntityStatement()).thenReturn("entity-configuration");
        configuration.getFederation().setEntityConfigurationGenerator(entityConfigurationGenerator);

        val signingKey = new RSAKeyGenerator(2048).keyID("registration-key").generate();
        val registrationResponse = buildRegistrationResponseJwt(signingKey, "registeredClient", "registeredSecret");

        val webServer = new WebServer(0)
            .defineResponse("ok", new ServerResponse(WebServer.Response.Status.CREATED,
                "application/explicit-registration-response+jwt", registrationResponse));
        webServer.start();
        try {
            val metadata = OIDCProviderMetadata.parse(METADATA_CLIENT_SECRET_BASIC);
            metadata.setClientRegistrationTypes(List.of(ClientRegistrationType.EXPLICIT));
            metadata.setFederationRegistrationEndpointURI(
                new URI("http://localhost:" + webServer.getListeningPort() + "/register?r=ok"));

            register.register(configuration, metadata, new JWKSet(signingKey.toPublicJWK()));

            assertEquals("registeredClient", configuration.getClientId());
            assertTrue(Files.exists(secretFile));
            assertEquals("registeredSecret", Files.readString(secretFile));
        } finally {
            webServer.stop();
        }
    }

    @Test
    public void shouldPreserveConfigurationAndSecretFileWhenResponseTypesAreUnsupported() throws Exception {
        val secretFile = tmp.resolve("client-secret.txt");
        Files.writeString(secretFile, "existing");
        val configuration = new OidcConfiguration().setSecret("existing").setScope("openid");
        configuration.getFederation().setSecretExportFile(secretFile.toString());
        val metadata = Map.of("client_id", "client", "client_secret", "replacement", "scope", "openid email",
            "token_endpoint_auth_method", "client_secret_post", "response_types", List.of("device_code"));
        assertThrows(OidcException.class, () -> registerResponse(configuration, metadata));
        assertAll(
            () -> assertNull(configuration.getClientId()),
            () -> assertEquals("openid", configuration.getScope()),
            () -> assertNull(configuration.getClientAuthenticationMethod()),
            () -> assertEquals("existing", configuration.getSecret()),
            () -> assertEquals("existing", Files.readString(secretFile)));
    }

    @Test
    public void shouldPreserveTheConfigurationWhenTheSecretCannotBeExported() {
        val configuration = new OidcConfiguration().setSecret("existing");
        configuration.getFederation().setSecretExportFile(tmp.toString());
        assertThrows(TechnicalException.class,
            () -> registerResponse(configuration, Map.of("client_id", "client", "client_secret", "replacement")));
        assertNull(configuration.getClientId());
        assertEquals("existing", configuration.getSecret());
    }

    @Test
    public void shouldSelectHybridResponseTypeRegardlessOfComponentOrder() throws Exception {
        val configuration = new OidcConfiguration();
        val hybrid = ResponseType.parse("code id_token");
        val reversed = String.join(" ", List.of(hybrid.toString().split(" ")).reversed());
        registerResponse(configuration, Map.of("client_id", "client", "response_types", List.of("id_token", reversed)));
        assertEquals(hybrid, ResponseType.parse(configuration.getResponseType()));
    }

    @Test
    public void shouldReportMissingClientIdWithoutIncludingTheRegistrationResponse() throws Exception {
        val configuration = new OidcConfiguration();
        val metadata = new HashMap<String, Object>();
        metadata.put("client_id", null);
        metadata.put("client_secret", "example");
        val logger = (Logger) LoggerFactory.getLogger(FederationClientRegister.class);
        val previousLevel = logger.getLevel();
        val events = new ListAppender<ILoggingEvent>();
        events.start();
        logger.addAppender(events);
        try {
            logger.setLevel(Level.DEBUG);
            val exception = assertThrows(OidcException.class, () -> registerResponse(configuration, metadata));
            assertAll(
                () -> assertNull(configuration.getClientId()),
                () -> assertFalse(exception.getMessage().contains("eyJ")),
                () -> assertFalse(events.list.stream().anyMatch(event -> event.getFormattedMessage().contains("eyJ"))));
        } finally {
            logger.detachAppender(events);
            logger.setLevel(previousLevel);
            events.stop();
        }
    }

    private void registerResponse(final OidcConfiguration configuration, final Map<String, ?> rpMetadata) throws Exception {
        configuration.getFederation().setEntityId("https://rp.example.org");
        configuration.getFederation().setEntityConfigurationGenerator(Mockito.mock(EntityConfigurationGenerator.class));
        val signingKey = new RSAKeyGenerator(2048).keyID("registration-key").generate();
        val response = new HTTPResponse(201);
        response.setContent(buildRegistrationResponseJwt(signingKey, rpMetadata));
        val provider = OIDCProviderMetadata.parse(METADATA_CLIENT_SECRET_BASIC);
        provider.setClientRegistrationTypes(List.of(ClientRegistrationType.EXPLICIT));
        provider.setFederationRegistrationEndpointURI(URI.create("https://op.example.org/register"));
        try (val requests = Mockito.mockConstruction(HTTPRequest.class,
            (request, context) -> Mockito.when(request.send()).thenReturn(response))) {
            register.register(configuration, provider, new JWKSet(signingKey.toPublicJWK()));
            assertEquals(1, requests.constructed().size());
        }
    }

    private static String buildRegistrationResponseJwt(final JWK signingKey,
                                                       final String clientId,
                                                       final String clientSecret) {
        return buildRegistrationResponseJwt(signingKey, Map.of("client_id", clientId, "client_secret", clientSecret));
    }

    private static String buildRegistrationResponseJwt(final JWK signingKey, final Map<String, ?> rpMetadata) {
        val now = new Date();
        val claims = new JWTClaimsSet.Builder()
            .issuer("https://op.example.org")
            .subject("https://op.example.org")
            .audience("https://rp.example.org")
            .issueTime(now)
            .expirationTime(new Date(now.getTime() + 60_000))
            .claim("jwks", new JWKSet(signingKey.toPublicJWK()).toJSONObject())
            .claim("metadata", Map.of("openid_relying_party", rpMetadata))
            .build();
        return JwkHelper.buildSignedJwt(claims, signingKey, "explicit-registration-response+jwt");
    }
}
