package org.pac4j.core.profile;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.pac4j.core.client.BaseClient;
import org.pac4j.core.config.Config;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.FrameworkParameters;
import org.pac4j.core.context.session.SessionStore;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;

/**
 * Tests {@link ProfileManager}.
 *
 * @author Jerome Leleu
 * @since 1.9.0
 */
public final class ProfileManagerTests {

    private static final String ID1 = "ID1";
    private static final String ID2 = "ID2";
    private static final String ID3 = "ID3";
    private static final String CLIENT1 = "client1";
    private static final String CLIENT2 = "client2";
    private CommonProfile profile1;
    private CommonProfile profile2;
    private CommonProfile profile3;

    private MockWebContext context;

    private SessionStore sessionStore;

    private ProfileManager profileManager;

    private Map<String, CommonProfile> profiles;

    @BeforeEach
    public void setUp() {
        profile1 = new CommonProfile();
        profile1.setId(ID1);
        profile1.setClientName(CLIENT1);
        profile2 = new CommonProfile();
        profile2.setId(ID2);
        profile2.setClientName(CLIENT2);
        profile3 = new CommonProfile();
        profile3.setId(ID3);
        profile3.setClientName(CLIENT1);
        context = MockWebContext.create();
        sessionStore = new MockSessionStore();
        profileManager = new ProfileManager(context, sessionStore);
        profiles = new TreeMap<>();
    }

    @Test
    public void testBuildFromFrameworkParameters() {
        val parameters = Mockito.mock(FrameworkParameters.class);
        val config = new Config()
            .setWebContextFactory(p -> {
                assertSame(parameters, p);
                return context;
            })
            .setSessionStoreFactory(p -> {
                assertSame(parameters, p);
                return sessionStore;
            })
            .setProfileManagerFactory((ctx, store) -> {
                assertSame(context, ctx);
                assertSame(sessionStore, store);
                return profileManager;
            });

        assertSame(profileManager, config.getProfileManagerFactory().build(config, parameters));
    }

    @Test
    public void testBuildRenewsProfileWithConfiguredClient() {
        val expired = Mockito.mock(CommonProfile.class);
        Mockito.when(expired.isExpired()).thenReturn(true);
        Mockito.when(expired.getClientName()).thenReturn(CLIENT1);
        profileManager.save(true, expired, false);
        val client = Mockito.mock(BaseClient.class);
        Mockito.when(client.getName()).thenReturn(CLIENT1);
        Mockito.when(client.renewUserProfile(any(), eq(expired))).thenReturn(Optional.of(profile1));
        val config = new Config(client)
            .setWebContextFactory(p -> context)
            .setSessionStoreFactory(p -> sessionStore)
            .setProfileManagerFactory(ProfileManager::new);

        val manager = config.getProfileManagerFactory().build(config, Mockito.mock(FrameworkParameters.class));
        assertEquals(Optional.of(profile1), manager.getProfile());
    }

    @Test
    public void testGetProfilesWithOrWithoutSession() {
        context.setRequestAttribute(Pac4jConstants.USER_PROFILES, new LinkedHashMap<>(Map.of(CLIENT1, profile1)));
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, new LinkedHashMap<>(Map.of(CLIENT2, profile2)));

