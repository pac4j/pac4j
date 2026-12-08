package org.pac4j.kerberos.credentials;

import lombok.ToString;
import org.pac4j.core.credentials.Credentials;

import java.io.Serial;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Credentials containing the kerberos ticket.
 *
 * @author Garry Boyce
 * @since 2.1.0
 */
@ToString(exclude = "kerberosTicket")
public class KerberosCredentials extends Credentials {
    private byte[] kerberosTicket;
    /**
     *
     */
    @Serial
    private static final long serialVersionUID = -4264156105410684508L;

    /**
     * <p>Constructor for KerberosCredentials.</p>
     *
     * @param kerberosTicket an array of {@code byte} objects
     */
    public KerberosCredentials(byte[] kerberosTicket) {
        this.kerberosTicket = kerberosTicket.clone();
    }

    /**
     * <p>getKerberosTicketAsString.</p>
     *
     * @return a {@link String} object
     */
    public String getKerberosTicketAsString() {
        return new String(kerberosTicket, StandardCharsets.UTF_8);
    }

    /** {@inheritDoc} */
    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        return Arrays.equals(kerberosTicket, ((KerberosCredentials) o).kerberosTicket);
    }

    @Override
    protected boolean canEqual(final Object other) {
        return other != null && getClass() == other.getClass();
    }

    /** {@inheritDoc} */
    @Override
    public int hashCode() {
        return Arrays.hashCode(kerberosTicket);
    }

    /**
     * <p>Getter for the field <code>kerberosTicket</code>.</p>
     *
     * @return an array of {@code byte} objects
     */
    public byte[] getKerberosTicket() {
        return kerberosTicket.clone();
    }
}
