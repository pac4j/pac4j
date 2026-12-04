package org.pac4j.core.authorization.generator;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import lombok.val;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.profile.service.ProfileService;
import org.pac4j.core.util.Announcement;
import org.pac4j.core.util.CommonHelper;

import java.util.Optional;

/**
 * Load a linked account and replace the original account.
 *
 * @author Jerome Leleu
 * @since 2.0.0
 */
@Setter
@Getter
@ToString
@Accessors(chain = true)
public class LoadLinkedUserAuthorizationGenerator implements AuthorizationGenerator {

    private static final Announcement ANNOUNCEMENT = new Announcement(
        "LoadLinkedUserAuthorizationGenerator uses the profile ID alone by default. "
        + "If providers can issue overlapping IDs, isolate their linked account stores or override retrieveProfileId.");

    private ProfileService profileService;

    private boolean failIfLinkedUserNotFound = true;

    /**
     * <p>Constructor for LoadLinkedUserAuthorizationGenerator.</p>
     */
    public LoadLinkedUserAuthorizationGenerator() {}

    /**
     * <p>Constructor for LoadLinkedUserAuthorizationGenerator.</p>
     *
     * @param profileService a {@link ProfileService} object
     */
    public LoadLinkedUserAuthorizationGenerator(final ProfileService profileService) {
        this.profileService = profileService;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<UserProfile> generate(final CallContext ctx, final UserProfile profile) {
        CommonHelper.assertNotNull("profileService", profileService);

        val linkedProfile = profileService.findByLinkedId(retrieveProfileId(profile));

        if (linkedProfile != null) {
            return Optional.ofNullable(linkedProfile);
        } else {
            if (failIfLinkedUserNotFound) {
                throw new TechnicalException("No linked account found for: " + profile);
            } else {
                // fallback to the original account
                return Optional.ofNullable(profile);
            }
        }
    }

    /**
     * Return the identifier matched against the linked ID stored on the local account.
     *
     * @param profile the authenticated profile
     * @return the identifier used to look up the linked account
     * @since 6.7.1
     */
    protected String retrieveProfileId(final UserProfile profile) {
        ANNOUNCEMENT.announce();
        return profile.getId();
    }
}
