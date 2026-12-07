package org.pac4j.cas.client.rest;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.pac4j.cas.config.CasConfiguration;
import org.pac4j.cas.profile.CasRestProfile;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.util.HttpUtils;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.test.context.MockWebContext;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests ticket requests and deletion through {@link AbstractCasRestClient}.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class AbstractCasRestClientTests {

    private static final String TICKET_PATH = "/cas/v1/tickets/TGT-1";
    private static final String REST_URL = "https://cas.example/cas/v1/tickets";
    private static final String SERVICE = "https://service.example/app";

    private final CasRestFormClient client = new CasRestFormClient();
    private final CasRestProfile profile = new CasRestProfile("TGT-1", "user");
    private final MockWebContext context = MockWebContext.create();
    private final HttpURLConnection connection = mock(HttpURLConnection.class);
    private final ByteArrayOutputStream requestBody = new ByteArrayOutputStream();

    @BeforeEach
    void setUp() throws IOException {
        client.setConfiguration(new CasConfiguration("https://cas.example/cas/login"));
        when(connection.getOutputStream()).thenReturn(requestBody);
        when(connection.getResponseCode()).thenReturn(HttpConstants.OK);
    }

    private MockedStatic<HttpUtils> mockConnections() {
        return mockStatic(HttpUtils.class, invocation -> switch (invocation.getMethod().getName()) {
            case "openPostConnection", "openDeleteConnection" -> connection;
            default -> invocation.callRealMethod();
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {REST_URL, REST_URL + "/"})
    void requestUsesTicketResource(final String restUrl) throws IOException {
        client.getConfiguration().setRestUrl(restUrl);
        when(connection.getInputStream()).thenReturn(new ByteArrayInputStream("ST-1".getBytes(StandardCharsets.UTF_8)));
        try (val http = mockConnections()) {
            assertEquals("ST-1", client.requestServiceTicket(SERVICE, profile, context).getToken());
            assertEquals(HttpUtils.encodeQueryParam("service", SERVICE), requestBody.toString(StandardCharsets.UTF_8));
            http.verify(() -> HttpUtils.openPostConnection(argThat(url -> TICKET_PATH.equals(url.getPath()))));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {REST_URL, REST_URL + "/"})
    void deleteUsesTicketResource(final String restUrl) {
        client.getConfiguration().setRestUrl(restUrl);
        try (val http = mockConnections()) {
            client.destroyTicketGrantingTicket(profile, context);
            http.verify(() -> HttpUtils.openDeleteConnection(argThat(url -> TICKET_PATH.equals(url.getPath()))));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {Pac4jConstants.EMPTY_STRING, "  "})
    void responseMustContainAServiceTicket(final String body) throws IOException {
        when(connection.getInputStream()).thenReturn(new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));
        try (val http = mockConnections()) {
            assertThrows(TechnicalException.class, () -> client.requestServiceTicket(SERVICE, profile, context));
            http.verify(() -> HttpUtils.closeConnection(connection));
        }
    }

    @Test
    void closesRequestBodyWhenWritingFails() throws IOException {
        val out = spy(new OutputStream() {
            @Override
            public void write(final int b) throws IOException {
                throw new IOException("write failed");
            }
        });
        when(connection.getOutputStream()).thenReturn(out);
        val longService = SERVICE + "?state=" + "a".repeat(32_768);
        try (val http = mockConnections()) {
            assertThrows(TechnicalException.class, () -> client.requestServiceTicket(longService, profile, context));
            verify(out).close();
            http.verify(() -> HttpUtils.closeConnection(connection));
        }
    }
}
