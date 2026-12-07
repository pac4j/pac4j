package org.pac4j.core.context;

import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.test.context.MockWebContext;

import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

public class WebContextTests {

    @Test
    public void testContextAttributes() {
        val context = MockWebContext.create();
        val attribute = Map.of("Hello", "World");
        context.setRequestAttribute("pac4j", attribute);
        assertTrue(context.getRequestAttribute("pac4j", Map.class).isPresent());
        assertThrows(ClassCastException.class,
            () -> context.getRequestAttribute("pac4j", List.class));
    }

    @Test
    public void distinguishesMissingAndEmptyQueryStrings() {
        val context = mock(WebContext.class, CALLS_REAL_METHODS);
        when(context.getFullRequestURL()).thenReturn("https://example.org/", "https://example.org/?",
            "https://example.org/?city=New%20York");

        assertEquals(Optional.empty(), context.getQueryString());
        assertEquals(Optional.of(Pac4jConstants.EMPTY_STRING), context.getQueryString());
        assertEquals(Optional.of("city=New%20York"), context.getQueryString());
    }

    @Test
    public void recognizesEncodedQueryParameterName() {
        val context = MockWebContext.create().setQueryString("page=2&display+name=Jane").addRequestParameter("display name", "Jane");

        assertTrue(WebContextHelper.isQueryStringParameter(context, "display name"));
    }

    @Test
    public void formatsThirtyDayCookieExpiration() {
        val cookie = new Cookie("language", "en");
        val lifetime = Duration.ofDays(30);
        cookie.setMaxAge(Math.toIntExact(lifetime.toSeconds()));
        val earliest = Instant.now().plus(lifetime).truncatedTo(ChronoUnit.SECONDS);

        val header = WebContextHelper.createCookieHeader(cookie);
        val date = StringUtils.substringBetween(header, "Expires=", ";");
        val expires = ZonedDateTime.parse(date, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
        assertTrue(!expires.isBefore(earliest) && !expires.isAfter(Instant.now().plus(lifetime)));
    }

    @Test
    @ResourceLock(Resources.LOCALE)
    public void formatsSameSiteStrictInTurkishLocale() {
        val previous = Locale.getDefault();
        val display = Locale.getDefault(Locale.Category.DISPLAY);
        val format = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"));
            val cookie = new Cookie("language", "en");
            cookie.setSameSitePolicy("STRICT");

            assertTrue(WebContextHelper.createCookieHeader(cookie).contains("SameSite=Strict"));
        } finally {
            Locale.setDefault(previous);
            Locale.setDefault(Locale.Category.DISPLAY, display);
            Locale.setDefault(Locale.Category.FORMAT, format);
        }
    }

    @Test
    public void writesAnEmptyValueForACookieWithoutValue() {
        val cookie = new Cookie("language", null);

        assertEquals("language=; Path=/; SameSite=Lax", WebContextHelper.createCookieHeader(cookie));
    }
}
