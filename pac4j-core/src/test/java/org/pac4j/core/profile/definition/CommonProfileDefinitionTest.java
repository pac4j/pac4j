package org.pac4j.core.profile.definition;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.profile.AttributeLocation;
import org.pac4j.core.profile.BasicUserProfile;
import org.pac4j.core.profile.CommonProfile;
import org.pac4j.core.profile.converter.AttributeConverter;

import java.util.ArrayList;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests {@link CommonProfileDefinition}.
 *
 * @author Jerome LELEU
 * @since 5.0.0
 */
public class CommonProfileDefinitionTest {

    @Test
    public void testNewProfile() {
        final ProfileDefinition definition = new CommonProfileDefinition();
        val profile = definition.newProfile();
        assertTrue(profile instanceof CommonProfile);
    }

    @Test
    public void testRestoreProfile() {
        final ProfileDefinition definition = new CommonProfileDefinition();
        definition.setRestoreProfileFromTypedId(true);
        val profile = definition.newProfile(BasicUserProfile.class.getName() + "#");
        assertFalse(profile instanceof CommonProfile);
        assertTrue(profile instanceof BasicUserProfile);
    }

    @Test
    public void testRestoreWithoutTypedIdUsesConfiguredFactory() {
        val expected = new BasicUserProfile();
        val definition = new CommonProfileDefinition(parameters -> expected);
        definition.setRestoreProfileFromTypedId(true);
        assertSame(expected, definition.newProfile());
    }

    @Test
    public void testMissingOptionalParameterAfterId() {
        val definition = new CommonProfileDefinition();
        assertNull(definition.getParameter(new Object[] {"sample-id"}, 1));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    public void testRedefiningAttributeKeepsPositionAndUpdatesConverter(final boolean primary) {
        val definition = new CommonProfileDefinition();
        val names = primary ? definition.getPrimaryAttributes() : definition.getSecondaryAttributes();
        val expected = new ArrayList<>(names);
        expected.add("contact");
        expected.add("address");
        final BiConsumer<String, AttributeConverter> register = primary ? definition::primary : definition::secondary;
        register.accept("contact", value -> "original");
        register.accept("address", value -> value);
        register.accept("contact", value -> "updated");

        assertEquals(expected, names);
        val profile = definition.newProfile();
        definition.convertAndAdd(profile, AttributeLocation.PROFILE_ATTRIBUTE, "contact", "name");
        assertEquals("updated", profile.getAttribute("contact"));
    }

    @Test
    public void testRestoreProfileNoSeparator() {
        final ProfileDefinition definition = new CommonProfileDefinition();
        definition.setRestoreProfileFromTypedId(true);
        val profile = definition.newProfile(BasicUserProfile.class.getName());
        assertTrue(profile instanceof CommonProfile);
    }

    @Test
    public void testRestoreProfileBadType() {
        final ProfileDefinition definition = new CommonProfileDefinition();
        definition.setRestoreProfileFromTypedId(true);
        val profile = definition.newProfile(String.class.getName() + "#");
        assertTrue(profile instanceof CommonProfile);
    }

    @Test
    public void testAttributesMapping() {
        val def = new CommonProfileDefinition();
        def.getAttributesMapper().put("firstName", "prenom");
        val profile = new CommonProfile();
        def.convertAndAdd(profile, AttributeLocation.PROFILE_ATTRIBUTE, "firstName", "Jerome");
        assertEquals("Jerome", profile.getAttribute("prenom"));
        assertNull(profile.getAttribute("firstName"));
    }

    @Test
    public void testNoAttributesMapping() {
        val def = new CommonProfileDefinition();
        def.setAttributesMapper(null);
        val profile = new CommonProfile();
        def.convertAndAdd(profile, AttributeLocation.PROFILE_ATTRIBUTE, "firstName", "Jerome");
        assertEquals("Jerome", profile.getAttribute("firstName"));
        assertNull(profile.getAttribute("prenom"));
    }
}
