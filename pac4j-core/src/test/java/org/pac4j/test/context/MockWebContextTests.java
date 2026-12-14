package org.pac4j.test.context;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.util.Pac4jConstants;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests request URLs and response headers exposed by the mock web context.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class MockWebContextTests {

    @Test
    void buildsRequestUrlFromPathAndRawQuery() {
        val context = MockWebContext.create();
        assertEquals("http://localhost:80/", context.getFullRequestURL());

        context.setPath("/team calendar").setQueryString("name=Jean%2BLuc");
        assertEquals("http://localhost:80/team%20calendar?name=Jean%2BLuc", context.getFullRequestURL());
        assertEquals("http://localhost:80/team%20calendar", context.getRequestURL());
        context.setQueryString(Pac4jConstants.EMPTY_STRING);
        assertEquals("http://localhost:80/team%20calendar?", context.getFullRequestURL());
    }

    @ParameterizedTest
    @ValueSource(strings = {"app_web", "équipe.example"})
    void preservesMockServerNamesWhenBuildingTheRequestUrl(final String serverName) {
        val context = MockWebContext.create().setPath("/café menu").setQueryString("name=Jean%2BLuc");
        context.setServerName(serverName);
        assertEquals("http://" + serverName + ":80/caf%C3%A9%20menu?name=Jean%2BLuc", context.getFullRequestURL());
    }

    @SuppressWarnings("PMD.AvoidUsingHardCodedIP")
    @ParameterizedTest
    @ValueSource(strings = {"::1", "[::1]"})
    void bracketsIpv6OnceAndOmitsAnUnspecifiedPort(final String serverName) {
        val context = MockWebContext.create();
        context.setServerName(serverName);
        context.setServerPort(-1);
        assertEquals("http://[::1]/", context.getFullRequestURL());
    }

    @Test
    void preservesLeadingSlashesInTheRequestPath() {
        val context = MockWebContext.create().setPath("//team calendar/items");
        assertEquals("http://localhost:80//team%20calendar/items", context.getFullRequestURL());
    }

    @Test
    void readsRawQueryFromExplicitUrlUnlessOverridden() {
        val url = "https://example.org/items?name=Jean%2BLuc";
        val context = MockWebContext.create().setFullRequestURL(url);
        assertEquals(Optional.of("name=Jean%2BLuc"), context.getQueryString());

        context.setQueryString(Pac4jConstants.EMPTY_STRING);
        assertEquals(Optional.of(Pac4jConstants.EMPTY_STRING), context.getQueryString());
        assertEquals(url, context.getFullRequestURL());
    }

    @Test
    void recordsResponseContentType() {
        val context = MockWebContext.create();
        context.setResponseContentType(HttpConstants.XML_CONTENT_TYPE);
        assertEquals(Optional.of(HttpConstants.XML_CONTENT_TYPE), context.getResponseHeader(HttpConstants.CONTENT_TYPE_HEADER));
    }

    @Test
    void replacesResponseHeadersRegardlessOfCase() {
        val context = MockWebContext.create();
        context.setResponseHeader("Content-Language", "en");
        context.setResponseHeader("content-language", "fr");

        assertEquals(Optional.of("fr"), context.getResponseHeader("Content-Language"));
        assertEquals(1, context.getResponseHeaders().size());
    }
}
