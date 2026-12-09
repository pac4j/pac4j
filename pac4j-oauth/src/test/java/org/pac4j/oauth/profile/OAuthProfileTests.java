package org.pac4j.oauth.profile;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.test.util.TestsConstants;
import org.pac4j.oauth.profile.dropbox.DropBoxProfile;
import org.pac4j.oauth.profile.github.GitHubProfile;

import static org.junit.jupiter.api.Assertions.*;

/**
 * General test cases for GitHubProfile.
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
