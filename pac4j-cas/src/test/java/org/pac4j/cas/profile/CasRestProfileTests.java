package org.pac4j.cas.profile;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.CommonProfile;
import org.pac4j.test.util.TestsConstants;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

/**
 * General test cases for {@link CasRestProfile}.
 *
 * @author Jacob Severson
 * @since 1.8.0
 */
public final class CasRestProfileTests implements TestsConstants {

    @Test
    public void testClearProfile() {
        val profile = new CasRestProfile(ID, USERNAME);
        profile.removeLoginData();
        assertNull(profile.getTicketGrantingTicketId());
    }

    @Test
    public void cleanedAndNewProfilesCanBeAddedToASet() {
        val cleaned = new CasRestProfile(ID, USERNAME);
        cleaned.removeLoginData();
        val fresh = new CasRestProfile();
        val profiles = new HashSet<CasRestProfile>();

        assertTrue(profiles.add(cleaned));
        assertTrue(profiles.add(fresh));
        assertFalse(profiles.add(cleaned));
        assertNotEquals(cleaned, fresh);
        assertNotEquals(fresh, cleaned);
    }

    @Test
    public void comparesTicketlessAndTicketedProfilesInBothDirections() {
        val ticketed = new CasRestProfile(ID, USERNAME);
        val cleaned = new CasRestProfile(ID, USERNAME);
        cleaned.removeLoginData();

        assertNotEquals(ticketed, cleaned);
        assertNotEquals(cleaned, ticketed);
    }

    @Test
    public void equalityWithCommonProfilesIsSymmetric() {
        val rest = new CasRestProfile(ID, USERNAME);
        rest.removeLoginData();
        val common = new CommonProfile();
        common.setId(USERNAME);

        assertNotEquals(rest, common);
        assertNotEquals(common, rest);
    }

    @Test
    public void ticketAloneDeterminesEqualityWhenPresent() {
        val profile = new CasRestProfile(ID, USERNAME);
        val sameTicket = new CasRestProfile(ID, "other");

        assertEquals(profile, sameTicket);
        assertEquals(ID.hashCode(), profile.hashCode());
        assertEquals(profile.hashCode(), sameTicket.hashCode());
        assertNotEquals(profile, new CasRestProfile("another-ticket", USERNAME));
    }
}
