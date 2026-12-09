package org.pac4j.oidc.profile.azuread;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.val;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests JSON persistence of Azure AD profiles.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public final class AzureAdProfileTests {

    @Test
    public void shouldReadAzureClaimsAfterJsonRoundTrip() throws Exception {
        val definition = new AzureAdProfileDefinition();
        val profile = (AzureAdProfile) definition.newProfile();
        profile.setId("user");
        definition.convertAndAdd(profile, Map.of(
            "idp", "issuer", "oid", "object", "tid", "tenant", "ver", "2.0", "unique_name", "alice",
            "ipaddr", InetAddress.getLoopbackAddress().getHostAddress(), "upn", "alice@example.org", "preferred_username", "Alice"), null);

        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(profile);
        assertEquals("alice", mapper.readTree(json).get("uniqueName").textValue());

        val restored = mapper.readValue(json, AzureAdProfile.class);
        assertEquals(profile.getAttributes(), restored.getAttributes());
        assertEquals("alice", restored.getUniqueName());
        assertEquals("Alice", restored.getUsername());
    }
}
