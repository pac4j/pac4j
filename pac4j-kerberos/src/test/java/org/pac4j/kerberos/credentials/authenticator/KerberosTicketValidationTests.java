package org.pac4j.kerberos.credentials.authenticator;

import lombok.val;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the optional response token returned by Kerberos ticket validation.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public class KerberosTicketValidationTests {

    @Test
    void testAbsentResponseToken() {
        val result = new KerberosTicketValidation("alice", "HTTP/host@EXAMPLE.ORG", null, null);
        assertNull(result.responseToken());
    }

    @Test
    void testResponseTokenIsCopied() {
        val token = new byte[]{1, 2, 3};
        val result = new KerberosTicketValidation("alice", "HTTP/host@EXAMPLE.ORG", token, null);
        token[0] = 4;
        result.responseToken()[1] = 5;
        assertArrayEquals(new byte[]{1, 2, 3}, result.responseToken());
    }
}
