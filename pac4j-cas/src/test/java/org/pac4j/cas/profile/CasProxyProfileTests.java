package org.pac4j.cas.profile;

import lombok.val;
import org.apereo.cas.client.authentication.AttributePrincipalImpl;
import org.junit.jupiter.api.Test;
import org.pac4j.test.util.TestsConstants;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests cleanup of login data on {@link CasProxyProfile}.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class CasProxyProfileTests implements TestsConstants {

    @Test
    void clearsTheLoginPrincipalAndRetainsProfileData() {
        val profile = new CasProxyProfile();
        profile.setPrincipal(new AttributePrincipalImpl(USERNAME));
        profile.setId(ID);
        profile.addAttribute("department", "finance");

        profile.removeLoginData();

        assertNull(profile.attributePrincipal);
        assertEquals(ID, profile.getId());
        assertEquals("finance", profile.getAttribute("department"));
    }
}
