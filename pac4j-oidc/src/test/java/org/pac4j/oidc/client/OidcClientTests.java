package org.pac4j.oidc.client;

import com.nimbusds.jose.util.DefaultResourceRetriever;
import com.nimbusds.jose.util.ResourceRetriever;
import com.nimbusds.oauth2.sdk.AccessTokenResponse;
import com.nimbusds.oauth2.sdk.token.BearerAccessToken;
import com.nimbusds.oauth2.sdk.token.RefreshToken;
import com.nimbusds.oauth2.sdk.token.Tokens;
import com.nimbusds.openid.connect.sdk.federation.registration.ClientRegistrationType;
import com.nimbusds.openid.connect.sdk.op.OIDCProviderMetadata;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.config.Config;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.SessionKeyCredentials;
import org.pac4j.core.logout.LogoutType;
import org.pac4j.core.logout.handler.SessionLogoutHandler;
import org.pac4j.oidc.authorization.generator.KeycloakRolesAuthorizationGenerator;
import org.pac4j.oidc.config.AzureAd2OidcConfiguration;
import org.pac4j.oidc.config.KeycloakOidcConfiguration;
import org.pac4j.oidc.config.OidcConfiguration;
import org.pac4j.oidc.credentials.OidcCredentials;
import org.pac4j.oidc.exceptions.OidcConfigurationException;
import org.pac4j.oidc.federation.config.OidcFederationProperties;
import org.pac4j.oidc.federation.entity.DefaultEntityConfigurationGenerator;
import org.pac4j.oidc.federation.entity.EntityConfigurationGenerator;
import org.pac4j.oidc.logout.processor.OidcLogoutProcessor;
import org.pac4j.oidc.metadata.IOidcOpMetadataResolver;
import org.pac4j.oidc.metadata.registration.FederationClientRegister;
import org.pac4j.oidc.profile.OidcProfile;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import java.net.URI;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests OIDC client initialization, federation defaults and session profile renewal.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class OidcClientTests {

    private static final String CALLBACK = "https://rp.example.org/callback";

    @Test
    void usesTheSessionLogoutHandlerConfiguredAfterClientInit() {
        val oidc = new OidcConfiguration().setClientId("application");
        oidc.setOpMetadataResolver(mock(IOidcOpMetadataResolver.class));
        val client = new OidcClient(oidc);
        client.setCallbackUrl(CALLBACK);
        client.init();

        val handler = mock(SessionLogoutHandler.class);
        new Config(client).setSessionLogoutHandler(handler);
        val ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
        client.processLogout(ctx, new SessionKeyCredentials(LogoutType.BACK, "session"));
        verify(handler).destroySession(ctx, "session");
    }

    @Test
    void usesTheHandlerExplicitlyPassedToTheLogoutProcessor() {
        val oidc = new OidcConfiguration().setClientId("application");
        oidc.setOpMetadataResolver(mock(IOidcOpMetadataResolver.class));
        val client = new OidcClient(oidc);
        client.setCallbackUrl(CALLBACK);
        val handler = mock(SessionLogoutHandler.class);
        client.setLogoutProcessor(new OidcLogoutProcessor(oidc, handler));
        val configured = mock(SessionLogoutHandler.class);
        new Config(client).setSessionLogoutHandler(configured);

        val ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
        client.processLogout(ctx, new SessionKeyCredentials(LogoutType.FRONT, "session"));
        verify(handler).destroySession(ctx, "session");
        verifyNoInteractions(configured);
    }

    @Test
    void installsTheDefaultEntityGeneratorWhenSettingTheConfiguration() {
        val client = new OidcClient();
        val config = new OidcConfiguration();
        client.setConfiguration(config);
        assertInstanceOf(DefaultEntityConfigurationGenerator.class, config.getFederation().getEntityConfigurationGenerator());
        val custom = mock(EntityConfigurationGenerator.class);
        config.getFederation().setEntityConfigurationGenerator(custom);
        client.setConfiguration(config);
        assertSame(custom, config.getFederation().getEntityConfigurationGenerator());
    }

    @Test
    void automaticFederationRegistrationUsesTheCallbackAsTheDefaultEntityId() {
        val metadata = mock(OIDCProviderMetadata.class);
        when(metadata.getClientRegistrationTypes()).thenReturn(List.of(ClientRegistrationType.AUTOMATIC));
        val config = new OidcConfiguration() {
            @Override
            protected IOidcOpMetadataResolver createNewOpMetadataResolver() {
                new FederationClientRegister().register(this, metadata, null);
                return mock(IOidcOpMetadataResolver.class);
            }
        };
        config.getFederation().setTargetOp("https://op.example.org");
        val client = new OidcClient(config);
        client.setCallbackUrl(CALLBACK);
        client.init();
        assertEquals(CALLBACK, config.getClientId());
    }

    @Test
    void keepsExplicitFederationIdentifiersOnInitializationFailure() {
        val config = new OidcConfiguration().setClientId("application").setResponseType("invalid");
        config.getFederation().setEntityId("https://rp.example.org/entity");
        val client = new OidcClient(config);
        client.setCallbackUrl(CALLBACK);

        assertThrows(OidcConfigurationException.class, client::init);
        assertEquals("https://rp.example.org/entity", config.getFederation().getEntityId());
        assertEquals("application", config.getClientId());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void retriesFederationRegistrationWithTheUpdatedCallback(final boolean failAfterRegistration) {
        val metadata = mock(OIDCProviderMetadata.class);
        when(metadata.getClientRegistrationTypes()).thenReturn(List.of(ClientRegistrationType.AUTOMATIC));
        val config = new OidcConfiguration() {
            @Override
            protected IOidcOpMetadataResolver createNewOpMetadataResolver() {
                new FederationClientRegister().register(this, metadata, null);
                if (failAfterRegistration && CALLBACK.equals(getClientId())) {
                    throw new OidcConfigurationException("Metadata resolution failed after registration");
                }
                return mock(IOidcOpMetadataResolver.class);
            }
        };
        config.getFederation().setTargetOp("https://op.example.org");
        if (!failAfterRegistration) {
            config.setResponseType("invalid");
        }
        val client = new OidcClient(config);
        client.setCallbackUrl(CALLBACK);
        assertThrows(OidcConfigurationException.class, client::init);
        assertNull(config.getFederation().getEntityId());
        assertNull(config.getClientId());

        val updatedCallback = "https://rp.example.org/updated";
        config.setResponseType("code");
        client.setCallbackUrl(updatedCallback);
        client.reinit();
        assertEquals(updatedCallback, config.getFederation().getEntityId());
        assertEquals(updatedCallback, config.getClientId());
    }

    @Test
    void keepsTheDefaultAndIndependentKeycloakRoleGeneratorsInOrderOnReinit() {
        val config = mock(KeycloakOidcConfiguration.class);
        when(config.getFederation()).thenReturn(new OidcFederationProperties());
        when(config.getClientId()).thenReturn("application");
        val client = new KeycloakOidcClient(config);
        client.setCallbackUrl(CALLBACK);
        val otherResource = new KeycloakRolesAuthorizationGenerator(config).setClientId("reporting");
        client.addAuthorizationGenerator(otherResource);
        client.init();
        val defaults = assertInstanceOf(KeycloakRolesAuthorizationGenerator.class, client.getAuthorizationGenerators().getLast());
        assertNotSame(otherResource, defaults);
        assertEquals("application", defaults.getClientId());

        when(config.getClientId()).thenReturn("renamed");
        client.reinit();
        assertEquals(List.of(otherResource, defaults), client.getAuthorizationGenerators());
        assertEquals("renamed", defaults.getClientId());
        assertEquals("reporting", otherResource.getClientId());
    }

    @Test
    void appliesAzureResourceTimeoutsOnInitAndReinit() {
        val config = new AzureAd2OidcConfiguration();
        config.setClientId("application");
        config.setOpMetadataResolver(mock(IOidcOpMetadataResolver.class));
        config.setConnectTimeout(1200).setReadTimeout(3400);
        val client = new AzureAd2Client(config);
        client.setCallbackUrl(CALLBACK);
        client.init();
        val initial = assertInstanceOf(DefaultResourceRetriever.class, config.getResourceRetriever());
        assertEquals(1200, initial.getConnectTimeout());
        assertEquals(3400, initial.getReadTimeout());

        config.setConnectTimeout(2500).setReadTimeout(4200);
        client.reinit();
        val updated = assertInstanceOf(DefaultResourceRetriever.class, config.getResourceRetriever());
        assertEquals(2500, updated.getConnectTimeout());
        assertEquals(4200, updated.getReadTimeout());
    }

    @Test
    void keepsAnExplicitAzureResourceRetriever() {
        val config = new AzureAd2OidcConfiguration();
        config.setClientId("application");
        config.setOpMetadataResolver(mock(IOidcOpMetadataResolver.class));
        val retriever = mock(ResourceRetriever.class);
        config.setResourceRetriever(retriever);
        val client = new AzureAd2Client(config);
        client.setCallbackUrl(CALLBACK);
        client.init();
        assertSame(retriever, config.getResourceRetriever());
        client.reinit();
        assertSame(retriever, config.getResourceRetriever());
    }

    @Test
    void renewsAStoredProfileOnTheFirstRequest() throws Exception {
        val config = spy(new OidcConfiguration());
        config.setClientId("application");
        val metadata = mock(OIDCProviderMetadata.class);
        when(metadata.getTokenEndpointURI()).thenReturn(URI.create("https://op.example.org/token"));
        val resolver = mock(IOidcOpMetadataResolver.class);
        when(resolver.load()).thenReturn(metadata);
        config.setOpMetadataResolver(resolver);
        val tokenResponse = new AccessTokenResponse(new Tokens(new BearerAccessToken("renewed"), null)).toHTTPResponse();
        doReturn(tokenResponse).when(config).send(any(), any());

        val client = new OidcClient(config);
        client.setCallbackUrl(CALLBACK);
        client.setProfileCreator((context, credentials) -> {
            val renewed = new OidcProfile();
            renewed.setAccessToken(((OidcCredentials) credentials).toAccessToken());
            return Optional.of(renewed);
        });
        val profile = new OidcProfile();
        profile.setRefreshToken(new RefreshToken("stored"));
        val ctx = new CallContext(MockWebContext.create(), new MockSessionStore());

        val renewed = (OidcProfile) client.renewUserProfile(ctx, profile).orElseThrow();
        assertEquals("renewed", renewed.getAccessToken().getValue());
    }
}
