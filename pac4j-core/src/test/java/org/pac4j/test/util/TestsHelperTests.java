package org.pac4j.test.util;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.util.Pac4jConstants;

import java.net.MalformedURLException;
import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests query parsing, expected exceptions and interrupted waits in the test helpers.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class TestsHelperTests {

    @Test
    void decodesQueryParameterNamesAndValuesOnce() throws MalformedURLException {
        val url = URI.create("https://example.org/cb?state=first&display+name=Ren%C3%A9+Martin&state=a%2Bb%2520==").toURL();
        val parameters = TestsHelper.splitQuery(url);

        assertEquals(List.of("state", "display name"), List.copyOf(parameters.keySet()));
        assertEquals("a+b%20==", parameters.get("state"));
        assertEquals("René Martin", parameters.get("display name"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://example.org/cb", "https://example.org/cb?"})
    void returnsNoParametersForAnAbsentOrEmptyQuery(final String url) throws MalformedURLException {
        assertTrue(TestsHelper.splitQuery(URI.create(url).toURL()).isEmpty());
    }

    @Test
    void readsEmptyParametersAndIgnoresEmptyFields() throws MalformedURLException {
        val parameters = TestsHelper.splitQuery(URI.create("https://example.org/cb?name=&&flag&").toURL());

        assertEquals(List.of("name", "flag"), List.copyOf(parameters.keySet()));
        assertEquals(Pac4jConstants.EMPTY_STRING, parameters.get("name"));
        assertEquals(Pac4jConstants.EMPTY_STRING, parameters.get("flag"));
    }

    @Test
    void reportsAnAssertionFailureWhenTheExpectedExceptionIsMissing() {
        assertThrows(AssertionError.class, () -> TestsHelper.expectException(() -> {}, IllegalStateException.class, "expected"));
        assertNull(TestsHelper.expectException(() -> {}));
    }

    @Test
    void preservesAnInterruptedWait() {
        try {
            Thread.currentThread().interrupt();
            val error = assertThrows(RuntimeException.class, () -> TestsHelper.wait(1));
            assertInstanceOf(InterruptedException.class, error.getCause());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }
}
