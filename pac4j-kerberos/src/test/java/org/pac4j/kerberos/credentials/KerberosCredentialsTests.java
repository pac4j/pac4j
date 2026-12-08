package org.pac4j.kerberos.credentials;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.credentials.Credentials;

import java.io.Serial;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Tests equality and hashing of binary Kerberos credentials.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
final class KerberosCredentialsTests {

    @Test
    void comparesAllByteValuesWithoutTextConversion() {
        val credentials = new HashSet<KerberosCredentials>();
        for (int i = Byte.MIN_VALUE; i <= Byte.MAX_VALUE; i++) {
            credentials.add(new KerberosCredentials(new byte[] {(byte) i}));
        }
        assertEquals(256, credentials.size());
    }

    @Test
    void equalTicketBytesHaveEqualHashCodes() {
        val first = new KerberosCredentials(new byte[] {1, 2, 3});
        val second = new KerberosCredentials(new byte[] {1, 2, 3});
        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
    }

    @Test
    void equalityWithAnotherCredentialTypeIsSymmetric() {
        val kerberos = new KerberosCredentials(new byte[] {1, 2, 3});
        val other = new Credentials() {
            @Serial
            private static final long serialVersionUID = 1L;
        };
        assertNotEquals(kerberos, other);
        assertNotEquals(other, kerberos);
    }
}
