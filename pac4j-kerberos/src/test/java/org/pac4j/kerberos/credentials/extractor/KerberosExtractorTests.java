package org.pac4j.kerberos.credentials.extractor;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.kerberos.credentials.KerberosCredentials;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests extraction of Kerberos credentials from the Authorization header.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
final class KerberosExtractorTests {

    @ParameterizedTest
    @ValueSource(strings = {"nEgOtIaTe AQID", "KERBEROS AQID", "Negotiate   AQID"})
    void extractsTicket(String header) {
        val credentials = new KerberosExtractor().extract(context(header)).orElseThrow();
        assertArrayEquals(new byte[]{1, 2, 3}, ((KerberosCredentials) credentials).getKerberosTicket());
    }

    @Test
    void extractsTicketFromLowercaseAuthorizationHeader() {
        val context = MockWebContext.create().addRequestHeader("authorization", "Negotiate AQID");
        val credentials = new KerberosExtractor().extract(new CallContext(context, new MockSessionStore())).orElseThrow();
        assertArrayEquals(new byte[]{1, 2, 3}, ((KerberosCredentials) credentials).getKerberosTicket());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Negotiate ", "Kerberos", "Basic AQID"})
    void ignoresHeaderWithoutKerberosTicket(String header) {
        assertTrue(new KerberosExtractor().extract(context(header)).isEmpty());
    }

    private CallContext context(String header) {
        return new CallContext(MockWebContext.create().addRequestHeader(HttpConstants.AUTHORIZATION_HEADER, header),
            new MockSessionStore());
    }
}
