package org.pac4j.cas.credentials.authenticator;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.cas.config.CasConfiguration;
import org.pac4j.cas.profile.CasRestProfile;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.credentials.UsernamePasswordCredentials;
import org.pac4j.core.exception.CredentialsException;
import org.pac4j.core.util.HttpUtils;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

/**
 * Tests how {@link CasRestAuthenticator} reads ticket identifiers and handles CAS REST errors.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class CasRestAuthenticatorTests {

    private final HttpURLConnection connection = mock(HttpURLConnection.class);

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {Pac4jConstants.EMPTY_STRING, "  ", "https://cas.example/v1/tickets/"})
    void createdResponseMustIdentifyATicket(final String location) {
        assertThrows(CredentialsException.class, () -> authenticate(HttpConstants.CREATED, location));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "https://cas.example/v1/tickets/TGT-1",
        "TGT-1",
        "/v1/tickets/TGT-1?lang=fr#section"
    })
    void extractsTicketFromLocationPath(final String location) throws IOException {
        val profile = authenticate(HttpConstants.CREATED, location);
        assertEquals("TGT-1", profile.getTicketGrantingTicketId());
    }

    @Test
    void preservesEncodedTicketCharacters() throws IOException {
        val profile = authenticate(HttpConstants.CREATED, "/v1/tickets/TGT-a%2Fb");
        assertEquals("TGT-a%2Fb", profile.getTicketGrantingTicketId());
    }

    @Test
    void preservesHttpErrorDetails() throws IOException {
        when(connection.getErrorStream()).thenReturn(new ByteArrayInputStream("denied".getBytes(StandardCharsets.UTF_8)));
        val failure = assertThrows(CredentialsException.class, () -> authenticate(HttpConstants.UNAUTHORIZED, null));
        assertTrue(failure.getMessage().contains("(401)[denied]"));
    }

    private CasRestProfile authenticate(final int status, final String location) throws IOException {
        val config = new CasConfiguration("https://cas.example/login");
        val authenticator = new CasRestAuthenticator(config);
        val ctx = new CallContext(MockWebContext.create(), new MockSessionStore());
        val credentials = new UsernamePasswordCredentials("user", "password");
        when(connection.getHeaderField("location")).thenReturn(location);
        when(connection.getResponseCode()).thenReturn(status);
        try (val http = mockStatic(HttpUtils.class)) {
            http.when(() -> HttpUtils.openPostConnection(any(), anyMap())).thenReturn(connection);
            http.when(() -> HttpUtils.buildHttpErrorMessage(connection)).thenCallRealMethod();
            return (CasRestProfile) authenticator.validate(ctx, credentials).orElseThrow().getUserProfile();
        }
    }
}
