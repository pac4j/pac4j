package org.pac4j.cas.profile;

import lombok.val;
import org.apereo.cas.client.authentication.AttributePrincipal;
import org.apereo.cas.client.authentication.AttributePrincipalImpl;
import org.junit.jupiter.api.Test;
import org.pac4j.cas.util.CasProtocolMessages;
import org.pac4j.test.util.TestsConstants;

import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.*;

/**
 * Tests cleanup of login data on {@link CasProxyProfile}.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class CasProxyProfileTests implements TestsConstants {

    @Test
    void concurrentCleanupOnlyAffectsSubsequentProxyTicketRequests() {
        val profile = new CasProxyProfile();
        val principal = mock(AttributePrincipal.class);
        when(principal.getProxyTicketFor(PAC4J_URL)).thenReturn("PT-1");
        profile.setPrincipal(principal);

        try (val executor = Executors.newSingleThreadExecutor();
             val messages = mockStatic(CasProtocolMessages.class)) {
            // Run cleanup between the principal check and the ticket request.
            messages.when(() -> CasProtocolMessages.sent(anyString(), anyString()))
                .thenAnswer(invocation -> executor.submit(profile::removeLoginData).get(5, TimeUnit.SECONDS));

            assertEquals("PT-1", profile.getProxyTicketFor(PAC4J_URL));
        }
        assertNull(profile.getProxyTicketFor(PAC4J_URL));
    }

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
