package org.pac4j.core.profile;

import lombok.RequiredArgsConstructor;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.test.util.TestsConstants;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/**
 * Tests {@link ProfileHelper}.
 *
 * @author Jerome Leleu
 * @since 1.9.0
 */
public final class ProfileHelperTests implements TestsConstants {

    @RequiredArgsConstructor
    private static final class CustomProfile extends CommonProfile {

        private final String customField;
    }

    @Test
    public void testIsTypedIdOf() {
        assertFalse(ProfileHelper.isTypedIdOf(VALUE, CommonProfile.class));
        assertFalse(ProfileHelper.isTypedIdOf(null, CommonProfile.class));
        assertFalse(ProfileHelper.isTypedIdOf(VALUE, null));
        assertTrue(ProfileHelper.isTypedIdOf("org.pac4j.core.profile.CommonProfile" + Pac4jConstants.TYPED_ID_SEPARATOR,
            CommonProfile.class));
    }

    @Test
    public void testBuildUserProfileByClassCompleteName() {
        UserProfile profile = new CommonProfile();
        profile.setId(ID);
        profile.addAttribute(NAME, VALUE);
        val profile2 = ProfileHelper.buildUserProfileByClassCompleteName(CommonProfile.class.getName());
        assertNotNull(profile2);
    }

    @Test
    public void testCopyHasItsOwnState() {
        val profile = new CommonProfile();
        profile.setId(ID);
        profile.setClientName(NAME);
        profile.addAttribute(NAME, VALUE);
        profile.addAuthenticationAttribute(NAME, VALUE);
        profile.addRole(ROLE);

        val copy = (CommonProfile) ProfileHelper.copy(profile);
        assertNotSame(profile, copy);
        assertEquals(profile, copy);

        copy.setClientName(VALUE);
        copy.removeAttribute(NAME);
        copy.removeAuthenticationAttribute(NAME);
        copy.addRole(VALUE);
        assertEquals(NAME, profile.getClientName());
        assertEquals(VALUE, profile.getAttribute(NAME));
        assertEquals(VALUE, profile.getAuthenticationAttribute(NAME));
        assertEquals(Set.of(ROLE), profile.getRoles());
    }

    @Test
    public void testCopyKeepsTheFieldsOfACustomProfile() {
        val profile = new CustomProfile(VALUE);

        assertEquals(VALUE, ((CustomProfile) ProfileHelper.copy(profile)).customField);
    }

    @Test
    public void testCopyReturnsAnotherKindOfProfileAsItIs() {
        val profile = mock(UserProfile.class);

        assertSame(profile, ProfileHelper.copy(profile));
    }

    @Test
    public void testSanitizeNullIdentifier() {
        assertNull(ProfileHelper.sanitizeIdentifier(null));
    }

    @Test
    public void testSanitizeNullProfile() {
        assertEquals("123", ProfileHelper.sanitizeIdentifier(123));
    }

    @Test
    public void testSanitize() {
        assertEquals("yes", ProfileHelper.sanitizeIdentifier("org.pac4j.core.profile.CommonProfile#yes"));
    }

    @Test
    public void testSanitize2() {
        assertEquals("yes", ProfileHelper.sanitizeIdentifier("org.pac4j.core.profile.fake.FakeProfile#yes"));
    }

    @Test
    public void testFullIdDistinguishesClientsAndPreservesRawId() {
        val profile = new CommonProfile();
        profile.setId("42#part|two");
        val className = CommonProfile.class.getName();
        val typedId = className + "#42#part|two";
        assertEquals(typedId, profile.getFullId());
        assertEquals(profile.getId(), ProfileHelper.sanitizeIdentifier(typedId));

        profile.setClientName("Staff#EU|1");
        val fullId = profile.getFullId();
        assertEquals(className + "|Staff%23EU|1#42#part|two", fullId);
        assertTrue(ProfileHelper.isTypedIdOf(fullId, CommonProfile.class));
        assertEquals(profile.getId(), ProfileHelper.sanitizeIdentifier(fullId));

        profile.setClientName("Staff%23EU|1");
        assertNotEquals(fullId, profile.getFullId());
        assertEquals(typedId, profile.getTypedId());
    }

    @Test
    public void testFlatIntoOneProfileOneAnonymousProfile() {
        final List<CommonProfile> profiles = List.of(new AnonymousProfile());
        assertEquals(new AnonymousProfile(), ProfileHelper.flatIntoOneProfile(profiles).get());
    }

    @Test
    public void testFlatIntoOneProfileNAnonymousProfiles() {
        final List<CommonProfile> profiles = Arrays.asList( null, new AnonymousProfile(), null, new AnonymousProfile() );
        assertEquals(new AnonymousProfile(), ProfileHelper.flatIntoOneProfile(profiles).get());
    }

    @Test
    public void testFlatIntoOneProfileOneProfile() {
        val profile1 = new CommonProfile();
        profile1.setId("ONE");
        val profiles = List.of(profile1);
        assertEquals(profile1, ProfileHelper.flatIntoOneProfile(profiles).get());
    }

    @Test
    public void testFlatIntoOneProfileNProfiles() {
        val profile2 = new CommonProfile();
        profile2.setId("TWO");
        val profiles = Arrays.asList( new AnonymousProfile(), null, profile2 );
        assertEquals(profile2, ProfileHelper.flatIntoOneProfile(profiles).get());
    }
}
