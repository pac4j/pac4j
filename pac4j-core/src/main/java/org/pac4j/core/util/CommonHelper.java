package org.pac4j.core.util;

import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.exception.TechnicalException;

import java.lang.reflect.Constructor;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * This class gathers all the utilities methods.
 *
 * @author Jerome Leleu
 * @since 1.4.0
 */
public final class CommonHelper {

    /**
     * Attach the caught exception as the cause and restore the thread's interrupt flag if it was interrupted.
     *
     * @param <T> the type of the exception to propagate
     * @param exception the new exception whose cause has not yet been initialized
     * @param cause the exception caught by the current thread
     * @return the supplied exception with its cause attached
     */
    public static <T extends Exception> T withCauseAndRestoreInterrupt(final T exception, final Exception cause) {
        exception.initCause(cause);
        if (cause instanceof InterruptedException) {
            Thread.currentThread().interrupt();
        }
        return exception;
    }

    /**
     * Compare two String to see if they are equals ignoring the case and the blank spaces (both null is ok).
     *
     * @param s1 string
     * @param s2 string
     * @return if two String are equals ignoring the case and the blank spaces
     */
    public static boolean areEqualsIgnoreCaseAndTrim(final String s1, final String s2) {
        if (s1 == null && s2 == null) {
            return true;
        } else {
            return s1 != null && s2 != null && s1.trim().equalsIgnoreCase(s2.trim());
        }
    }

    /**
     * Return if a collection is empty.
     *
     * @param coll a collection
     * @return whether it is empty
     */
    public static boolean isEmpty(final Collection<?> coll) {
        return coll == null || coll.isEmpty();
    }

    /**
     * Verify that a boolean is true otherwise throw a {@link TechnicalException}.
     *
     * @param value   the value to be checked for truth
     * @param message the message to include in the exception if the value is false
     */
    public static void assertTrue(final boolean value, final String message) {
        if (!value) {
            throw new TechnicalException(message);
        }
    }

    /**
     * Verify that a String is not blank otherwise throw a {@link TechnicalException}.
     *
     * @param name  name if the string
     * @param value value of the string
     * @param msg   an expanatory message
     */
    public static void assertNotBlank(final String name, final String value, final String msg) {
        assertTrue(!StringUtils.isBlank(value), name + " cannot be blank" + (msg != null ? ": " + msg : Pac4jConstants.EMPTY_STRING));
    }

    /**
     * Verify that a String is not blank otherwise throw a {@link TechnicalException}.
     *
     * @param name  name if the string
     * @param value value of the string
     */
    public static void assertNotBlank(final String name, final String value) {
        assertNotBlank(name, value, null);
    }

    /**
     * Verify that an Object is not <code>null</code> otherwise throw a {@link TechnicalException}.
     *
     * @param name name of the object
     * @param obj  object
     */
    public static void assertNotNull(final String name, final Object obj) {
        assertTrue(obj != null, name + " cannot be null");
    }

    /**
     * Verify that an Object is <code>null</code> otherwise throw a {@link TechnicalException}.
     *
     * @param name name of the object
     * @param obj  object
     */
    public static void assertNull(final String name, final Object obj) {
        assertTrue(obj == null, name + " must be null");
    }

    /**
     * Format an HTTP authentication scheme and its quoted realm for WWW-Authenticate.
     *
     * @param schemePrefix the scheme followed by a space
     * @param realm the unescaped realm
     * @return the challenge with its realm parameter
     */
    public static String buildAuthenticationChallenge(final String schemePrefix, final String realm) {
        val escapedRealm = String.valueOf(realm).replace("\\", "\\\\").replace("\"", "\\\"");
        return schemePrefix + "realm=\"" + escapedRealm + "\"";
    }

    /**
     * Add a new parameter to an url.
     *
     * @param url   url
     * @param name  name of the parameter
     * @param value value of the parameter
     * @return the new url with the parameter appended
     */
    public static String addParameter(final String url, final String name, final String value) {
        if (url == null || name == null) {
            return url;
        }
        val base = StringUtils.substringBefore(url, '#');
        val fragment = url.substring(base.length());
        val separator = base.indexOf('?') >= 0 ? '&' : '?';
        return base + separator + name + "=" + (value == null ? Pac4jConstants.EMPTY_STRING : urlEncode(value)) + fragment;
    }

    /**
     * URL encode a text using UTF-8.
     *
     * @param text text to encode
     * @return the encoded text
     */
    public static String urlEncode(final String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    /**
     * Return a random string of a certain size.
     *
     * @param size the size
     * @return the random size
     */
    public static String randomString(final int size) {
        val builder = new StringBuilder();
        while (builder.length() < size) {
            val suffix = UUID.randomUUID().toString().replace("-", Pac4jConstants.EMPTY_STRING);
            builder.append(suffix);
        }
        return builder.substring(0, size);
    }

    /**
     * Copy a date.
     *
     * @param original original date
     * @return date copy
     */
    public static Date newDate(final Date original) {
        return original != null ? new Date(original.getTime()) : null;
    }

    /**
     * Convert a string into an URI.
     *
     * @param s the string
     * @return the URI
     */
    public static URI asURI(final String s) {
        try {
            return new URI(s);
        } catch (final URISyntaxException e) {
            throw new TechnicalException("Cannot make an URI from: " + s, e);
        }
    }

    private static final Map<String, Constructor> constructorsCache = new HashMap<>();

    /**
     * Get the constructor of the class.
     *
     * @param name the name of the class
     * @return the constructor
     * @throws ClassNotFoundException class not found
     * @throws NoSuchMethodException  method not found
     */
    public static Constructor getConstructor(final String name) throws ClassNotFoundException, NoSuchMethodException {
        var constructor = constructorsCache.get(name);
        if (constructor == null) {
            synchronized (constructorsCache) {
                constructor = constructorsCache.get(name);
                if (constructor == null) {
                    Class<?> clazz;
                    try {
                        clazz = Class.forName(name, true, CommonHelper.class.getClassLoader());
                    } catch (final ClassNotFoundException e) {
                        val tccl = Thread.currentThread().getContextClassLoader();
                        if (tccl == null) {
                            clazz = Class.forName(name);
                        } else {
                            clazz = Class.forName(name, true, tccl);
                        }
                    }

                    constructor = clazz.getDeclaredConstructor();
                    constructorsCache.put(name, constructor);
                }
            }
        }

        return constructor;
    }
}
