package org.pac4j.saml.util;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.saml.config.SAML2Configuration;
import org.springframework.core.io.UrlResource;

import java.net.HttpURLConnection;
import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Tests the Spring resource used to check IdP metadata.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class SAML2UrlResourceTests {

    @Test
    void comparesResourcesByUrl() throws Exception {
        val url = URI.create("https://example.org/metadata").toURL();
        val plain = new UrlResource(url);
        val resource = new SAML2UrlResource(url, new SAML2Configuration());
        assertEquals(plain, resource);
        assertEquals(resource, plain);
        assertEquals(plain.hashCode(), resource.hashCode());
        assertEquals(resource, new SAML2UrlResource(url, new SAML2Configuration()));
    }

    @Test
    void appliesConfiguredTimeoutsToTheMetadataConnection() throws Exception {
        val config = new SAML2Configuration();
        config.setIdentityProviderMetadataConnectTimeout(1500);
        config.setIdentityProviderMetadataReadTimeout(2700);
        val resource = new SAML2UrlResource(URI.create("https://example.org/metadata").toURL(), config);
        val connection = mock(HttpURLConnection.class);
        resource.customizeConnection(connection);
        verify(connection).setConnectTimeout(1500);
        verify(connection).setReadTimeout(2700);
    }
}
