package org.pac4j.core.profile;

import lombok.val;
import org.apache.commons.lang3.SerializationUtils;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.profile.definition.CommonProfileDefinition;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.core.util.serializer.JsonSerializer;
import org.pac4j.test.util.TestsHelper;
import org.pac4j.test.util.TestsConstants;

import java.io.ObjectInput;
import java.net.URISyntaxException;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This class tests the {@link CommonProfile} class.
 * @author Jerome Leleu
 * @since 1.0.0
 */
public final class CommonProfileTests implements TestsConstants {

    private static final String ID = "id";

    private static final String ROLE1 = "role1";

    @Test
    public void testSetId() {
        UserProfile userProfile = new CommonProfile();
        assertNull(userProfile.getId());
        userProfile.setId(ID);
        assertEquals(ID, userProfile.getId());
    }

    @Test
    public void testAddAttribute() {
        UserProfile userProfile = new CommonProfile();
        assertEquals(0, userProfile.getAttributes().size());
        userProfile.addAttribute(KEY, VALUE);
        assertEquals(1, userProfile.getAttributes().size());
        assertEquals(VALUE, userProfile.getAttributes().get(KEY));
    }

    @Test
    public void testGenderAttribute() {
        val userProfile = new CommonProfile();
        assertEquals(0, userProfile.getAttributes().size());
        userProfile.addAttribute(CommonProfileDefinition.GENDER, Gender.MALE);
        assertEquals(Gender.MALE, userProfile.getGender());
    }

    @Test
    public void testInvalidGenderAttribute() {
        val userProfile = new CommonProfile();
        assertEquals(0, userProfile.getAttributes().size());
        userProfile.addAttribute(CommonProfileDefinition.GENDER, "invalid");
        assertEquals(Gender.UNSPECIFIED, userProfile.getGender());
    }

    @Test
    public void testLocaleAttribute() {
        val userProfile = new CommonProfile();
        assertEquals(0, userProfile.getAttributes().size());
        userProfile.addAttribute(CommonProfileDefinition.LOCALE, Locale.US);
        assertEquals(Locale.US, userProfile.getLocale());
    }

    @Test
    void readsOnlyTheFirstLocaleInAList() {
        val profile = new CommonProfile();
        profile.addAttribute(CommonProfileDefinition.LOCALE, List.of(Locale.CANADA_FRENCH, Locale.US));
        assertEquals(Locale.CANADA_FRENCH, profile.getLocale());
    }

    @Test
    void returnsNullWhenTheFirstLocaleIsMissingOrInvalid() {
        for (val locales : List.of(List.of(), Arrays.asList(null, "fr-CA"), List.of(42, "fr-CA"))) {
            val profile = new CommonProfile();
            profile.addAttribute(CommonProfileDefinition.LOCALE, locales);
            assertNull(profile.getLocale());
        }
    }

    @Test
    public void testInvalidLocaleAttribute() {
        val userProfile = new CommonProfile();
        assertEquals(0, userProfile.getAttributes().size());
        userProfile.addAttribute(CommonProfileDefinition.LOCALE, "1_2_3");
        assertNull(userProfile.getLocale());
    }

