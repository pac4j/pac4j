package org.pac4j.core.http.url;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.util.TestsConstants;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the {@link DefaultUrlResolver}.
 *
 * @author Jerome Leleu
 * @since 1.8.1
 */
public final class DefaultUrlResolverTests implements TestsConstants {

    private final UrlResolver resolver = new DefaultUrlResolver(true);

    @Test
    public void testComputePassthrough() {
        val context = MockWebContext.create();
        context.setServerName("pac4j.com");

        val result = new DefaultUrlResolver().compute(PATH, context);

        assertEquals(PATH, result);
    }

    @Test
    public void testCompute_whenHostIsNotPresent() {
        val context = MockWebContext.create();
        context.setServerName("pac4j.com");

        val result = resolver.compute("/cas/login", context);

        assertEquals("http://pac4j.com/cas/login", result);
    }

    @Test
    public void testCompute_whenHostIsPresent() {
        val context = MockWebContext.create();
        context.setServerName("pac4j.com");

        val result = resolver.compute("http://cashost.com/cas/login", context);

        assertEquals("http://cashost.com/cas/login", result);
    }

    @Test
    public void testRelativePathStartingWithHttp() {
        val context = MockWebContext.create();
        context.setServerName("pac4j.com");
        assertEquals("http://pac4j.com/http-status", resolver.compute("http-status", context));
    }

    @Test
    public void testAbsoluteUrlWithUppercaseScheme() {
        val context = MockWebContext.create();
        context.setServerName("pac4j.com");
        val url = "HTTPS://example.org/callback?locale=fr";
        assertEquals(url, resolver.compute(url, context));
    }

    @ParameterizedTest
    @ValueSource(strings = {"http", "https"})
    public void testSchemeRelativeUrlInheritsOnlyTheScheme(final String scheme) {
        val context = MockWebContext.create().setScheme(scheme);
        context.setServerName("app.example");
        context.setServerPort(8080);
        val url = "//sso.example:8443/cas/login?service=a%2Fb#section";

        assertEquals(scheme + ":" + url, resolver.compute(url, context));
    }

    @Test
    public void testSchemeRelativeUrlWithoutCompletion() {
        val url = "//sso.example/cas/login";
        assertEquals(url, new DefaultUrlResolver().compute(url, MockWebContext.create()));
        assertEquals(url, resolver.compute(url, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"///cas/login", "//"})
    public void testLeadingSlashesWithoutHostRemainLocal(final String path) {
        val context = MockWebContext.create();
        assertEquals("http://localhost" + path, resolver.compute(path, context));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0})
    public void testNoPortReportedByWebContext(final int unspecifiedPort) {
        val context = MockWebContext.create().setScheme("https");
        context.setServerPort(unspecifiedPort);
        assertEquals("https://localhost/callback", resolver.compute("/callback", context));
    }

    @SuppressWarnings("PMD.AvoidUsingHardCodedIP")
    @ParameterizedTest
    @ValueSource(strings = {"::1", "[::1]"})
    public void testRelativeUrlOnIpv6Server(final String serverName) {
        val context = MockWebContext.create();
        context.setServerName(serverName);
        context.setServerPort(8080);
        assertEquals("http://[::1]:8080/callback", resolver.compute("/callback", context));
    }

    @Test
    public void testCompute_whenServerIsNotUsingDefaultHttpPort() {
        val context = MockWebContext.create();
        context.setServerName("pac4j.com");
        context.setServerPort(8080);

        val result = resolver.compute("/cas/login", context);

        assertEquals("http://pac4j.com:8080/cas/login", result);
    }

    @Test
    public void testCompute_whenRequestIsSecure() {
        val context = MockWebContext.create();
        context.setScheme("https");
        context.setSecure(true);
        context.setServerPort(443);

        val result = resolver.compute("/cas/login", context);

        assertEquals("https://localhost/cas/login", result);
    }

    @Test
    public void testCompute_whenServerIsNotUsingDefaultHttpsPort() {
        val context = MockWebContext.create();
        context.setServerName("pac4j.com");
        context.setScheme("https");
        context.setSecure(true);
        context.setServerPort(8181);

        val result = resolver.compute("/cas/login", context);

        assertEquals("https://pac4j.com:8181/cas/login", result);
    }
}
