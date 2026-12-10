package org.pac4j.saml.metadata.s3;

import lombok.val;
import net.shibboleth.shared.resolver.CriteriaSet;
import net.shibboleth.shared.xml.XMLParserException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opensaml.core.criterion.EntityIdCriterion;
import org.opensaml.saml.metadata.resolver.impl.AbstractMetadataResolver;
import org.opensaml.xmlsec.signature.support.SignatureValidator;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.exceptions.SAMLException;
import org.pac4j.saml.util.DefaultConfigurationManager;
import org.pac4j.test.util.TestsConstants;
import org.springframework.core.io.ClassPathResource;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.SdkHttpResponse;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.paginators.ListBucketsIterable;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * This is {@link SAML2S3MetadataGeneratorTests}.
 *
 * @author Misagh Moayyed
 * @since 6.0.4
 */
public class SAML2S3MetadataGeneratorTests implements TestsConstants {
    private static final String ENTITY_ID = "org:pac4j:example";

    private S3Client client;
    private final SAML2Configuration configuration = new SAML2Configuration();

    @BeforeEach
    public void setUp() throws Exception {
        client = getClient();
        var metadataGenerator = new SAML2S3MetadataGenerator(client, ENTITY_ID);
        var mgr = new DefaultConfigurationManager();
        mgr.configure();

        configuration.getKeystore().setPath("classpath:samlKeystore.jks")
            .setKeystorePassword("pac4j-demo-passwd")
            .setPrivateKeyPassword("pac4j-demo-passwd");
        configuration.setSignMetadata(true);
        configuration.setServiceProviderEntityId(ENTITY_ID);
        configuration.getIdentityProviderMetadata().setResource(new ClassPathResource("idp-metadata.xml"));
        configuration.setMetadataGenerator(metadataGenerator);
        configuration.init();
    }

    private static S3Client getClient() {
        var client = mock(S3Client.class);
        var response = ListBucketsResponse.builder().build();
        when(client.listBuckets(any(ListBucketsRequest.class))).thenReturn(response);
        when(client.listBucketsPaginator(any(ListBucketsRequest.class)))
            .thenAnswer(invocation -> new ListBucketsIterable(client, invocation.getArgument(0, ListBucketsRequest.class)));
        when(client.createBucket(any(CreateBucketRequest.class))).thenReturn(CreateBucketResponse.builder().build());

        var sdkResponse = SdkHttpResponse.builder().statusCode(200).build();
        when(client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
            .thenReturn(PutObjectResponse.builder().applyMutation(r -> r.sdkHttpResponse(sdkResponse)).build());

        when(client.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(
            ListObjectsV2Response.builder()
                .contents(S3Object.builder().key(UUID.randomUUID().toString()).build())
                .build());
        return client;
    }

    @Test
    public void buildsMetadataForTheConstructorEntityId() throws Exception {
        val generator = new SAML2S3MetadataGenerator(client, ENTITY_ID);
        val entity = generator.buildEntityDescriptor();
        assertEquals(ENTITY_ID, entity.getEntityID());
        assertTrue(generator.storeMetadata(generator.getMetadata(entity), false));
        generator.setEntityId("urn:pac4j:another");
        val other = generator.getMetadata(generator.buildEntityDescriptor());
        assertThrows(SAMLException.class, () -> generator.storeMetadata(other, false));
    }

    @Test
    public void readsSignedMetadataFromItsKnownKey() throws Exception {
        val generator = configuration.toMetadataGenerator();
        val entity = generator.buildEntityDescriptor();
        val body = new ByteArrayInputStream(generator.getMetadata(entity).getBytes(StandardCharsets.UTF_8));
        val response = new ResponseInputStream<>(GetObjectResponse.builder().build(), body);
        val request = GetObjectRequest.builder().bucket(SAML2S3MetadataGenerator.BUCKET_NAME_PREFIX).key(ENTITY_ID).build();
        when(client.getObject(request)).thenReturn(response);

        val stored = generator.buildMetadataResolver().resolveSingle(new CriteriaSet(new EntityIdCriterion(ENTITY_ID)));
        assertNotNull(stored);
        assertEquals(entity.getID(), stored.getID());
        SignatureValidator.validate(stored.getSignature(), configuration.getCredentialProvider().getCredential());
        verify(client).getObject(request);
    }

    @Test
    public void retrievesWithoutListingObjects() throws Exception {
        val metadata = new ClassPathResource("sample-sp-metadata.xml").getContentAsByteArray();
        val body = spy(new ByteArrayInputStream(metadata));
        val stream = new ResponseInputStream<>(GetObjectResponse.builder().build(), body);
        when(client.getObject(any(GetObjectRequest.class))).thenReturn(stream);
        new SAML2S3MetadataGenerator(client, ENTITY_ID).buildMetadataResolver();
        verify(client, never()).listObjectsV2(any(ListObjectsV2Request.class));
        verify(body, atLeastOnce()).close();
    }

    @Test
    public void closesTheResponseWhenTheResolverHookFails() throws Exception {
        val body = mock(InputStream.class);
        val stream = new ResponseInputStream<>(GetObjectResponse.builder().build(), body);
        when(client.getObject(any(GetObjectRequest.class))).thenReturn(stream);
        val generator = new SAML2S3MetadataGenerator(client, ENTITY_ID) {
            @Override
            protected AbstractMetadataResolver buildMetadataResolver(final ResponseInputStream<GetObjectResponse> response)
                throws IOException {
                throw new IOException("Cannot read metadata");
            }
        };
        assertThrows(IOException.class, generator::createMetadataResolver);
        verify(body).close();
    }

    @Test
    public void locatesAnExistingBucketOnTheNextPage() throws Exception {
        val name = SAML2S3MetadataGenerator.BUCKET_NAME_PREFIX;
        val firstPage = ListBucketsResponse.builder().buckets(Bucket.builder().name(name + "-archive").build())
            .continuationToken("next-page").build();
        val lastPage = ListBucketsResponse.builder().buckets(Bucket.builder().name(name).build()).build();
        when(client.listBuckets(any(ListBucketsRequest.class))).thenReturn(firstPage, lastPage);

        val generator = configuration.toMetadataGenerator();
        assertTrue(generator.storeMetadata(generator.getMetadata(generator.buildEntityDescriptor()), false));
        verify(client).listBuckets(argThat((ListBucketsRequest request) -> request.maxBuckets() != null
            && "next-page".equals(request.continuationToken())));
        verify(client, never()).createBucket(any(CreateBucketRequest.class));
    }

    @Test
    public void testMetadata() throws Exception {
        var metadataGenerator = configuration.toMetadataGenerator();
        val entity = metadataGenerator.buildEntityDescriptor();
        assertNotNull(entity);
        var metadata = metadataGenerator.getMetadata(entity);
        assertNotNull(metadata);

        assertTrue(metadataGenerator.storeMetadata(metadata, true));
        val body = spy(new ByteArrayInputStream(new byte[0]));
        val response = new ResponseInputStream<>(GetObjectResponse.builder().build(), body);
        when(client.getObject(any(GetObjectRequest.class))).thenReturn(response);
        assertThrows(XMLParserException.class, metadataGenerator::buildMetadataResolver);
        verify(body).close();
    }
}
