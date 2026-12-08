package org.pac4j.core.credentials.extractor;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.credentials.UsernamePasswordCredentials;
import org.pac4j.core.exception.CredentialsException;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.util.TestsConstants;
import org.pac4j.test.util.TestsHelper;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This class tests the {@link HeaderExtractor}.
 *
 * @author Jerome Leleu
 * @since 1.8.0
 */
public final class HeaderExtractorTests implements TestsConstants {

    private final static String GOOD_HEADER = "goodHeader";
    private final static String BAD_HEADER = "badHeader";

    private final static String GOOD_PREFIX = "goodPrefix ";
    private final static String BAD_PREFIX = "badPrefix ";

    private final static HeaderExtractor extractor = new HeaderExtractor(GOOD_HEADER, GOOD_PREFIX);

    @Test
    public void testRetrieveHeaderOk() {
        val context = MockWebContext.create().addRequestHeader(GOOD_HEADER, GOOD_PREFIX + VALUE);
        val credentials = (TokenCredentials) extractor.extract(new CallContext(context, null)).get();
        assertEquals(VALUE, credentials.getToken());
    }

    @ParameterizedTest
    @ValueSource(strings = {"basic ", "Basic   "})
    public void extractsStandardBasicCredentials(String scheme) {
        val encoded = Base64.getEncoder().encodeToString("reader:example".getBytes(StandardCharsets.UTF_8));
        val context = MockWebContext.create().addRequestHeader(HttpConstants.AUTHORIZATION_HEADER, scheme + encoded);
        val credentials = assertInstanceOf(UsernamePasswordCredentials.class,
            new BasicAuthExtractor().extract(new CallContext(context, null)).orElseThrow());

        assertEquals("reader", credentials.getUsername());
        assertEquals("example", credentials.getPassword());
    }

    @ParameterizedTest
    @ValueSource(strings = {"bearer ", "Bearer   "})
    public void extractsStandardBearerToken(String scheme) {
        val context = MockWebContext.create().addRequestHeader(HttpConstants.AUTHORIZATION_HEADER, scheme + "ExampleToken");
        val credentials = assertInstanceOf(TokenCredentials.class,
            new BearerAuthExtractor().extract(new CallContext(context, null)).orElseThrow());

        assertEquals("ExampleToken", credentials.getToken());
    }

    @ParameterizedTest
    @ValueSource(strings = {HttpConstants.NEGOTIATE_SCHEME, HttpConstants.KERBEROS_SCHEME})
    public void extractsKerberosSchemesUsingConfiguredPrefix(String scheme) {
        val context = MockWebContext.create().addRequestHeader(HttpConstants.AUTHORIZATION_HEADER,
            scheme.toLowerCase(Locale.ROOT) + "   " + VALUE);
        val extractor = new HeaderExtractor(HttpConstants.AUTHORIZATION_HEADER, scheme + ' ');
        val credentials = assertInstanceOf(TokenCredentials.class, extractor.extract(new CallContext(context, null)).orElseThrow());
        assertEquals(VALUE, credentials.getToken());
    }

    @Test
    public void preservesLiteralCustomAuthorizationPrefix() {
        val custom = new HeaderExtractor(HttpConstants.AUTHORIZATION_HEADER, GOOD_PREFIX);
        val context = MockWebContext.create().addRequestHeader(HttpConstants.AUTHORIZATION_HEADER, GOOD_PREFIX + " " + VALUE);
        val ctx = new CallContext(context, null);
        assertEquals(" " + VALUE, assertInstanceOf(TokenCredentials.class, custom.extract(ctx).orElseThrow()).getToken());

        context.addRequestHeader(HttpConstants.AUTHORIZATION_HEADER, GOOD_PREFIX.toUpperCase(Locale.ROOT) + VALUE);
        assertThrows(CredentialsException.class, () -> custom.extract(ctx));
    }

    @Test
    @ResourceLock(Resources.LOCALE)
    public void findsLowercaseHeaderNameInTurkishLocale() {
        val previous = Locale.getDefault();
        val display = Locale.getDefault(Locale.Category.DISPLAY);
        val format = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"));
            val context = MockWebContext.create().addRequestHeader("x-client-id", GOOD_PREFIX + VALUE);
            val headerExtractor = new HeaderExtractor("X-CLIENT-ID", GOOD_PREFIX);

            assertEquals(VALUE, assertInstanceOf(TokenCredentials.class,
                headerExtractor.extract(new CallContext(context, null)).orElseThrow()).getToken());
        } finally {
            Locale.setDefault(previous);
            Locale.setDefault(Locale.Category.DISPLAY, display);
            Locale.setDefault(Locale.Category.FORMAT, format);
        }
    }

    @Test
    public void testBadHeader() {
        val context = MockWebContext.create().addRequestHeader(BAD_HEADER, GOOD_PREFIX + VALUE);
        val credentials = extractor.extract(new CallContext(context, null));
        assertFalse(credentials.isPresent());
    }

    @Test
    public void testBadPrefix() {
        val context = MockWebContext.create().addRequestHeader(GOOD_HEADER, BAD_PREFIX + VALUE);
        TestsHelper.expectException(() -> extractor.extract(new CallContext(context, null)), CredentialsException.class,
            "Wrong prefix for header: " + GOOD_HEADER);
    }
}
