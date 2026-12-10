package org.pac4j.openid4vp.profile;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.util.JSONObjectUtils;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.AttributeLocation;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.pac4j.openid4vp.profile.EudiPidProfileDefinition.*;

/**
 * Tests {@link EudiPidProfile}: the PID definition builds it, and its accessors give the converted values.
 *
 * @author Jerome LELEU
 * @since 6.6.0
 */
class EudiPidProfileTests {

    @Test
    void testReadsDisclosedAttributesFromThePidNamespace() {
        val definition = new EudiPidProfileDefinition();
        val profile = (EudiPidProfile) definition.newProfile();
        val pid = Map.of(GIVEN_NAME, "Jeanne", FAMILY_NAME, "Martin", AGE_OVER_18, false, AGE_IN_YEARS, 17L);
        definition.convertAndAdd(profile, AttributeLocation.PROFILE_ATTRIBUTE, PID_DOCTYPE, pid);
        definition.convertAndAdd(profile, AttributeLocation.PROFILE_ATTRIBUTE, "other.namespace", Map.of(BIRTH_PLACE, "Paris"));

        assertEquals("Jeanne", profile.getGivenName());
        assertEquals("Jeanne", profile.getFirstName());
        assertEquals("Martin", profile.getFamilyName());
        assertEquals(Boolean.FALSE, profile.isAgeOver18());
        assertEquals(17, profile.getAgeInYears());
        assertNull(profile.getBirthPlace());
        assertEquals(pid, profile.getAttribute(PID_DOCTYPE));

        definition.convertAndAdd(profile, AttributeLocation.PROFILE_ATTRIBUTE, GIVEN_NAME, "Anne");
        assertEquals("Anne", profile.getGivenName());
    }

    @Test
    void testCommonFirstNameUsesTheDisclosedGivenName() {
        val profile = new EudiPidProfile();
        profile.addAttribute(GIVEN_NAME, "Jeanne");
        assertEquals("Jeanne", profile.getFirstName());
        profile.addAttribute(FIRST_NAME, "Anne");
        assertEquals("Anne", profile.getFirstName());
    }

    @Test
    void testNumericSdJwtAge() throws Exception {
        val definition = new EudiPidProfileDefinition();
        val profile = (EudiPidProfile) definition.newProfile();
        val age = JSONObjectUtils.parse("{\"age_in_years\":34}").get(AGE_IN_YEARS);
        definition.convertAndAdd(profile, AttributeLocation.PROFILE_ATTRIBUTE, AGE_IN_YEARS, age);
        assertEquals(34, profile.getAgeInYears());
    }

    @Test
    void testTheProfileReadsBackItsJacksonRepresentation() throws Exception {
        val profile = new EudiPidProfile();
        profile.setId("user");
        profile.addAttribute(GIVEN_NAME, "Jeanne");
        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(profile);
        assertEquals("Jeanne", mapper.readTree(json).get("givenName").textValue());

        val restored = mapper.readValue(json, EudiPidProfile.class);
        assertEquals(profile.getAttributes(), restored.getAttributes());
        assertEquals("Jeanne", restored.getGivenName());
    }

    @Test
    void testTheDefinitionBuildsAPidProfile() {
        assertInstanceOf(EudiPidProfile.class, new EudiPidProfileDefinition().newProfile());
    }

    @Test
    void testTheAccessorsReturnTheConvertedAttributes() {
        val definition = new EudiPidProfileDefinition();
        val profile = (EudiPidProfile) definition.newProfile();
        // the values arrive as strings and the definition converts them
        definition.convertAndAdd(profile, AttributeLocation.PROFILE_ATTRIBUTE, GIVEN_NAME, "Jeanne");
        definition.convertAndAdd(profile, AttributeLocation.PROFILE_ATTRIBUTE, AGE_OVER_18, "true");
        definition.convertAndAdd(profile, AttributeLocation.PROFILE_ATTRIBUTE, AGE_IN_YEARS, "34");

        assertEquals("Jeanne", profile.getGivenName());
        assertEquals(Boolean.TRUE, profile.isAgeOver18());
        assertEquals(34, profile.getAgeInYears());
        // an attribute the holder did not disclose
        assertNull(profile.getNationality());
    }
}
