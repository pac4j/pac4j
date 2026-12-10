package org.pac4j.saml.sso.artifact;

import lombok.val;
import net.shibboleth.shared.httpclient.HttpClientBuilder;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.http.message.BasicClassicHttpResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.opensaml.messaging.context.MessageContext;
import org.opensaml.messaging.decoder.MessageDecodingException;
import org.opensaml.messaging.pipeline.httpclient.BasicHttpClientMessagePipeline;
import org.opensaml.messaging.pipeline.httpclient.HttpClientMessagePipelineFactory;
import org.opensaml.saml.common.binding.impl.SAMLProtocolAndRoleHandler;
import org.opensaml.saml.common.messaging.context.SAMLArtifactContext;
import org.opensaml.saml.common.messaging.context.SAMLBindingContext;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.binding.artifact.SAML2ArtifactType0004Builder;
import org.opensaml.saml.saml2.binding.decoding.impl.HttpClientResponseSOAP11Decoder;
import org.opensaml.saml.saml2.binding.encoding.impl.HttpClientRequestSOAP11Encoder;
import org.opensaml.saml.saml2.core.Response;
import org.opensaml.saml.saml2.metadata.IDPSSODescriptor;
import org.pac4j.core.context.CallContext;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.metadata.SAML2IdentityProviderMetadataResolver;
import org.pac4j.saml.metadata.SAML2MetadataResolver;
import org.pac4j.saml.util.Configuration;
import org.pac4j.test.context.MockWebContext;

import java.io.IOException;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests artifact resolution with a local SOAP response and the OpenSAML codecs.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public class SAML2ArtifactBindingDecoderTests {

    private final CloseableHttpClient http = Mockito.mock(CloseableHttpClient.class);
    private SAML2ArtifactBindingDecoder decoder;

    @BeforeEach
    void setUp() throws Exception {
        val config = new SAML2Configuration();
        config.getIdentityProviderMetadata().setPath("classpath:testshib-providers.xml");
        val idp = new SAML2IdentityProviderMetadataResolver(config);
        val sp = Mockito.mock(SAML2MetadataResolver.class);
        Mockito.when(sp.getEntityId()).thenReturn("urn:example:sp");

        val source = new MessageContext();
        val artifactContext = source.ensureSubcontext(SAMLArtifactContext.class);
        artifactContext.setSourceEntityId("https://idp.testshib.org/idp/shibboleth");
        artifactContext.setSourceArtifactResolutionServiceEndpointIndex(2);
        val artifact = Objects.requireNonNull(new SAML2ArtifactType0004Builder().buildArtifact(source));
        val web = MockWebContext.create().addRequestParameter("SAMLart", artifact.base64Encode())
            .addRequestParameter("RelayState", "state");

        val provider = Mockito.mock(SOAPPipelineProvider.class);
        val builder = Mockito.mock(HttpClientBuilder.class);
        Mockito.when(provider.getHttpClientBuilder()).thenReturn(builder);
        Mockito.when(builder.buildClient()).thenReturn(http);
        val factory = Mockito.mock(HttpClientMessagePipelineFactory.class);
        Mockito.when(provider.getPipelineFactory()).thenReturn(factory);
        val pipeline = new BasicHttpClientMessagePipeline(new HttpClientRequestSOAP11Encoder(), new HttpClientResponseSOAP11Decoder());
        val peer = new SAMLProtocolAndRoleHandler();
        peer.setProtocol(SAMLConstants.SAML20P_NS);
        peer.setRole(IDPSSODescriptor.DEFAULT_ELEMENT_NAME);
        peer.initialize();
        pipeline.setInboundHandler(peer);
        Mockito.when(factory.newInstance()).thenReturn(pipeline);

        decoder = new SAML2ArtifactBindingDecoder(new CallContext(web, null), idp, sp, provider);
        decoder.setParserPool(Configuration.getParserPool());
        decoder.initialize();
    }

    @Test
    public void preservesRelayStateAndClosesTheClientAfterAnExchange() throws Exception {
        val response = new BasicClassicHttpResponse(200);
        response.setEntity(new StringEntity("""
            <env:Envelope xmlns:env="http://schemas.xmlsoap.org/soap/envelope/" xmlns:p="urn:oasis:names:tc:SAML:2.0:protocol">
              <env:Body><p:ArtifactResponse ID="_artifact" IssueInstant="2025-01-01T10:00:00Z" Version="2.0">
                <p:Status><p:StatusCode Value="urn:oasis:names:tc:SAML:2.0:status:Success"/></p:Status>
                <p:Response ID="_response" IssueInstant="2025-01-01T10:00:00Z" Version="2.0">
                  <p:Status><p:StatusCode Value="urn:oasis:names:tc:SAML:2.0:status:Success"/></p:Status>
                </p:Response>
              </p:ArtifactResponse></env:Body>
            </env:Envelope>
            """, ContentType.TEXT_XML));
        Mockito.when(http.executeOpen(Mockito.isNull(), Mockito.any(), Mockito.any())).thenReturn(response);
        decoder.decode();

        val context = decoder.getMessageContext();
        assertEquals("_response", assertInstanceOf(Response.class, context.getMessage()).getID());
        assertAll(
            () -> assertEquals("state", context.getSubcontext(SAMLBindingContext.class).getRelayState()),
            () -> Mockito.verify(http).close()
        );
    }

    @Test
    public void closesTheClientWhenTheExchangeFails() throws Exception {
        Mockito.when(http.executeOpen(Mockito.isNull(), Mockito.any(), Mockito.any())).thenThrow(new IOException("Unavailable"));
        assertThrows(MessageDecodingException.class, decoder::decode);
        Mockito.verify(http).close();
    }
}
