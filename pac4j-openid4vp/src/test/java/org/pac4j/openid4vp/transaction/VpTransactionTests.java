package org.pac4j.openid4vp.transaction;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.openid4vp.config.ResponseMode;
import org.pac4j.openid4vp.profile.VerifiableCredentialProfile;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the representation of a presentation transaction in storage and diagnostics.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class VpTransactionTests {

    @Test
    void testRestoreStoredResponseWithJackson() throws Exception {
        val mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        val profile = new VerifiableCredentialProfile();
        profile.setId("user-1");
        val transaction = new VpTransaction().setId("tx-1").setExpiresAt(Instant.parse("2026-01-15T10:00:00Z"))
            .setRawVpToken("sample-presentation").setVerifiedCredentials(Map.of()).setUserProfile(profile);
        val response = transaction.toResponse();

        val json = mapper.writeValueAsString(response);
        val tree = mapper.readTree(json);
        assertTrue(tree.required("answered").asBoolean());
        assertTrue(tree.required("validated").asBoolean());

        val restored = mapper.readValue(json, VpTransaction.class);
        assertEquals(response.getExpiresAt(), restored.getExpiresAt());
        assertEquals("sample-presentation", restored.getRawVpToken());
        assertTrue(restored.isAnswered());
        assertTrue(restored.isValidated());
        assertEquals(profile.getId(), restored.getUserProfile().getId());
    }

    @Test
    void testDiagnosticShowsTheTransactionWithoutItsPresentationOrReturnCode() {
        val transaction = new VpTransaction().setId("tx-1").setStatus(VpTransaction.Status.RESPONSE_RECEIVED)
            .setResponseMode(ResponseMode.DIRECT_POST).setRawVpToken("sample-presentation").setResponseCode("sample-code")
            .setNonce("sample-nonce").setRequestParameters("sample-request");

        val diagnostic = transaction.toString();
        assertTrue(diagnostic.contains("tx-1"));
        assertTrue(diagnostic.contains("RESPONSE_RECEIVED"));
        assertFalse(diagnostic.contains("sample-"));
    }
}