    @Test
    void restoresLocaleAttributesByNameAfterJsonRoundTrip() {
        val profile = new CommonProfile();
        val locale = Locale.forLanguageTag("zh-Hant-TW");
        profile.addAttribute(CommonProfileDefinition.LOCALE, locale);
        profile.addAttribute("lang", locale);
        val serializer = new JsonSerializer(CommonProfile.class);
        val restored = (CommonProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertEquals(locale, restored.getLocale());
        assertEquals(locale, restored.getAttributeAsLocale("lang"));
    }

    @Test
    public void testPictureURLAttribute() throws URISyntaxException {
        val userProfile = new CommonProfile();
        assertEquals(0, userProfile.getAttributes().size());
        java.net.URI pictureUri = new java.net.URI("http://example.com/picture");
        userProfile.addAttribute(CommonProfileDefinition.PICTURE_URL, pictureUri);
        assertEquals(pictureUri, userProfile.getPictureUrl());
    }

    @Test
    public void testInvalidPictureURLAttribute() throws URISyntaxException {
        val userProfile = new CommonProfile();
        assertEquals(0, userProfile.getAttributes().size());
        userProfile.addAttribute(CommonProfileDefinition.PICTURE_URL, "invalid");
        assertNull(userProfile.getPictureUrl());
    }

    @Test
    public void testProfileURLAttribute() throws URISyntaxException {
        val userProfile = new CommonProfile();
        assertEquals(0, userProfile.getAttributes().size());
        java.net.URI profileUri = new java.net.URI("http://example.com/picture");
        userProfile.addAttribute(CommonProfileDefinition.PROFILE_URL, profileUri);
        assertEquals(profileUri, userProfile.getProfileUrl());
    }

    @Test
    public void testInvalidProfileURLAttribute() {
        val userProfile = new CommonProfile();
        assertEquals(0, userProfile.getAttributes().size());
        userProfile.addAttribute(CommonProfileDefinition.PROFILE_URL, "invalid");
        assertNull(userProfile.getProfileUrl());
    }

    @Test
    public void testUsernameAttribute() throws URISyntaxException {
        val userProfile = new CommonProfile();
        assertEquals(0, userProfile.getAttributes().size());
        userProfile.addAttribute(Pac4jConstants.USERNAME, "username");
        assertEquals("username", userProfile.getUsername());
    }

    @Test
    public void testInvalidUsernameAttribute() {
        val userProfile = new CommonProfile();
        assertEquals(0, userProfile.getAttributes().size());
        userProfile.addAttribute(Pac4jConstants.USERNAME, 1);
        assertEquals("1", userProfile.getUsername());
    }

    @Test
    public void testAddAttributeMultipleValues() {
        UserProfile userProfile = new CommonProfile(true);
        userProfile.addAttribute(KEY, List.of("Value1"));
        userProfile.addAttribute(KEY, Arrays.asList("Value2", "Value3"));
        assertEquals(1, userProfile.getAttributes().size());
        assertEquals(Arrays.asList("Value1", "Value2", "Value3"), userProfile.getAttribute(KEY));
    }

    @Test
    public void testAddAttributeMultipleValuesOldBehaviour() {
        UserProfile userProfile = new CommonProfile(false);
        userProfile.addAttribute(KEY, List.of("Value1"));
        userProfile.addAttribute(KEY, Arrays.asList("Value2", "Value3"));
        assertEquals(1, userProfile.getAttributes().size());
        assertEquals(Arrays.asList("Value2", "Value3"), userProfile.getAttribute(KEY));
    }

    @Test
    public void testAddAttributeDuplicateValues() {
        UserProfile userProfile = new CommonProfile(true);
        userProfile.addAttribute(KEY, List.of(VALUE));
        userProfile.addAttribute(KEY, List.of(VALUE));
        assertEquals(1, userProfile.getAttributes().size());
        assertEquals(Arrays.asList(VALUE), userProfile.getAttribute(KEY));
    }

    @Test
    public void testAddAttributeDeDuplicateValues() {
        UserProfile userProfile = new CommonProfile(true);
        userProfile.addAttribute(KEY, List.of(VALUE, "Value2"));
        userProfile.addAttribute(KEY, List.of(VALUE, "Value3"));
        assertEquals(1, userProfile.getAttributes().size());
        assertEquals(Arrays.asList(VALUE, "Value2", "Value3"), userProfile.getAttribute(KEY));
    }

    @Test
    public void testAddAuthenticationAttribute() {
        UserProfile userProfile = new CommonProfile();
        assertEquals(0, userProfile.getAuthenticationAttributes().size());
        assertNull(userProfile.getAuthenticationAttribute(KEY));
        userProfile.addAuthenticationAttribute(KEY, VALUE);
        assertEquals(VALUE, userProfile.getAuthenticationAttribute(KEY));
        assertEquals(1, userProfile.getAuthenticationAttributes().size());
        assertEquals(VALUE, userProfile.getAuthenticationAttributes().get(KEY));
    }

    @Test
    public void testAddAttributes() {
        final Map<String, Object> attributes = new HashMap<>();
        attributes.put(KEY, VALUE);
        val userProfile = new CommonProfile();
        assertEquals(0, userProfile.getAttributes().size());
        userProfile.addAttributes(attributes);
        assertEquals(1, userProfile.getAttributes().size());
        assertEquals(VALUE, userProfile.getAttributes().get(KEY));
    }

    @Test
    public void testAddAuthenticationAttributes() {
        final Map<String, Object> attributes = new HashMap<>();
        attributes.put(KEY, VALUE);
        val userProfile = new CommonProfile();
        assertEquals(0, userProfile.getAuthenticationAttributes().size());
        userProfile.addAuthenticationAttributes(attributes);
        assertEquals(1, userProfile.getAuthenticationAttributes().size());
        assertEquals(VALUE, userProfile.getAuthenticationAttributes().get(KEY));
    }

    @Test
    public void testUnsafeAddAttribute() throws UnsupportedOperationException {
        UserProfile userProfile = new CommonProfile();
        userProfile.getAttributes().put(KEY, VALUE);
    }

    @Test
    public void testUnsafeAddAuthenticationAttribute() throws UnsupportedOperationException {
        val userProfile = new CommonProfile();
        userProfile.getAuthenticationAttributes().put(KEY, VALUE);
    }

    @Test
    public void testRoles() {
        UserProfile profile = new CommonProfile();
        assertEquals(0, profile.getRoles().size());
        profile.addRole(ROLE1);
        assertEquals(1, profile.getRoles().size());
        assertTrue(profile.getRoles().contains(ROLE1));
    }

    @Test
    public void testAddRolesAfterSettingImmutableRoles() {
        val profile = new CommonProfile();
        profile.setRoles(Set.of(ROLE1));
        profile.addRole("role2");
        profile.addRoles(List.of("role3"));
        assertEquals(Set.of(ROLE1, "role2", "role3"), profile.getRoles());
    }

    @Test
    public void testReadPreviouslyStoredImmutableRoles() throws Exception {
        val savedRoles = Collections.unmodifiableSet(new LinkedHashSet<>(List.of("role2", ROLE1)));
        val input = Mockito.mock(ObjectInput.class);
        Mockito.when(input.readObject()).thenReturn(ID, new HashMap<>(), new HashMap<>(), savedRoles, null, null);
        val profile = new CommonProfile();
        profile.readExternal(input);

        profile.addRole("role3");
        assertEquals(List.of("role2", ROLE1, "role3"), List.copyOf(profile.getRoles()));
    }

    @Test
    public void testDateAtEpochAfterJsonRoundTrip() {
        val profile = new CommonProfile();
        val date = new Date(0L);
        profile.addAttribute(KEY, date);
        val serializer = new JsonSerializer(CommonProfile.class);
        val restored = (CommonProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertEquals(date, restored.getAttributeAsDate(KEY));
    }

    @Test
    public void testRme() {
        UserProfile profile = new CommonProfile();
        assertFalse(profile.isRemembered());
        profile.setRemembered(true);
        assertTrue(profile.isRemembered());
    }

    @Test
    public void testTypeId() {
        UserProfile profile = new CommonProfile();
        profile.setId(ID);
        assertEquals("org.pac4j.core.profile.CommonProfile" + Pac4jConstants.TYPED_ID_SEPARATOR + ID, profile.getTypedId());
    }

    @Test
    public void testNullId() {
        UserProfile profile = new CommonProfile();
        TestsHelper.expectException(() -> profile.setId(null), TechnicalException.class, "id cannot be blank");
    }

    @Test
    public void testBlankRole() {
        UserProfile profile = new CommonProfile();
        TestsHelper.expectException(() -> profile.addRole(Pac4jConstants.EMPTY_STRING), TechnicalException.class, "role cannot be blank");
    }

    @Test
    public void testNullRoles() {
        UserProfile profile = new CommonProfile();
        TestsHelper.expectException(() -> profile.addRoles(null), TechnicalException.class, "roles cannot be null");
    }

    @Test
    public void serializeProfile() {
        val profile = new CommonProfile();
        val profile2 = SerializationUtils.roundtrip(profile);
        assertNotNull(profile2);
    }

    @Test
    public void testSetNullLinkedIdWhenAlreadySet() {
        UserProfile profile = new CommonProfile();
        profile.setLinkedId("dummyLinkecId");
        profile.setLinkedId(null);
        assertNull(profile.getLinkedId());
    }

    @Test
    public void testSetNullLinkedIdWhenNotAlreadySet() {
        UserProfile profile = new CommonProfile();
        profile.setLinkedId(null);
        assertNull(profile.getLinkedId());
    }
}
