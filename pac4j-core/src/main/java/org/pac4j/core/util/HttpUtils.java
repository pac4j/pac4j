package org.pac4j.core.util;

import lombok.val;
import org.pac4j.core.context.HttpConstants;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * This class provides utility functions to deal with opening connections,
 * building error messages and closing connections, etc.
 *
 * @author Misagh Moayyed
 * @since 1.8.0
 */
public final class HttpUtils {

    private static int connectTimeout = HttpConstants.DEFAULT_CONNECT_TIMEOUT;

    private static int readTimeout = HttpConstants.DEFAULT_READ_TIMEOUT;

    private HttpUtils() {
    }

    /**
     * Build error message from connection in case of failure
     *
     * @param connection HttpURLConnection
     * @return String by combining response code, message and error stream
     * @throws IOException an IO exception
     */
    public static String buildHttpErrorMessage(final HttpURLConnection connection) throws IOException {
        try {
            val messageBuilder = new StringBuilder("(").append(connection.getResponseCode()).append(")");
            val message = connection.getResponseMessage();
            if (message != null) {
                messageBuilder.append(" ").append(message);
            }
            val stream = connection.getErrorStream();
            if (stream != null) {
                try (val reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String output;
                    messageBuilder.append("[");
                    while ((output = reader.readLine()) != null) {
                        messageBuilder.append(output);
                    }
                    messageBuilder.append("]");
                }
            }
            return messageBuilder.toString();
        } finally {
            connection.disconnect();
        }
    }

    /**
     * <p>openPostConnection.</p>
     *
     * @param url a {@link URL} object
     * @return a {@link HttpURLConnection} object
     * @throws IOException if any.
     */
    public static HttpURLConnection openPostConnection(final URL url) throws IOException {
        return openConnection(url, HttpConstants.HTTP_METHOD.POST.name(), null);
    }

    /**
     * <p>openPostConnection.</p>
     *
     * @param url a {@link URL} object
     * @param headers a {@link Map} object
     * @return a {@link HttpURLConnection} object
     * @throws IOException if any.
     */
    public static HttpURLConnection openPostConnection(final URL url, final Map<String, String> headers) throws IOException {
        return openConnection(url, HttpConstants.HTTP_METHOD.POST.name(), headers);
    }

    /**
     * <p>openDeleteConnection.</p>
     *
     * @param url a {@link URL} object
     * @return a {@link HttpURLConnection} object
     * @throws IOException if any.
     */
    public static HttpURLConnection openDeleteConnection(final URL url) throws IOException {
        return openConnection(url, HttpConstants.HTTP_METHOD.DELETE.name(), null);
    }

    public static void postBody(final HttpURLConnection connection, final String body) throws IOException {
        try (val os = connection.getOutputStream()) {
            os.write(body.getBytes(StandardCharsets.UTF_8));
        }
    }

    /**
     * <p>openConnection.</p>
     *
     * @param url a {@link URL} object
     * @param requestMethod a {@link String} object
     * @param headers a {@link Map} object
     * @return a {@link HttpURLConnection} object
     * @throws IOException if any.
     */
    protected static HttpURLConnection openConnection(final URL url, final String requestMethod, final Map<String, String> headers)
        throws IOException {
        val connection = (HttpURLConnection) url.openConnection();
        connection.setDoInput(true);
        connection.setDoOutput(true);
        connection.setRequestMethod(requestMethod);
        connection.setConnectTimeout(connectTimeout);
        connection.setReadTimeout(readTimeout);
        if (headers != null) {
            for (val entry : headers.entrySet()) {
                connection.setRequestProperty(entry.getKey(), entry.getValue());
            }
        }
        return connection;
    }

    /**
     * <p>readBody.</p>
     *
     * @param connection a {@link HttpURLConnection} object
     * @return a {@link String} object
     * @throws IOException if any.
     */
    public static String readBody(final HttpURLConnection connection) throws IOException {
        try (var isr = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8);
             var br = new BufferedReader(isr)) {
            val sb = new StringBuilder();
            String output;
            while ((output = br.readLine()) != null) {
                sb.append(output);
            }
            return sb.toString();
        }
    }

    /**
     * <p>encodeQueryParam.</p>
     *
     * @param paramName a {@link String} object
     * @param paramValue a {@link String} object
     * @return a {@link String} object
     */
    public static String encodeQueryParam(final String paramName, final String paramValue) {
        return CommonHelper.urlEncode(paramName) + "=" + CommonHelper.urlEncode(paramValue);
    }

    /**
     * <p>closeConnection.</p>
     *
     * @param connection a {@link HttpURLConnection} object
     */
    public static void closeConnection(final HttpURLConnection connection) {
        if (connection != null) {
            connection.disconnect();
        }
    }

    /**
     * <p>Getter for the field <code>connectTimeout</code>.</p>
     *
     * @return a int
     */
    public static int getConnectTimeout() {
        return connectTimeout;
    }

    /**
     * <p>Setter for the field <code>connectTimeout</code>.</p>
     *
     * @param connectTimeout a int
     */
    public static void setConnectTimeout(final int connectTimeout) {
        HttpUtils.connectTimeout = connectTimeout;
    }

    /**
     * <p>Getter for the field <code>readTimeout</code>.</p>
     *
     * @return a int
     */
    public static int getReadTimeout() {
        return readTimeout;
    }

    /**
     * <p>Setter for the field <code>readTimeout</code>.</p>
     *
     * @param readTimeout a int
     */
    public static void setReadTimeout(final int readTimeout) {
        HttpUtils.readTimeout = readTimeout;
    }
}
