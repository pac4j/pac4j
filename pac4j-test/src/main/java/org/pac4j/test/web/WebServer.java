package org.pac4j.test.web;

import fi.iki.elonen.NanoHTTPD;
import lombok.val;
import org.pac4j.core.exception.TechnicalException;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * A web server for tests.
 *
 * @author Jerome Leleu
 * @since 2.1.0
 */
public class WebServer extends NanoHTTPD {

    private final Map<String, ServerResponse> responses = new HashMap<>();

    public WebServer(final int port) {
        super(port);
    }

    public WebServer defineResponse(final String key, final ServerResponse response) {
        responses.put(key, response);
        return this;
    }

    @Override
    public void start() {
        try {
            start(SOCKET_READ_TIMEOUT, false);
        } catch (final IOException e) {
            throw new TechnicalException(e);
        }
    }

    @Override
    public void start(final int timeout, final boolean daemon) throws IOException {
        if (isAlive()) {
            throw new IllegalStateException("HTTP server already started");
        }
        try {
            super.start(timeout, daemon);
        } catch (final IOException e) {
            super.stop();
            throw e;
        }
    }

    @Override
    public Response serve(final IHTTPSession session) {
        val method = session.getMethod();
        val bodyMethod = Method.POST.equals(method) || Method.PUT.equals(method);
        var selector = getSelector(session);
        val skipBody = bodyMethod && selector != null;
        if (bodyMethod && !skipBody) {
            try {
                session.parseBody(new HashMap<>());
                selector = getSelector(session);
            } catch (final IOException e) {
                return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Could not read the request body");
            } catch (final ResponseException e) {
                return newFixedLengthResponse(e.getStatus(), MIME_PLAINTEXT, e.getMessage());
            }
        }
        val response = responses.get(selector);
        val reply = response == null
            ? newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, MIME_PLAINTEXT, "no response available")
            : newFixedLengthResponse(response.getStatus(), response.getMimeType(), response.getBody());
        if (skipBody) {
            // NanoHTTPD would otherwise read any remaining body bytes as the next request.
            reply.closeConnection(true);
        }
        return reply;
    }

    private static String getSelector(final IHTTPSession session) {
        val selectors = session.getParameters().get("r");
        return selectors == null || selectors.isEmpty() ? null : selectors.getFirst();
    }
}
