package org.pac4j.saml.metadata.keystore;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.github.tomakehurst.wiremock.WireMockServer;
import lombok.val;
import org.apache.commons.io.IOUtils;
import org.apache.hc.client5.http.HttpResponseException;
import org.apache.hc.client5.http.classic.HttpClient;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.message.BasicClassicHttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.crypto.CredentialProvider;
import org.pac4j.saml.crypto.KeyStoreCredentialProvider;
import org.pac4j.saml.exceptions.SAMLException;
import org.pac4j.saml.util.ConfigurationManager;
import org.pac4j.saml.util.DefaultConfigurationManager;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.time.Period;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * This is {@link SAML2HttpUrlKeystoreGeneratorTests}.
 *
 * @author Misagh Moayyed
 */
public class SAML2HttpUrlKeystoreGeneratorTests {
    @Test
    public void validatesBothPasswordsBeforeRetrieving() {
        val client = Mockito.mock(HttpClient.class);
        val configuration = configuration(client);
        val generator = new SAML2HttpUrlKeystoreGenerator(configuration);

        configuration.getKeystore().setKeystorePassword(null);
        val missingStorePassword = assertThrows(TechnicalException.class, generator::retrieve);
        assertEquals("keystorePassword cannot be blank", missingStorePassword.getMessage());
        configuration.getKeystore().setKeystorePassword("store-password").setPrivateKeyPassword(null);
        val missingKeyPassword = assertThrows(TechnicalException.class, generator::retrieve);
        assertEquals("privateKeyPassword cannot be blank", missingKeyPassword.getMessage());
        Mockito.verifyNoInteractions(client);
    }

    @Test
    public void validatesTheStorePasswordBeforeGenerating() {
        val client = Mockito.mock(HttpClient.class);
        val configuration = configuration(client);
        configuration.getKeystore().setKeystorePassword(null);
        val generator = new SAML2HttpUrlKeystoreGenerator(configuration);

        val failure = assertThrows(SAMLException.class, generator::generate);
        assertInstanceOf(TechnicalException.class, failure.getCause());
        assertEquals("keystorePassword cannot be blank", failure.getCause().getMessage());
        Mockito.verifyNoInteractions(client);
    }

    @Test
    public void releasesTheResponseAfterPosting() throws Exception {
        val client = Mockito.mock(HttpClient.class);
        val response = Mockito.spy(new BasicClassicHttpResponse(201));
        Mockito.when(client.execute(Mockito.any(HttpPost.class))).thenReturn(response);
        new SAML2HttpUrlKeystoreGenerator(configuration(client)).store(emptyKeystore(), null, null);
        Mockito.verify(response).close();
    }

    @Test
    public void reportsTheHttpStatusWhenKeystoreStorageFails() throws Exception {
        val client = Mockito.mock(HttpClient.class);
        val response = Mockito.spy(new BasicClassicHttpResponse(500));
        Mockito.when(client.execute(Mockito.any(HttpPost.class))).thenReturn(response);
        val configuration = configuration(client);
        configuration.getKeystore().setCertificateExpirationPeriod(Period.ofDays(1));
        val generator = new SAML2HttpUrlKeystoreGenerator(configuration);

        val failure = assertThrows(SAMLException.class, generator::generate);
        assertEquals(500, assertInstanceOf(HttpResponseException.class, failure.getCause()).getStatusCode());
        Mockito.verify(response).close();
    }

    @Test
    public void keepsThePostedKeystoreOutOfTraceLogs() throws Exception {
        val client = Mockito.mock(HttpClient.class);
        Mockito.when(client.execute(Mockito.any(HttpPost.class))).thenReturn(new BasicClassicHttpResponse(201));
        val logger = (Logger) LoggerFactory.getLogger(SAML2HttpUrlKeystoreGenerator.class);
        val previousLevel = logger.getLevel();
        val previousAdditive = logger.isAdditive();
        val events = new ListAppender<ILoggingEvent>();
        events.start();
        logger.addAppender(events);
        try {
            logger.setAdditive(false);
            logger.setLevel(Level.TRACE);
            new SAML2HttpUrlKeystoreGenerator(configuration(client)).store(emptyKeystore(), null, null);
            val post = ArgumentCaptor.forClass(HttpPost.class);
            Mockito.verify(client).execute(post.capture());
            val body = IOUtils.toString(post.getValue().getEntity().getContent(), StandardCharsets.UTF_8);
            assertFalse(body.isBlank());
            assertTrue(events.list.stream().noneMatch(event -> event.getFormattedMessage().contains(body)));
        } finally {
            logger.detachAppender(events);
            logger.setLevel(previousLevel);
            logger.setAdditive(previousAdditive);
            events.stop();
        }
    }

    private static SAML2Configuration configuration(final HttpClient client) {
        val configuration = new SAML2Configuration();
        configuration.setHttpClient(client);
        configuration.getKeystore().setPath("http://localhost/keystore")
            .setKeystorePassword("store-password").setPrivateKeyPassword("key-password");
        return configuration;
    }

    private static KeyStore emptyKeystore() throws Exception {
        val keystore = KeyStore.getInstance("JKS");
        keystore.load(null, null);
        return keystore;
    }

    @ParameterizedTest
    @ValueSource(ints = {200, 405, 501})
    public void verifyKeystoreGeneration(final int postStatus) throws Exception {
        final ConfigurationManager mgr = new DefaultConfigurationManager();
        mgr.configure();

        val wireMockServer = new WireMockServer(8085);
        try {
            wireMockServer.stubFor(
                post(urlPathEqualTo("/keystore"))
                    .willReturn(aResponse()
                        .withStatus(postStatus)
                        .withHeader("Content-Type", ContentType.TEXT_PLAIN.getMimeType())));

            val restBody = IOUtils.toString(
                new ClassPathResource("dummy-keystore.txt").getInputStream(), StandardCharsets.UTF_8);

            wireMockServer.stubFor(
                get(urlPathEqualTo("/keystore"))
                    .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", ContentType.TEXT_PLAIN.getMimeType())
                        .withBody(restBody)));
            wireMockServer.start();

            val configuration = new SAML2Configuration();
            configuration.getKeystore().setCertificateSignatureAlg("SHA256withRSA")
                .setForceKeystoreGeneration(true)
                .setPath("http://localhost:8085/keystore")
                .setKeystorePassword("pac4j")
                .setPrivateKeyPassword("pac4j");
            configuration.getServiceProviderMetadata().setResource(new FileSystemResource("target/out.xml"));
            configuration.getIdentityProviderMetadata().setResource(new ClassPathResource("idp-metadata.xml"));
            configuration.init();

            final CredentialProvider provider = new KeyStoreCredentialProvider(configuration);
            assertNotNull(provider.getCredentialResolver());
            assertNotNull(provider.getCredential());
            assertNotNull(provider.getKeyInfo());
            wireMockServer.verify(postRequestedFor(urlPathEqualTo("/keystore")));
            wireMockServer.verify(getRequestedFor(urlPathEqualTo("/keystore")));
        } finally {
            wireMockServer.stop();
        }
    }
}
