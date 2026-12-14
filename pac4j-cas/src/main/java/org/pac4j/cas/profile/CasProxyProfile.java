package org.pac4j.cas.profile;

import lombok.EqualsAndHashCode;
import lombok.val;
import org.apereo.cas.client.authentication.AttributePrincipal;
import org.pac4j.cas.util.CasProtocolMessages;

import java.io.Serial;

/**
 * <p>This class is the user profile for sites using CAS protocol with proxy capabilities.</p>
 * <p>It is returned by the {@link org.pac4j.cas.client.CasClient} coupled with the {@link org.pac4j.cas.client.CasProxyReceptor}.</p>
 * <p>After the CAS principal has been set through the {@link #setPrincipal(AttributePrincipal)} method, proxy tickets can be retrieved for
 * various CAS services by using the {@link #getProxyTicketFor(String)} method.</p>
 *
 * @see org.pac4j.cas.client.CasClient
 * @see org.pac4j.cas.client.CasProxyReceptor
 * @author Jerome Leleu
 * @since 1.4.0
 */
@EqualsAndHashCode(callSuper = true)
public class CasProxyProfile extends CasProfile {

    @Serial
    private static final long serialVersionUID = 4956675835922254493L;

    protected volatile AttributePrincipal attributePrincipal;

    /**
     * Store the CAS principal.
     *
     * @param attributePrincipal the principal with attributes
     */
    public void setPrincipal(final AttributePrincipal attributePrincipal) {
        this.attributePrincipal = attributePrincipal;
    }

    /** {@inheritDoc} */
    @Override
    public void removeLoginData() {
        attributePrincipal = null;
    }

    /**
     * Get a proxy ticket for a given service.
     *
     * @param service the CAS service
     * @return the proxy ticket for the given service
     */
    public String getProxyTicketFor(final String service) {
        val principal = attributePrincipal;
        if (principal != null) {
            CasProtocolMessages.sent(CasProtocolMessages.CAS_SERVER, "proxy ticket request for the service: " + service);
            val pt = principal.getProxyTicketFor(service);
            CasProtocolMessages.received(CasProtocolMessages.CAS_SERVER, "proxy ticket: " + pt);
            return pt;
        }
        return null;
    }
}
