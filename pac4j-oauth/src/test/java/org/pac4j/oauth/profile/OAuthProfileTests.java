package org.pac4j.oauth.profile;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.definition.CommonProfileDefinition;
import org.pac4j.core.util.serializer.JsonSerializer;
import org.pac4j.oauth.profile.dropbox.DropBoxProfile;
import org.pac4j.oauth.profile.dropbox.DropBoxProfileDefinition;
import org.pac4j.oauth.profile.facebook.FacebookProfile;
import org.pac4j.oauth.profile.github.GitHubProfile;
import org.pac4j.oauth.profile.google2.Google2Profile;
import org.pac4j.test.util.TestsConstants;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * General test cases for OAuth profiles.
 *
 * @author Jacob Severson
 * @since  1.8.0
 */
public final class OAuthProfileTests implements TestsConstants {

    @Test
    public void testClearDropBoxProfile() {
        var profile = new DropBoxProfile();
        profile.setAccessToken(VALUE);
        profile.setAccessSecret(VALUE);
        profile.removeLoginData();
        assertNull(profile.getAccessToken());
        assertNull(profile.getAccessSecret());
    }

    @Test
    public void testClearGitHubProfile() {
        var profile = new GitHubProfile();
        profile.setAccessToken("testToken");
        profile.removeLoginData();
        assertNull(profile.getAccessToken());
    }

    @Test
    void readsLocaleListsBeforeAndAfterJsonRoundTrip() {
        assertLocaleList(new FacebookProfile(), CommonProfileDefinition.LOCALE);
        assertLocaleList(new Google2Profile(), CommonProfileDefinition.LOCALE);
        assertLocaleList(new DropBoxProfile(), CommonProfileDefinition.LOCALE);
        assertLocaleList(new DropBoxProfile(), DropBoxProfileDefinition.COUNTRY);
    }

    private static void assertLocaleList(final OAuth20Profile profile, final String name) {
        profile.setId(ID);
        profile.addAttribute(name, List.of("fr-CA", "en-US"));
        assertEquals(Locale.CANADA_FRENCH, profile.getLocale());

        val serializer = new JsonSerializer(profile.getClass());
        val restored = (OAuth20Profile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertEquals(Locale.CANADA_FRENCH, restored.getLocale());
    }

    @Test
    void profileDescriptionOmitsLoginData() {
        val profile = new OAuth10Profile();
        profile.setId(ID);
        profile.setAccessToken("sample-access");
        profile.setRefreshToken("sample-refresh");
        profile.setAccessSecret("sample-secret");

        val description = profile.toString();
        assertTrue(description.contains(ID));
        assertFalse(description.contains("sample-access"));
        assertFalse(description.contains("sample-refresh"));
        assertFalse(description.contains("sample-secret"));
    }
}
