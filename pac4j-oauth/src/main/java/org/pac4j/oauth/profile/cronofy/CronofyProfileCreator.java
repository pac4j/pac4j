package org.pac4j.oauth.profile.cronofy;

import com.github.scribejava.core.model.Token;
import lombok.val;
import org.pac4j.core.client.IndirectClient;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.oauth.config.OAuth20Configuration;
import org.pac4j.oauth.profile.creator.OAuth20ProfileCreator;
import org.pac4j.oauth.util.OAuthHelper;

import java.util.Optional;

/**
 * A specific Cronofy profile creator.
 *
 * @author Jerome Leleu
 * @since 5.3.1
 */
public class CronofyProfileCreator extends OAuth20ProfileCreator {

    /**
     * <p>Constructor for CronofyProfileCreator.</p>
     *
     * @param configuration a {@link OAuth20Configuration} object
     * @param client a {@link IndirectClient} object
     */
    public CronofyProfileCreator(final OAuth20Configuration configuration, final IndirectClient client) {
        super(configuration, client);
    }

    /** {@inheritDoc} */
    @Override
    protected Optional<UserProfile> retrieveUserProfileFromToken(final CallContext context, final Token accessToken) {
        val body = OAuthHelper.rawResponseOf(accessToken);
        if (body == null) {
            return Optional.empty();
        }
        val profile = configuration.getProfileDefinition().extractUserProfile(body);
        addTokenToProfile(profile, accessToken);
        return Optional.ofNullable(profile);
    }
}
