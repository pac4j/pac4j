package org.pac4j.core.matching.matcher;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.pac4j.core.context.CallContext;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.util.TestsConstants;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link CacheControlMatcher}.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public final class CacheControlMatcherTests implements TestsConstants {

    @Test
    public void shouldKeepVersionedStylesheetCacheable() {
        val context = MockWebContext.create().setPath("/theme.css").setFullRequestURL(PAC4J_BASE_URL + "theme.css?v=2");
        new CacheControlMatcher().matches(new CallContext(context, null));
        assertTrue(context.getResponseHeaders().isEmpty());
    }

    @Test
    public void shouldNotCachePageRequestedWithStaticExtensionAsPathParameter() {
        val context = MockWebContext.create().setPath("/account").setFullRequestURL(PAC4J_BASE_URL + "account;x.css");
        new CacheControlMatcher().matches(new CallContext(context, null));
        assertEquals("no-cache, no-store, max-age=0, must-revalidate", context.getResponseHeaders().get("Cache-Control"));
        assertEquals("no-cache", context.getResponseHeaders().get("Pragma"));
        assertEquals("0", context.getResponseHeaders().get("Expires"));
    }

    @Test
    @ResourceLock(Resources.LOCALE)
    public void shouldRecognizeUppercaseImageExtensionInTurkishLocale() {
        val previous = Locale.getDefault();
        val display = Locale.getDefault(Locale.Category.DISPLAY);
        val format = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"));
            val context = MockWebContext.create().setPath("/logo.GIF");
            new CacheControlMatcher().matches(new CallContext(context, null));
            assertTrue(context.getResponseHeaders().isEmpty());
        } finally {
            Locale.setDefault(previous);
            Locale.setDefault(Locale.Category.DISPLAY, display);
            Locale.setDefault(Locale.Category.FORMAT, format);
        }
    }
}
