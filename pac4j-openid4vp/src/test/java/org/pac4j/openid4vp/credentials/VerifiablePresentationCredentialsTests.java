package org.pac4j.openid4vp.credentials;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.CommonProfile;
import org.pac4j.openid4vp.transaction.VpTransaction;
import org.pac4j.openid4vp.verifier.VerifiedCredential;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests the diagnostic representation of presentation credentials during the callback.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class VerifiablePresentationCredentialsTests {

    @Test
    void testDiagnosticsOnlyIdentifyTheTransactionBeforeAndAfterValidation() {
        val transaction = new VpTransaction().setId("transaction-1").setNonce("sample-nonce").setRawVpToken("sample-response");
        val credentials = new VerifiablePresentationCredentials(transaction);
        val expected = "VerifiablePresentationCredentials(transactionId=transaction-1)";
        assertEquals(expected, credentials.toString());

        credentials.setVpToken(Map.of("pid", List.of("sample-presentation")));
        credentials.setVerifiedCredentials(Map.of("pid", List.of(new VerifiedCredential().setClaims(Map.of("given_name", "Alex")))));
        val profile = new CommonProfile();
        profile.setId("sample-user");
        credentials.setUserProfile(profile);
        assertEquals(expected, credentials.toString());
    }
}
