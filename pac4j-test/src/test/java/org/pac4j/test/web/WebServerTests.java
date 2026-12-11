package org.pac4j.test.web;

import fi.iki.elonen.NanoHTTPD;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.exception.TechnicalException;

import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/**
 * Tests request routing and the lifecycle of the embedded HTTP server.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class WebServerTests {

    @Test
    void selectsFormRepliesAndKeepsTheQuerySelectorFirst() throws Exception {
        val server = new WebServer(0)
            .defineResponse("form", new ServerResponse(NanoHTTPD.Response.Status.CREATED, NanoHTTPD.MIME_PLAINTEXT, "form reply"))
            .defineResponse("query", new ServerResponse(NanoHTTPD.Response.Status.OK, NanoHTTPD.MIME_PLAINTEXT, "query reply"));
        server.start();
        try (val client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()) {
            val url = "http://localhost:" + server.getListeningPort() + "/";
            val request = HttpRequest.newBuilder().timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("r=form"));
            val formReply = client.send(request.uri(URI.create(url)).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(201, formReply.statusCode());
            assertEquals("form reply", formReply.body());

            val queryReply = client.send(request.uri(URI.create(url + "?r=query")).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, queryReply.statusCode());
            assertEquals("query reply", queryReply.body());
        } finally {
            server.stop();
        }
    }

    @Test
    void returnsPlainTextWhenNoResponseIsDefined() throws Exception {
        val server = new WebServer(0);
        try (val response = server.serve(mock(NanoHTTPD.IHTTPSession.class))) {
            assertEquals(NanoHTTPD.Response.Status.SERVICE_UNAVAILABLE, response.getStatus());
            assertEquals(NanoHTTPD.MIME_PLAINTEXT, response.getMimeType());
            assertEquals("no response available", new String(response.getData().readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    @Test
    void rejectsAnotherStartBeforeOpeningASecondListener() {
        val server = new WebServer(0);
        server.start();
        try {
            server.setServerSocketFactory(() -> {
                throw new AssertionError("Attempted to open a second listener");
            });
            assertThrows(IllegalStateException.class, server::start);
            assertTrue(server.isAlive());
        } finally {
            server.stop();
        }
    }

    @Test
    void closesTheListenerWhenItsPortIsInUse() throws Exception {
        try (val occupiedPort = new ServerSocket(0); val listener = new ServerSocket()) {
            val server = new WebServer(occupiedPort.getLocalPort());
            server.setServerSocketFactory(() -> listener);
            assertThrows(TechnicalException.class, server::start);
            assertTrue(listener.isClosed());
        }
    }
}
