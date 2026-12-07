package org.pac4j.core.http.callback;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.core.http.url.DefaultUrlResolver;
import org.pac4j.test.util.TestsConstants;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests {@link PathParameterCallbackUrlResolver}.
 *
 * @author Jerome Leleu
 * @since 3.0.0
 */
public final class PathParameterCallbackUrlResolverTests implements TestsConstants {

    private static final CallbackUrlResolver resolver = new PathParameterCallbackUrlResolver();

    @Test
    public void testCompute() {
        val url = resolver.compute(new DefaultUrlResolver(), CALLBACK_URL, MY_CLIENT_NAME, MockWebContext.create());
        assertEquals(CALLBACK_URL + "/" + MY_CLIENT_NAME, url);
    }

    @Test
    public void testComputeBeforeExistingQuery() {
        val callback = CALLBACK_URL + "/?locale=fr";
        val url = resolver.compute(new DefaultUrlResolver(), callback, MY_CLIENT_NAME, MockWebContext.create());
        assertEquals(CALLBACK_URL + "/" + MY_CLIENT_NAME + "?locale=fr", url);
    }

    @Test
    public void testClientNameWithSpace() {
        val clientName = "Staff Login+";
        val context = MockWebContext.create();
        val url = resolver.compute(new DefaultUrlResolver(), CALLBACK_URL, clientName, context);
        assertEquals(CALLBACK_URL + "/Staff%20Login+", url);
        context.setPath(java.net.URI.create(url).getPath());
        assertTrue(resolver.matches(clientName, context));
    }

    @Test
    public void testMatchesNoClientName() {
        assertFalse(resolver.matches(MY_CLIENT_NAME, MockWebContext.create()));
    }

    @Test
    public void testMatchesSimplePath() {
        val context = MockWebContext.create();
        context.setPath(MY_CLIENT_NAME);
        assertTrue(resolver.matches(MY_CLIENT_NAME, context));
    }

    @Test
    public void testMatchesComplexPath() {
        val context = MockWebContext.create();
        context.setPath(VALUE + "/" + MY_CLIENT_NAME);
        assertTrue(resolver.matches(MY_CLIENT_NAME, context));
    }
}
