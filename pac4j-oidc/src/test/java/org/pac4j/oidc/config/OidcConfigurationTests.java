package org.pac4j.oidc.config;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.nimbusds.jose.util.DefaultResourceRetriever;
import com.nimbusds.jose.util.ResourceRetriever;
import com.nimbusds.oauth2.sdk.auth.ClientAuthenticationMethod;
import com.nimbusds.oauth2.sdk.http.HTTPRequest;
import com.nimbusds.oauth2.sdk.http.HTTPResponse;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.http.interceptor.HttpInterceptor;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.oidc.client.OidcClient;
import org.pac4j.oidc.exceptions.OidcConfigurationException;
import org.pac4j.oidc.metadata.IOidcOpMetadataResolver;
import org.pac4j.oidc.metadata.OidcOpMetadataResolver;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.util.TestsConstants;
import org.slf4j.LoggerFactory;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLSocketFactory;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests {@link OidcConfiguration}.
 *
 * @author Jerome LELEU
 * @since 6.4.0
 */
@SuppressWarnings("PMD.TooManyStaticImports")
public class OidcConfigurationTests implements TestsConstants {

    private OidcConfiguration config;

    @BeforeEach
    public void setUp() {
        config = new OidcConfiguration();
        config.setClientId(KEY);
        config.setDiscoveryURI("classpath:oidc-config-provider.json");
        config.setAllowUnsignedIdTokens(true);
        config.setOidcClient(mock(OidcClient.class));
    }

    @Test
    public void testHttpSettingsAreAppliedBeforeTheHttpInterceptor() throws Exception {
        config.setConnectTimeout(1234);
        config.setReadTimeout(5678);
        val ssl = (SSLSocketFactory) SSLSocketFactory.getDefault();
        val hostnameVerifier = mock(HostnameVerifier.class);
        config.setSslSocketFactory(ssl);
        config.setHostnameVerifier(hostnameVerifier);
        val request = new HTTPRequest(
            HTTPRequest.Method.POST, new URI("https://op.example/token"));
        val ctx = new CallContext(null, null);
        config.setHttpInterceptor((configuredRequest, callContext) -> {
            val configured = (HTTPRequest) configuredRequest;
            assertSame(ctx, callContext);
            // the HTTP settings are already applied and can be overridden
            assertEquals(5678, configured.getReadTimeout());
            configured.setReadTimeout(9999);
            configured.setHeader("X-Test", "configured");
        });
        config.configureHttpRequest(request, ctx);
        assertEquals(1234, request.getConnectTimeout());
        assertEquals(9999, request.getReadTimeout());
        assertSame(ssl, request.getSSLSocketFactory());
        assertSame(hostnameVerifier, request.getHostnameVerifier());
        assertEquals("configured", request.getHeaderMap().get("X-Test").get(0));

        config.setHttpInterceptor(null);
        val untouched = new HTTPRequest(HTTPRequest.Method.POST, new URI("https://op.example/token"));
        config.configureHttpRequest(untouched, ctx);
        assertEquals(5678, untouched.getReadTimeout());
        assertNull(untouched.getHeaderMap().get("X-Test"));
    }

    @Test
    public void testSendSendsAgainOnceWhenTheHttpInterceptorAsksForIt() throws Exception {
        val request = mock(HTTPRequest.class);
        val refused = new HTTPResponse(400);
        val accepted = new HTTPResponse(200);
        when(request.send()).thenReturn(refused, accepted, refused);
        val ctx = new CallContext(null, null);
        val handled = new ArrayList<Object>();
        config.setHttpInterceptor(new HttpInterceptor() {
            @Override
            public void configureRequest(final Object configured, final CallContext callContext) {
                ((HTTPRequest) configured).setHeader("X-Test", "configured");
            }

            @Override
            public boolean handleResponse(final Object handledRequest, final Object response, final CallContext callContext) {
                assertSame(request, handledRequest);
                assertSame(ctx, callContext);
                handled.add(response);
                return true;
            }
        });

        // sent again once, even if the interceptor asks for more
        val logger = (Logger) LoggerFactory.getLogger("PROTOCOL_MESSAGE.OIDC");
        val previousLevel = logger.getLevel();
        val appender = new ListAppender<ILoggingEvent>();
        appender.start();
        logger.addAppender(appender);
        try {
            logger.setLevel(Level.DEBUG);
            assertSame(accepted, config.send(request, ctx));
            assertEquals(1, appender.list.stream().filter(event -> event.getLevel() == Level.DEBUG)
                .map(ILoggingEvent::getFormattedMessage).filter(">>> OpenID provider Resending HTTP request"::equals).count());
        } finally {
            logger.detachAppender(appender);
            logger.setLevel(previousLevel);
            appender.stop();
        }
        assertEquals(List.of(refused, accepted), handled);
        verify(request, times(2)).setHeader("X-Test", "configured");
        verify(request, times(2)).send();

        config.setHttpInterceptor((configured, callContext) -> { });
        assertSame(refused, config.send(request, ctx));
        config.setHttpInterceptor(null);
        when(request.send()).thenReturn(accepted);
        assertSame(accepted, config.send(request, ctx));
        verify(request, times(4)).send();
    }

