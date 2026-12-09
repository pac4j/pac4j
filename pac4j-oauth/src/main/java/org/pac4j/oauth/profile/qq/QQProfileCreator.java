package org.pac4j.oauth.profile.qq;

import com.github.scribejava.core.model.OAuth2AccessToken;
import com.github.scribejava.core.model.Token;
import com.github.scribejava.core.model.Verb;
import lombok.val;
import org.pac4j.core.client.IndirectClient;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.HttpCommunicationException;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.oauth.config.OAuth20Configuration;
import org.pac4j.oauth.profile.creator.OAuth20ProfileCreator;

import java.util.Optional;

/**
 * Specific profile creator for Tencent QQ.
 *
 * @author zhangzhenli
 * @since 3.1.0
 */
public class QQProfileCreator extends OAuth20ProfileCreator {

    /**
     * <p>Constructor for QQProfileCreator.</p>
     *
     * @param configuration a {@link OAuth20Configuration} object
     * @param client a {@link IndirectClient} object
     */
    public QQProfileCreator(final OAuth20Configuration configuration,
                            final IndirectClient client) {
        super(configuration, client);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<UserProfile> retrieveUserProfileFromToken(final CallContext context, final Token accessToken) {
        var profileDefinition = (QQProfileDefinition) configuration.getProfileDefinition();
        var openidUrl = profileDefinition.getOpenidUrl((OAuth2AccessToken) accessToken, (OAuth20Configuration) configuration);
        val service = configuration.buildService(context, client);

        var body = sendRequestForData(service, accessToken, openidUrl, Verb.GET);
        if (body == null) {
            throw new HttpCommunicationException("No data found for QQ OpenID");
        }
        val openid = profileDefinition.extractOpenid(body);

        var profileUrl = profileDefinition.getProfileUrl(accessToken, configuration);
        profileUrl = CommonHelper.addParameter(profileUrl, "openid", openid);
        profileUrl = CommonHelper.addParameter(profileUrl, "oauth_consumer_key",
            configuration.getKey());
        body = sendRequestForData(service, accessToken, profileUrl, profileDefinition.getProfileVerb());
        if (body == null) {
            throw new HttpCommunicationException("No data found for QQ profile");
        }
        val profile = profileDefinition.extractUserProfile(body);
        if (profile == null) {
            return Optional.empty();
        }
        addTokenToProfile(profile, accessToken);
        profile.setId(openid);
        return Optional.of(profile);
    }
}
