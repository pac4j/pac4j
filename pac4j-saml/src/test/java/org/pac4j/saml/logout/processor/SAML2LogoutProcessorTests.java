package org.pac4j.saml.logout.processor;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.core.impl.LogoutRequestBuilder;
import org.pac4j.core.config.properties.KeystoreProperties;
import org.pac4j.core.config.properties.ResourceProperties;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.http.AutomaticFormPostAction;
import org.pac4j.core.exception.http.HttpAction;
import org.pac4j.core.exception.http.OkAction;
import org.pac4j.core.exception.http.WithLocationAction;
import org.pac4j.core.logout.LogoutType;
import org.pac4j.saml.client.SAML2Client;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.context.SAML2MessageContext;
import org.pac4j.saml.credentials.SAML2Credentials;
import org.pac4j.saml.metadata.SAML2InMemoryMetadataGenerator;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;
import org.springframework.core.io.ByteArrayResource;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the logout responses returned by the SAML client to the identity provider.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public class SAML2LogoutProcessorTests {

    @Test
    public void returnsTheCompleteSimpleSignResponseForm() {
        val client = newClient(SAMLConstants.SAML2_POST_SIMPLE_SIGN_BINDING_URI);
        val action = processLogoutRequest(client);
        assertEquals(OkAction.class, action.getClass());
        val form = ((OkAction) action).getContent();
        assertTrue(form.contains("name=\"SAMLResponse\""));
        assertTrue(form.contains("name=\"RelayState\" value=\"relay\""));
        assertTrue(form.contains("name=\"Signature\""));
        assertTrue(form.contains("name=\"SigAlg\""));
    }

    @Test
    public void sendsTheResponseWithAProcessorInstalledBeforeClientInitialization() {
        val client = newClient(SAMLConstants.SAML2_POST_BINDING_URI);
        client.setLogoutProcessor(new SAML2LogoutProcessor(client));
        val action = assertInstanceOf(AutomaticFormPostAction.class, processLogoutRequest(client));
        assertEquals("https://idp.example.org/logout", action.getUrl());
        assertEquals("relay", action.getData().get("RelayState"));
        assertTrue(action.getData().containsKey("SAMLResponse"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void keepsTheResponseBindingAndMetadataTogetherDuringReload(final boolean installBeforeInit) throws Exception {
        val metadataReady = new CountDownLatch(1);
        val finishReload = new CountDownLatch(1);
        val client = new SAML2Client(newConfiguration(SAMLConstants.SAML2_POST_BINDING_URI)) {
            @Override
            protected void initLogoutProcessor(final boolean forceReinit) {
                if (forceReinit) {
                    // The client has installed the new context provider but still uses the old processor.
                    metadataReady.countDown();
                    try {
                        assertTrue(finishReload.await(10, TimeUnit.SECONDS));
                    } catch (final InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new AssertionError(e);
                    }
                }
                super.initLogoutProcessor(forceReinit);
            }
        };
        client.setCallbackUrl("https://sp.example.org/callback");
        if (installBeforeInit) {
            client.setLogoutProcessor(new SAML2LogoutProcessor(client));
        }
        client.init();
        val signingProvider = client.getSignatureSigningParametersProvider();
        val originalProviderCalls = new AtomicInteger();
        client.setSignatureSigningParametersProvider(descriptor -> {
            originalProviderCalls.incrementAndGet();
            return signingProvider.build(descriptor);
        });
        val replacement = newConfiguration(SAMLConstants.SAML2_REDIRECT_BINDING_URI);
        try (val executor = Executors.newSingleThreadExecutor()) {
            val reload = executor.submit(() -> {
                client.setConfiguration(replacement);
                client.reinit();
            });
            try {
                assertTrue(metadataReady.await(10, TimeUnit.SECONDS));
                val form = assertInstanceOf(AutomaticFormPostAction.class, processLogoutRequest(client));
                assertEquals("https://idp.example.org/logout", form.getUrl());
                assertEquals(1, originalProviderCalls.get());
            } finally {
                finishReload.countDown();
            }
            reload.get(10, TimeUnit.SECONDS);
        }
        val redirect = assertInstanceOf(WithLocationAction.class, processLogoutRequest(client));
        assertTrue(redirect.getLocation().startsWith("https://idp.example.org/logout?"));
        assertEquals(1, originalProviderCalls.get());
    }

    private SAML2Client newClient(final String binding) {
        val client = new SAML2Client(newConfiguration(binding));
        client.setCallbackUrl("https://sp.example.org/callback");
        return client;
    }

    private SAML2Configuration newConfiguration(final String binding) {
        val metadata = """
            <EntityDescriptor xmlns="urn:oasis:names:tc:SAML:2.0:metadata" entityID="urn:pac4j:idp">
                <IDPSSODescriptor protocolSupportEnumeration="urn:oasis:names:tc:SAML:2.0:protocol">
                    <SingleLogoutService Binding="LOGOUT_BINDING" Location="https://idp.example.org/logout"/>
                    <SingleSignOnService Binding="urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST" Location="https://idp.example.org/login"/>
                </IDPSSODescriptor>
            </EntityDescriptor>
            """.replace("LOGOUT_BINDING", binding);
        val configuration = new SAML2Configuration(
            new KeystoreProperties("classpath:samlKeystore.jks")
                .setKeystorePassword("pac4j-demo-passwd").setPrivateKeyPassword("pac4j-demo-passwd"),
            new ResourceProperties().setResource(new ByteArrayResource(metadata.getBytes(StandardCharsets.UTF_8))));
        configuration.setMetadataGenerator(new SAML2InMemoryMetadataGenerator());
        configuration.setSpLogoutResponseBindingType(binding);
        configuration.setSpLogoutRequestSigned(true);
        return configuration;
    }

    private HttpAction processLogoutRequest(final SAML2Client client) {
        val ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
        val inbound = new SAML2MessageContext(ctx);
        val request = new LogoutRequestBuilder().buildObject();
        request.setID("_logout");
        inbound.getMessageContext().setMessage(request);
        inbound.getSAMLBindingContext().setRelayState("relay");
        return client.processLogout(ctx, new SAML2Credentials(LogoutType.FRONT, inbound));
    }
}
