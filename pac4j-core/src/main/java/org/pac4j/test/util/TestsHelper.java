package org.pac4j.test.util;

import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.util.InitializableObject;

import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Helpers for testing initialization, exceptions, URL parameters and timing.
 *
 * @author Jerome Leleu
 * @since 1.0.0
 */
public final class TestsHelper {

    public static void initShouldFail(final InitializableObject obj, final String message) {
        expectException(obj::init, TechnicalException.class, message);
    }

    public static Exception expectException(final Executable executable) {
        try {
            executable.execute();
        } catch (final Exception e) {
            return e;
        }
        return null;
    }

    public static void expectException(final Executable executable, final Class<? extends Exception> clazz, final String message) {
        val e = assertInstanceOf(clazz, expectException(executable));
        assertEquals(message, e.getMessage());
    }

    public static Map<String, String> splitQuery(final URL url) {
        val parameters = new LinkedHashMap<String, String>();
        for (val field : StringUtils.split(StringUtils.defaultString(url.getQuery()), '&')) {
            val name = URLDecoder.decode(StringUtils.substringBefore(field, '='), StandardCharsets.UTF_8);
            val value = URLDecoder.decode(StringUtils.substringAfter(field, '='), StandardCharsets.UTF_8);
            parameters.put(name, value);
        }
        return parameters;
    }

    public static void wait(int milliseconds) {
        try {
            Thread.sleep(milliseconds);
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }

    public static int getJdkVersion() {
        return Runtime.version().version().get(0);
    }
}
