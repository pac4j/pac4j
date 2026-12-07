package org.pac4j.cas.credentials.extractor;

import lombok.val;
import org.apereo.cas.client.Protocol;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.pac4j.cas.config.CasConfiguration;
import org.pac4j.cas.config.CasProtocol;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.context.HttpConstants.HTTP_METHOD;
import org.pac4j.core.credentials.SessionKeyCredentials;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.logout.LogoutType;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.zip.DeflaterOutputStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests how {@link CasCredentialsExtractor} recognizes CAS tickets and single logout messages.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public final class CasCredentialsExtractorTests {

    private static final String TICKET = "ST-42-example";
    private static final String LOGOUT_MESSAGE = """
        <samlp:LogoutRequest xmlns:samlp="urn:oasis:names:tc:SAML:2.0:protocol" Version="2.0"
                             ID="LR-42" IssueInstant="2025-01-01T10:00:00Z">
          <saml:NameID xmlns:saml="urn:oasis:names:tc:SAML:2.0:assertion">@NOT_USED@</saml:NameID>
          <samlp:SessionIndex>ST-42-example</samlp:SessionIndex>
        </samlp:LogoutRequest>
        """;

    private final CasConfiguration configuration = new CasConfiguration();
    private final CasCredentialsExtractor extractor = new CasCredentialsExtractor(configuration);
    private final MockWebContext context = MockWebContext.create();
    private final CallContext ctx = new CallContext(context, new MockSessionStore());

    @Test
    public void usesTicketWhenSamlArtifactIsEmpty() {
        configuration.setProtocol(CasProtocol.SAML);
        context.addRequestParameter(Protocol.SAML11.getArtifactParameterName(), Pac4jConstants.EMPTY_STRING)
            .addRequestParameter(CasConfiguration.TICKET_PARAMETER, TICKET);

        assertEquals(TICKET, assertInstanceOf(TokenCredentials.class, extractor.extract(ctx).orElseThrow()).getToken());
    }

    @Test
    public void ignoresEmptyTicket() {
        context.addRequestParameter(CasConfiguration.TICKET_PARAMETER, Pac4jConstants.EMPTY_STRING);

        assertTrue(extractor.extract(ctx).isEmpty());
    }

    @Test
    @ResourceLock(Resources.LOCALE)
    public void recognizesMultipartContentTypeInTurkishLocale() {
        val previousLocale = Locale.getDefault();
        val displayLocale = Locale.getDefault(Locale.Category.DISPLAY);
        val formatLocale = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"));
            context.addRequestHeader(HttpConstants.CONTENT_TYPE_HEADER, "MULTIPART/form-data; boundary=example");

            assertTrue(extractor.isMultipartRequest(context));
        } finally {
            Locale.setDefault(previousLocale);
            Locale.setDefault(Locale.Category.DISPLAY, displayLocale);
            Locale.setDefault(Locale.Category.FORMAT, formatLocale);
        }
    }

    @ParameterizedTest
    @EnumSource(value = HTTP_METHOD.class, names = {"GET", "POST"})
    public void ignoresEmptyLogoutParameter(final HTTP_METHOD method) {
        context.setRequestMethod(method.name())
            .addRequestParameter(CasConfiguration.LOGOUT_REQUEST_PARAMETER, Pac4jConstants.EMPTY_STRING);

        assertTrue(extractor.extract(ctx).isEmpty());
    }

    @Test
    public void readsFrontChannelLogoutInXml() {
        context.setRequestMethod(HTTP_METHOD.GET.name()).addRequestParameter(CasConfiguration.LOGOUT_REQUEST_PARAMETER, LOGOUT_MESSAGE);

        val credentials = assertInstanceOf(SessionKeyCredentials.class, extractor.extract(ctx).orElseThrow());
        assertEquals(LogoutType.FRONT, credentials.getLogoutType());
        assertEquals(TICKET, credentials.getSessionKey());
    }

    @Test
    public void readsCompressedBackChannelLogout() throws IOException {
        val bytes = new ByteArrayOutputStream();
        try (val output = new DeflaterOutputStream(bytes)) {
            output.write(LOGOUT_MESSAGE.getBytes(StandardCharsets.UTF_8));
        }
        context.setRequestMethod(HTTP_METHOD.POST.name())
            .addRequestParameter(CasConfiguration.LOGOUT_REQUEST_PARAMETER, Base64.getEncoder().encodeToString(bytes.toByteArray()));

        val credentials = assertInstanceOf(SessionKeyCredentials.class, extractor.extract(ctx).orElseThrow());
        assertEquals(LogoutType.BACK, credentials.getLogoutType());
        assertEquals(TICKET, credentials.getSessionKey());
    }
}
