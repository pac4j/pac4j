package org.pac4j.jee.saml.metadata;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.config.Config;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.saml.client.SAML2Client;
import org.pac4j.saml.metadata.SAML2MetadataResolver;

import java.io.PrintWriter;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.mockito.Mockito.*;

/**
 * Tests the SAML service provider metadata response.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
final class Saml2MetadataFilterTest {

    @Test
    void servesMetadataAsUtf8Xml() throws Exception {
        val metadata = """
            <EntityDescriptor xmlns="urn:oasis:names:tc:SAML:2.0:metadata" entityID="urn:example:sp">
                <Organization><OrganizationDisplayName xml:lang="ja">東京大学</OrganizationDisplayName></Organization>
            </EntityDescriptor>
            """;
        val client = mock(SAML2Client.class);
        when(client.getName()).thenReturn("campus");
        val resolver = mock(SAML2MetadataResolver.class);
        when(client.getServiceProviderMetadataResolver()).thenReturn(resolver);
        when(resolver.getMetadata()).thenReturn(metadata);
        val filter = new Saml2MetadataFilter().setClientName("campus");
        filter.setConfig(new Config(client));
        val response = mock(HttpServletResponse.class);
        val body = new ByteArrayOutputStream();
        when(response.getWriter()).thenReturn(new PrintWriter(body, false, StandardCharsets.UTF_8));

        filter.doFilter(mock(HttpServletRequest.class), response, null);

        val calls = inOrder(response);
        calls.verify(response).setContentType(HttpConstants.XML_CONTENT_TYPE);
        calls.verify(response).getWriter();
        assertArrayEquals(metadata.getBytes(StandardCharsets.UTF_8), body.toByteArray());
    }
}