    @Test
    public void testToString() {
        config = new OidcConfiguration();
        val client = new OidcClient(config);
        assertNotNull(client.toString());
        assertNotNull(config.toString());
    }

    @Test
    public void testOk() {
        config.init();

        assertEquals("OidcResourceRetriever", config.getResourceRetriever().getClass().getSimpleName());
        assertTrue(config.getOpMetadataResolver() instanceof OidcOpMetadataResolver);
        assertEquals("code", config.getResponseType());
        assertFalse(config.isDisablePkce());
    }


    @Test
    public void testOkNoDiscoveryURIButProviderMetadataResolver() {
        config.setDiscoveryURI(null);
        val resolver = mock(IOidcOpMetadataResolver.class);
        config.setOpMetadataResolver(resolver);

        config.init();

        assertEquals("OidcResourceRetriever", config.getResourceRetriever().getClass().getSimpleName());
        assertEquals(resolver, config.getOpMetadataResolver());
        assertEquals("code", config.getResponseType());
        assertFalse(config.isDisablePkce());
    }

    @Test
    public void testReinitKeepsConfiguredComponentsWithoutDiscoveryUri() {
        val resolver = mock(IOidcOpMetadataResolver.class);
        val retriever = mock(ResourceRetriever.class);
        config.setDiscoveryURI(null).setOpMetadataResolver(resolver).setResourceRetriever(retriever);
        config.init();
        config.reinit();
        assertSame(resolver, config.getOpMetadataResolver());
        assertSame(retriever, config.getResourceRetriever());
    }

    @Test
    public void testReinitRefreshesDefaultsUntilReplaced(@TempDir final Path directory) throws IOException {
        val metadata = Files.writeString(directory.resolve("provider.json"), """
            {
              "issuer": "https://op.example/{tenantid}",
              "authorization_endpoint": "https://op.example/authorize",
              "token_endpoint": "https://op.example/token",
              "jwks_uri": "https://op.example/keys",
              "response_types_supported": ["code"],
              "subject_types_supported": ["public"],
              "id_token_signing_alg_values_supported": ["RS256"]
            }
            """);
        val azure = new AzureAd2OidcConfiguration();
        azure.setDiscoveryURI(metadata.toString()).setClientId(KEY).setOidcClient(mock(OidcClient.class));
        azure.init();
        val resolver = azure.getOpMetadataResolver();
        assertNotNull(resolver.getTokenValidator());
        azure.setConnectTimeout(2500);
        azure.reinit();
        assertNotSame(resolver, azure.getOpMetadataResolver());
        assertEquals(2500, ((DefaultResourceRetriever) azure.getResourceRetriever()).getConnectTimeout());

        val customResolver = mock(IOidcOpMetadataResolver.class);
        val customRetriever = new DefaultResourceRetriever();
        azure.setOpMetadataResolver(customResolver).setResourceRetriever(customRetriever);
        azure.reinit();
        assertSame(customResolver, azure.getOpMetadataResolver());
        assertSame(customRetriever, azure.getResourceRetriever());
    }

    @Test
    public void testPrivateKeyJwtMethodComparedByValue() {
        config.setDisablePkce(true).setClientAuthenticationMethod(new ClientAuthenticationMethod("private_key_jwt"));
        config.setOpMetadataResolver(mock(IOidcOpMetadataResolver.class));
        config.init();
        assertTrue(config.isInitialized());
    }

    @Test
    public void testExplicitLogoutUrlDoesNotRequireProviderMetadata() {
        val resolver = mock(IOidcOpMetadataResolver.class);
        when(resolver.load()).thenThrow(new IllegalStateException("Provider unavailable"));
        config.setOpMetadataResolver(resolver).setLogoutUrl("https://op.example/logout");
        assertEquals("https://op.example/logout", config.findLogoutUrl());
        verify(resolver, never()).load();
    }

