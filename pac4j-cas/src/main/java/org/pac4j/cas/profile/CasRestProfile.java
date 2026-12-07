package org.pac4j.cas.profile;

import lombok.ToString;
import lombok.val;
import org.pac4j.core.profile.CommonProfile;

import java.io.Serial;

/**
 * This is {@link CasRestProfile} that represents
 * the CAS TGT when it's obtained via the rest api.
 *
 * @author Misagh Moayyed
 * @since 1.8.0
 */
@ToString(callSuper = true)
public final class CasRestProfile extends CommonProfile {

    @Serial
    private static final long serialVersionUID = -1688563185891330018L;
    private static final String TGT_KEY = "$tgt_key";

    /**
     * <p>Constructor for CasRestProfile.</p>
     */
    public CasRestProfile() {
    }

    /**
     * <p>Constructor for CasRestProfile.</p>
     *
     * @param ticketGrantingTicketId a {@link String} object
     * @param userName a {@link String} object
     */
    public CasRestProfile(final String ticketGrantingTicketId, final String userName) {
        addAttribute(TGT_KEY, ticketGrantingTicketId);
        setId(userName);
    }

    /**
     * <p>getTicketGrantingTicketId.</p>
     *
     * @return a {@link String} object
     */
    public String getTicketGrantingTicketId() {
        return (String) getAttribute(TGT_KEY);
    }

    /** {@inheritDoc} */
    @Override
    public void removeLoginData() {
        removeAttribute(TGT_KEY);
    }

    /** {@inheritDoc} */
    @Override
    public int hashCode() {
        val ticketId = getTicketGrantingTicketId();
        return ticketId != null ? ticketId.hashCode() : System.identityHashCode(this);
    }

    /** {@inheritDoc} */
    @Override
    public boolean equals(final Object obj) {
        if (obj == this) {
            return true;
        }
        if (!(obj instanceof CasRestProfile profile)) {
            return false;
        }
        val ticketId = getTicketGrantingTicketId();
        return ticketId != null && ticketId.equals(profile.getTicketGrantingTicketId());
    }

    @Override
    protected boolean canEqual(final Object other) {
        return other instanceof CasRestProfile;
    }
}