        assertEquals(List.of(profile1), profileManager.getProfiles(false));
        assertEquals(List.of(profile1, profile2), profileManager.getProfiles(true));
        assertEquals(List.of(profile1, profile2), profileManager.getProfiles());
    }

    @Test
    public void testGetNullProfile() {
        assertFalse(profileManager.getProfile().isPresent());
    }

    @Test
    public void testGetNoProfile() {
        context.setRequestAttribute(Pac4jConstants.USER_PROFILES, profiles);
        assertFalse(profileManager.getProfile().isPresent());
    }

    @Test
    public void testGetOneProfileFromSession() {
        profiles.put(CLIENT1, profile1);
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles);
        assertEquals(profile1, profileManager.getProfile().get());
        assertTrue(profileManager.isAuthenticated());
    }

    @Test
    public void testExpiredRequestProfileDoesNotCreateSession() {
        val expired = Mockito.mock(CommonProfile.class);
        Mockito.when(expired.isExpired()).thenReturn(true);
        profileManager.save(false, expired, false);

        assertTrue(profileManager.getProfiles().isEmpty());
        assertTrue(sessionStore.getSessionId(context, false).isEmpty());
    }

    @Test
    public void testExpiringSessionProfilePreservesRequestOnlyProfile() {
        val expired = Mockito.mock(CommonProfile.class);
        Mockito.when(expired.isExpired()).thenReturn(true);
        Mockito.when(expired.getClientName()).thenReturn(CLIENT2);
        profileManager.save(true, expired, false);
        profileManager.save(false, profile1, false);

        assertEquals(List.of(profile1), profileManager.getProfiles());
        assertTrue(new ProfileManager(MockWebContext.create(), sessionStore).getProfiles().isEmpty());
    }

    @Test
    public void testRenewedRequestProfileStaysInRequest() {
        profileManager.save(true, profile2, false);
        val expired = Mockito.mock(CommonProfile.class);
        Mockito.when(expired.isExpired()).thenReturn(true);
        Mockito.when(expired.getClientName()).thenReturn(CLIENT1);
        val client = Mockito.mock(BaseClient.class);
        Mockito.when(client.getName()).thenReturn(CLIENT1);
        Mockito.when(client.renewUserProfile(any(), eq(expired))).thenReturn(Optional.of(profile1));
        profileManager.setConfig(new Config(client));
        profileManager.save(false, expired, false);

        assertEquals(List.of(profile1, profile2), profileManager.getProfiles());
        assertEquals(List.of(profile2), new ProfileManager(MockWebContext.create(), sessionStore).getProfiles());
    }

    @Test
    public void testGetProfileByTypeIgnoresTheOtherTypes() {
        val typedProfile = new TypedProfile();
        profiles.put(CLIENT1, profile1);
        profiles.put(CLIENT2, typedProfile);
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles);
        assertSame(typedProfile, profileManager.getProfile(TypedProfile.class).orElseThrow());
        assertSame(profile1, profileManager.getProfile(CommonProfile.class).orElseThrow());
    }

    @Test
    public void testGetProfileByTypeIsEmptyWithoutProfileOfThisType() {
        profiles.put(CLIENT1, profile1);
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles);
        assertTrue(profileManager.getProfile(TypedProfile.class).isEmpty());
    }

    @Test
    public void testGetProfileByTypeIgnoresTheAnonymousProfileIfPossible() {
        val anonymousProfile = new AnonymousProfile();
        profiles.put("first", anonymousProfile);
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles);
        assertSame(anonymousProfile, profileManager.getProfile(CommonProfile.class).orElseThrow());

        profiles.put(CLIENT1, profile1);
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles);
        assertSame(profile1, profileManager.getProfile(CommonProfile.class).orElseThrow());
    }

    private static final class TypedProfile extends CommonProfile {
    }

    @Test
    public void testGetOneExpiredProfileFromSession() {
        profile1 = Mockito.mock(CommonProfile.class);
        Mockito.when(profile1.getId()).thenReturn(ID1);
        Mockito.when(profile1.getClientName()).thenReturn(CLIENT1);
        Mockito.when(profile1.isExpired()).thenReturn(true);
        profiles.put(CLIENT1, profile1);
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles);
        assertFalse(profileManager.getProfile().isPresent());
        assertFalse(profileManager.isAuthenticated());
        Map<String, UserProfile> profiles =
            (LinkedHashMap<String, UserProfile>) sessionStore.get(context, Pac4jConstants.USER_PROFILES).get();
        assertEquals(0, profiles.size());
    }

    @Test
    public void testGetOneRenewedProfileFromSession() {
        profile1 = Mockito.mock(CommonProfile.class);
        Mockito.when(profile1.getId()).thenReturn(ID1);
        Mockito.when(profile1.getClientName()).thenReturn(CLIENT1);
        Mockito.when(profile1.isExpired()).thenReturn(true);
        profiles.put(CLIENT1, profile1);
        val client1 = Mockito.mock(BaseClient.class);
        Mockito.when(client1.getName()).thenReturn(CLIENT1);
        profileManager.setConfig(new Config(client1));
        Mockito.when(client1.renewUserProfile(new CallContext(context, sessionStore), profile1)).thenReturn(Optional.of(profile2));
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles);
        assertEquals(profile2, profileManager.getProfile().get());
        assertTrue(profileManager.isAuthenticated());
        Map<String, UserProfile> profiles =
            (LinkedHashMap<String, UserProfile>) sessionStore.get(context, Pac4jConstants.USER_PROFILES).get();
        assertEquals(profile2, profiles.get(CLIENT1));
    }

    @Test
    public void testGetOneRenewedProfileFromSessionButNoConfig() {
        profile1 = Mockito.mock(CommonProfile.class);
        Mockito.when(profile1.getId()).thenReturn(ID1);
        Mockito.when(profile1.getClientName()).thenReturn(CLIENT1);
        Mockito.when(profile1.isExpired()).thenReturn(true);
        profiles.put(CLIENT1, profile1);
        val client1 = Mockito.mock(BaseClient.class);
        Mockito.when(client1.getName()).thenReturn(CLIENT1);
        Mockito.when(client1.renewUserProfile(new CallContext(context, sessionStore), profile1)).thenReturn(Optional.of(profile2));
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles);
        assertFalse(profileManager.getProfile().isPresent());
        assertFalse(profileManager.isAuthenticated());
        Map<String, UserProfile> profiles =
            (LinkedHashMap<String, UserProfile>) sessionStore.get(context, Pac4jConstants.USER_PROFILES).get();
        assertEquals(0, profiles.size());
    }

    @Test
    public void testGetOneRenewedProfileFromSessionButNoRelatedClient() {
        profile1 = Mockito.mock(CommonProfile.class);
        Mockito.when(profile1.getId()).thenReturn(ID1);
        Mockito.when(profile1.getClientName()).thenReturn(CLIENT1);
        Mockito.when(profile1.isExpired()).thenReturn(true);
        profiles.put(CLIENT1, profile1);
        val client1 = Mockito.mock(BaseClient.class);
        Mockito.when(client1.getName()).thenReturn(CLIENT2);
        profileManager.setConfig(new Config(client1));
        Mockito.when(client1.renewUserProfile(new CallContext(context, sessionStore), profile1)).thenReturn(Optional.of(profile2));
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles);
        assertFalse(profileManager.getProfile().isPresent());
        assertFalse(profileManager.isAuthenticated());
        Map<String, UserProfile> profiles =
            (LinkedHashMap<String, UserProfile>) sessionStore.get(context, Pac4jConstants.USER_PROFILES).get();
        assertEquals(0, profiles.size());
    }

    @Test
    public void testGetOneProfilesFromSessionFirstOneAnonymous() {
        profiles.put("first", new AnonymousProfile());
        profiles.put(CLIENT1, profile1);
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles);
        assertEquals(profile1, profileManager.getProfile().get());
    }


    @Test
    public void testGetOneTwoProfilesFromSession() {
        profiles.put(CLIENT1, profile1);
        profiles.put(CLIENT2, profile2);
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles);
        assertEquals(profile1, profileManager.getProfile().get());
        assertTrue(profileManager.isAuthenticated());
    }

    @Test
    public void testGetAllNullProfile() {
        assertEquals(0, profileManager.getProfiles().size());
    }

    @Test
    public void testGetAllNoProfile() {
        context.setRequestAttribute(Pac4jConstants.USER_PROFILES, profiles);
        assertEquals(0, profileManager.getProfiles().size());
        assertFalse(profileManager.isAuthenticated());
    }

    @Test
    public void testGetAllOneProfileFromSession() {
        profiles.put(CLIENT1, profile1);
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles);
        assertEquals(profile1, profileManager.getProfiles().get(0));
    }

    @Test
    public void testGetAllTwoProfilesFromSession() {
        profiles.put(CLIENT1, profile1);
        profiles.put(CLIENT2, profile2);
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles);
        assertEquals(profile1, profileManager.getProfiles().get(0));
        assertEquals(profile2, profileManager.getProfiles().get(1));
    }

    @Test
    public void testGetAllTwoProfilesFromSessionAndRequest() {
        profiles.put(CLIENT1, profile1);
        context.setRequestAttribute(Pac4jConstants.USER_PROFILES, profiles);
        Map<String, CommonProfile> profiles2 = new LinkedHashMap<>();
        profiles2.put(CLIENT2, profile2);
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles2);
        assertEquals(profile1, profileManager.getProfiles().get(0));
        assertEquals(profile2, profileManager.getProfiles().get(1));
    }

    @Test
    public void testGetAllTwoProfilesOneExpiredRemoved() {
        CommonProfile expiredProfile = Mockito.mock(CommonProfile.class);
        Mockito.when(expiredProfile.getClientName()).thenReturn(CLIENT1);
        Mockito.when(expiredProfile.isExpired()).thenReturn(true);

        CommonProfile renewedProfile = new CommonProfile();

        profiles.put(CLIENT1, expiredProfile);
        profiles.put(CLIENT2, profile2);
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles);

        val client1 = Mockito.mock(BaseClient.class);
        Mockito.when(client1.getName()).thenReturn(CLIENT1);
        Mockito.when(client1.renewUserProfile(any(),eq(expiredProfile))).thenReturn(Optional.of(renewedProfile));
        profileManager.setConfig(new Config(client1));

        final List<UserProfile> retrievedProfiles = profileManager.getProfiles();

        assertEquals(2,retrievedProfiles.size());
        assertSame(renewedProfile,retrievedProfiles.get(0));
        assertSame(profile2, retrievedProfiles.get(1));
    }

    @Test
    public void testGetAllTwoProfilesOneExpiredRenewed() {
        CommonProfile expiredProfile = Mockito.mock(CommonProfile.class);
        Mockito.when(expiredProfile.getClientName()).thenReturn(CLIENT1);
        Mockito.when(expiredProfile.isExpired()).thenReturn(true);

        profiles.put(CLIENT1, expiredProfile);
        profiles.put(CLIENT2, profile2);
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles);

        val client1 = Mockito.mock(BaseClient.class);
        Mockito.when(client1.getName()).thenReturn(CLIENT1);
        Mockito.when(client1.renewUserProfile(any(),eq(expiredProfile))).thenReturn(Optional.empty());
        profileManager.setConfig(new Config(client1));

        final List<UserProfile> retrievedProfiles = profileManager.getProfiles();

        assertEquals(1,retrievedProfiles.size());
        assertSame(profile2, retrievedProfiles.get(0));
    }

    @Test
    public void testRemoveSession() {
        profiles.put(CLIENT1, profile1);
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles);
        profileManager.removeProfiles();
        assertFalse(profileManager.getProfile().isPresent());
    }

    @Test
    public void testRemoveRequest() {
        profiles.put(CLIENT1, profile1);
        context.setRequestAttribute(Pac4jConstants.USER_PROFILES, profiles);
        profileManager.removeProfiles();
        assertFalse(profileManager.getProfile().isPresent());
    }

    @Test
    public void saveOneProfileNoMulti() {
        profiles.put(CLIENT1, profile1);
        context.setRequestAttribute(Pac4jConstants.USER_PROFILES, profiles);
        profileManager.save(true, profile2, false);
        val profiles = profileManager.getProfiles();
        assertEquals(1, profiles.size());
        assertEquals(profile2, profiles.get(0));
    }

    @Test
    public void saveTwoProfilesNoMulti() {
        profiles.put(CLIENT1, profile1);
        profiles.put(CLIENT2, profile2);
        context.setRequestAttribute(Pac4jConstants.USER_PROFILES, profiles);
        profileManager.save(true, profile3, false);
        val profiles = profileManager.getProfiles();
        assertEquals(1, profiles.size());
        assertEquals(profile3, profiles.get(0));
    }

    @Test
    public void saveOneProfileMulti() {
        profiles.put(CLIENT1, profile1);
        context.setRequestAttribute(Pac4jConstants.USER_PROFILES, profiles);
        profileManager.save(true, profile2, true);
        val profiles = profileManager.getProfiles();
        assertEquals(2, profiles.size());
        assertEquals(profile1, profiles.get(0));
        assertEquals(profile2, profiles.get(1));
    }

    @Test
    public void saveRequestProfileSkipsRenewalOfReplacedProfile() {
        val expired = Mockito.mock(CommonProfile.class);
        Mockito.when(expired.getClientName()).thenReturn(CLIENT1);
        Mockito.when(expired.isExpired()).thenReturn(true);
        val client = Mockito.mock(BaseClient.class);
        Mockito.when(client.getName()).thenReturn(CLIENT1);
        profileManager.setConfig(new Config(client));
        context.setRequestAttribute(Pac4jConstants.USER_PROFILES, Map.of(CLIENT1, expired));

        profileManager.save(false, profile1, true);

        Mockito.verify(client, Mockito.never()).renewUserProfile(any(), eq(expired));
        assertEquals(List.of(profile1), profileManager.getProfiles());
        assertTrue(sessionStore.getSessionId(context, false).isEmpty());
    }

    @Test
    public void saveTwoProfilesMulti() {
        profiles.put(CLIENT1, profile1);
        profiles.put(CLIENT2, profile2);
        context.setRequestAttribute(Pac4jConstants.USER_PROFILES, profiles);
        profileManager.save(true, profile3, true);
        val profiles = profileManager.getProfiles();
        assertEquals(2, profiles.size());
        assertEquals(profile2, profiles.get(0));
        assertEquals(profile3, profiles.get(1));
    }

    @Test
    public void testIsAuthenticatedAnonymousProfile() {
        profiles.put(CLIENT1, new AnonymousProfile());
        sessionStore.set(context, Pac4jConstants.USER_PROFILES, profiles);
        assertEquals(new AnonymousProfile(), profileManager.getProfiles().get(0));
        assertFalse(profileManager.isAuthenticated());
    }
}
