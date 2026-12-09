package org.pac4j.oauth.profile.casoauthwrapper;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.util.serializer.JsonSerializer;

import java.time.Instant;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the attributes and persistence of profiles returned by the CAS OAuth wrapper.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class CasOAuthWrapperProfileTests {

    private final CasOAuthWrapperProfileDefinition definition = new CasOAuthWrapperProfileDefinition();

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"id\":\"alice\",\"attributes\":[{\"org.unit\":\"sales\"}]}",
        "{\"id\":\"alice\",\"attributes\":{\"org.unit\":\"sales\"}}",
        "{\"id\":\"alice\",\"org.unit\":\"sales\"}"
    })
    void extractsLiteralAttributeNames(final String body) {
        assertEquals("sales", definition.extractUserProfile(body).getAttribute("org.unit"));
    }

    @Test
    void retainsArraysAndObjectsForUnmappedAttributes() {
        val profile = definition.extractUserProfile("""
            {"id":"alice","attributes":{"groups":["staff","sales"],"office":{"city":"Paris"}}}
            """);
        val groups = assertInstanceOf(ArrayNode.class, profile.getAttribute("groups"));
        val office = assertInstanceOf(ObjectNode.class, profile.getAttribute("office"));
        assertEquals("sales", groups.get(1).textValue());
        assertEquals("Paris", office.get("city").textValue());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "2025-01-15T08:30:45.123Z",
        "2025-01-15T09:30:45.123+01:00",
        "2025-01-15T08:30:45.123Z[UTC]",
        "2025-01-15T09:30:45.123456+01:00[Europe/Paris]",
        "2025-01-15T09:30:45.123+0100"
    })
    void readsTheAuthenticationInstant(final String date) {
        val profile = definition.extractUserProfile("{\"id\":\"alice\",\"authenticationDate\":\"" + date + "\"}");
        assertEquals(Date.from(Instant.parse("2025-01-15T08:30:45.123Z")), profile.getAuthenticationDate());
    }

    @Test
    void retainsTheAuthenticationDateAcrossJsonPersistence() {
        val profile = definition.extractUserProfile("{\"id\":\"alice\",\"authenticationDate\":\"2025-01-15T09:30:45.123+0100\"}");
        val serializer = new JsonSerializer(CasOAuthWrapperProfile.class);
        val restored = (CasOAuthWrapperProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertEquals(profile.getAuthenticationDate(), restored.getAuthenticationDate());
    }

    @Test
    void readsAndWritesDerivedPropertiesWithJackson() throws Exception {
        val profile = definition.extractUserProfile("""
            {"id":"alice","isFromNewLogin":true,"longTermAuthenticationRequestTokenUsed":false,
             "authenticationDate":"2025-01-15T09:30:45.123+0100","authenticationMethod":"password",
             "successfulAuthenticationHandlers":"directory"}
            """);
        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(profile);
        assertTrue(mapper.readTree(json).get("fromNewLogin").booleanValue());
        val restored = mapper.readValue(json, CasOAuthWrapperProfile.class);
        assertAll(
            () -> assertEquals(profile.isFromNewLogin(), restored.isFromNewLogin()),
            () -> assertEquals(profile.getAuthenticationDate(), restored.getAuthenticationDate()),
            () -> assertEquals(profile.getAuthenticationMethod(), restored.getAuthenticationMethod()),
            () -> assertEquals(profile.getSuccessfulAuthenticationHandlers(), restored.getSuccessfulAuthenticationHandlers()),
            () -> assertEquals(profile.isLongTermAuthenticationRequestTokenUsed(), restored.isLongTermAuthenticationRequestTokenUsed()));
    }
}