    @Test
    public void testConfigurationCanBeInitializedBeforeAttachingClient() {
        config.setOpMetadataResolver(mock(IOidcOpMetadataResolver.class)).setOidcClient(null);
        config.init();
        assertTrue(config.isInitialized());
    }

    @Test
    public void testAddCustomParamAfterSet() {
        config.setCustomParams(Map.of("display", "popup")).addCustomParam("prompt", "none");
        assertEquals(Map.of("display", "popup", "prompt", "none"), config.getCustomParams());
    }

    @Test
    void testCustomParamsRemainReadableDuringAnUpdate() throws InterruptedException {
        val source = new ConcurrentHashMap<>(Map.of("display", "popup"));
        config.setCustomParams(source);
        val context = new OidcConfigurationContext(MockWebContext.create(), config);
        val entries = context.getCustomParams().entrySet().iterator();
        Thread.startVirtualThread(() -> config.addCustomParam("prompt", "none")).join();

        assertEquals(Map.entry("display", "popup"), entries.next());
        assertEquals("none", context.getCustomParams().get("prompt"));
        assertFalse(source.containsKey("prompt"));
    }

    @Test
    void testAzureDiscoveryFallsBackToTenantForBlankUris() {
        val azure = new AzureAd2OidcConfiguration("example");
        val expected = "https://login.microsoftonline.com/example/v2.0/.well-known/openid-configuration";
        azure.setDiscoveryURI(Pac4jConstants.EMPTY_STRING);
        assertEquals(expected, azure.getDiscoveryURI());
        azure.setDiscoveryURI("  ");
        assertEquals(expected, azure.getDiscoveryURI());
        azure.setDiscoveryURI("https://op.example.org/discovery");
        assertEquals("https://op.example.org/discovery", azure.getDiscoveryURI());
    }

    @Test
    public void testKeycloakDiscoveryWithTrailingSlash() {
        val keycloak = new KeycloakOidcConfiguration("realm", "https://op.example/auth/");
        assertEquals("https://op.example/auth/realms/realm/.well-known/openid-configuration", keycloak.getDiscoveryURI());
    }

    @Test
    public void testBadResponseType() {
        config.setResponseType("direct");

        val e = assertThrows(OidcConfigurationException.class, () -> {
            config.init();
        });
        assertEquals("Unsupported responseType: direct", e.getMessage());
    }

    @Test
    public void testMissingTrustAnchorsInFederation() {
        config.setDiscoveryURI(null);
        config.getFederation().setTargetOp(VALUE);

        val e = assertThrows(OidcConfigurationException.class, () -> {
            config.init();
        });
        assertEquals("No trust anchors defined", e.getMessage());
    }

    @Test
    public void testMissingClientId() {
        config.setClientId(null);

        val e = assertThrows(TechnicalException.class, () -> {
            config.init();
        });
        assertEquals("clientId cannot be blank", e.getMessage());
    }

    @Test
    public void testSecretMandatoryWhenPkceNotDisabledAndNotImplicitFlow() {
        config.setDisablePkce(true);
        config.setResponseType("code");

        val e = assertThrows(TechnicalException.class, () -> {
            config.init();
        });
        assertEquals("secret cannot be blank", e.getMessage());
    }

    @Test
    public void testNoUnsignedTokensWithImplicit() {
        config.setResponseType("id_token");

        val e = assertThrows(TechnicalException.class, () -> {
            config.init();
        });
        assertEquals("Unsigned ID tokens are not allowed: they must be explicitly enabled on client side and " +
            "the response_type used must return no ID Token from the authorization endpoint", e.getMessage());
    }

    @Test
    public void testDiscoveryURIMandatory() {
        config.setDiscoveryURI(null);

        val e = assertThrows(OidcConfigurationException.class, () -> {
            config.init();
        });
        assertEquals("You must define either the discovery URL or directly the provider metadata resolver or " +
            "the federation target entity (and the appropriate trust anchors)", e.getMessage());
    }

    @Test
    public void testOkSecretNotMandatoryWhenPkceNotDisabledAndNotImplicitFlowAndPrivateKeyJwt() {
        config.setDisablePkce(true);
        config.setResponseType("code");
        config.setClientAuthenticationMethod(ClientAuthenticationMethod.PRIVATE_KEY_JWT);

        config.init();
    }
}
