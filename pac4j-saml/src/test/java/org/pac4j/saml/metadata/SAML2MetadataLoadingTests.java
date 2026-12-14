package org.pac4j.saml.metadata;

import com.sun.net.httpserver.HttpServer;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.saml.config.SAML2Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileUrlResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests loading identity provider metadata from local files and HTTP resources.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public class SAML2MetadataLoadingTests {

    private final ClassPathResource metadata = new ClassPathResource("idp-metadata.xml");

    @Test
    public void selectsTheIdentityProviderOnFirstAccess() {
        assertEquals("mmoayyed.example.net", resolver(metadata).getEntityId());
    }

    @Test
    public void loadsAFileUrlResource() throws Exception {
        val resolver = resolver(new FileUrlResource(metadata.getURL()));
        resolver.resolve();
        assertEquals("mmoayyed.example.net", resolver.getEntityId());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    public void loadsMetadataWhenTheServerHonorsOrIgnoresRanges(final boolean honorsRanges) throws Exception {
        val bytes = metadata.getContentAsByteArray();
        val ranges = new AtomicInteger();
        val fullReads = new AtomicInteger();
        val server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/metadata", exchange -> {
            try (exchange) {
                if ("HEAD".equals(exchange.getRequestMethod())) {
                    exchange.getResponseHeaders().set("Accept-Ranges", "bytes");
                    exchange.getResponseHeaders().set("Content-Length", Integer.toString(bytes.length));
                    exchange.sendResponseHeaders(200, -1);
                    return;
                }
                val range = exchange.getRequestHeaders().getFirst("Range");
                if (range != null) {
                    ranges.incrementAndGet();
                } else {
                    fullReads.incrementAndGet();
                }
                if (range != null && honorsRanges) {
                    val bounds = range.substring("bytes=".length()).split("-");
                    val start = Integer.parseInt(bounds[0]);
                    val end = Integer.parseInt(bounds[1]);
                    exchange.getResponseHeaders().set("Content-Range", "bytes " + start + "-" + end + "/" + bytes.length);
                    exchange.sendResponseHeaders(206, end - start + 1);
                    exchange.getResponseBody().write(bytes, start, end - start + 1);
                } else {
                    exchange.sendResponseHeaders(200, bytes.length);
                    exchange.getResponseBody().write(bytes);
                }
            }
        });
        server.start();
        try {
            val uri = URI.create("http://localhost:" + server.getAddress().getPort() + "/metadata");
            val resolver = resolver(new UrlResource(URL.of(uri, new URLStreamHandler() {
                @Override
                protected URLConnection openConnection(final URL url) throws IOException {
                    return uri.toURL().openConnection();
                }

                @Override
                protected URLConnection openConnection(final URL url, final Proxy proxy) {
                    throw new AssertionError("The JVM should select the proxy when none is configured");
                }
            })));
            resolver.resolve();
            assertEquals("mmoayyed.example.net", resolver.getEntityId());
            assertTrue(ranges.get() > 0);
            assertEquals(honorsRanges ? 0 : 1, fullReads.get());
        } finally {
            server.stop(0);
        }
    }

    private SAML2IdentityProviderMetadataResolver resolver(final Resource resource) {
        val config = new SAML2Configuration();
        config.getIdentityProviderMetadata().setResource(resource);
        return new SAML2IdentityProviderMetadataResolver(config);
    }
}
