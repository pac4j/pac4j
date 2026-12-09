package org.pac4j.kerberos.credentials.authenticator;

import lombok.Getter;
import lombok.experimental.Accessors;
import org.ietf.jgss.GSSContext;

import javax.security.auth.Subject;
import javax.security.auth.kerberos.KerberosPrincipal;
import java.util.HashSet;
import java.util.Set;

/**
 * Result of ticket validation
 *
 * @author Garry Boyce
 * @since 2.1.0
 */
public class KerberosTicketValidation {

    @Getter
    @Accessors(fluent = true)
    private final String username;
    private final byte[] responseToken;
    @Getter
    private final GSSContext gssContext;
    private final String servicePrincipal;

    /**
     * <p>Constructor for KerberosTicketValidation.</p>
     *
     * @param username a {@link String} object
     * @param servicePrincipal a {@link String} object
     * @param responseToken an array of {@code byte} objects
     * @param gssContext a GSSContext object
     */
    public KerberosTicketValidation(String username, String servicePrincipal, byte[] responseToken, GSSContext gssContext) {
        this.username = username;
        this.servicePrincipal = servicePrincipal;
        if (responseToken != null) {
            this.responseToken = responseToken.clone();
        } else {
            this.responseToken = null;
        }
        this.gssContext = gssContext;
    }

    /**
     * <p>responseToken.</p>
     *
     * @return a copy of the response token, or {@code null} if none was generated
     */
    public byte[] responseToken() {
        return responseToken != null ? responseToken.clone() : null;
    }

    /**
     * <p>subject.</p>
     *
     * @return a {@link Subject} object
     */
    public Subject subject() {
        final Set<KerberosPrincipal> princs = new HashSet<>();
        princs.add(new KerberosPrincipal(servicePrincipal));
        return new Subject(false, princs, new HashSet<>(), new HashSet<>());
    }
}
