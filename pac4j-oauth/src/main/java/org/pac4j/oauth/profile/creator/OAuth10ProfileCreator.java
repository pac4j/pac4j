package org.pac4j.oauth.profile.creator;

import com.github.scribejava.core.model.OAuth1AccessToken;
import com.github.scribejava.core.model.OAuthRequest;
import com.github.scribejava.core.model.Token;
import com.github.scribejava.core.oauth.OAuth10aService;
import com.github.scribejava.core.oauth.OAuthService;
import lombok.val;
import org.pac4j.core.client.IndirectClient;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.oauth.config.OAuth10Configuration;
import org.pac4j.oauth.credentials.OAuth10Credentials;
import org.pac4j.oauth.exception.OAuthCredentialsException;
import org.pac4j.oauth.profile.OAuth10Profile;

import java.io.Serial;

/**
 * OAuth 1.0 profile creator.
 *
 * @author Jerome Leleu
 * @since 2.0.0
 */
public class OAuth10ProfileCreator extends OAuthProfileCreator {

    /**
     * <p>Constructor for OAuth10ProfileCreator.</p>
     *
     * @param configuration a {@link OAuth10Configuration} object
     * @param client a {@link IndirectClient} object
     */
    public OAuth10ProfileCreator(final OAuth10Configuration configuration, final IndirectClient client) {
        super(configuration, client);
    }

    /** {@inheritDoc} */
    @Override
    protected OAuth1AccessToken getAccessToken(final Credentials credentials) {
        if (credentials instanceof TokenCredentials bearer) {
            if (!configuration.isTokenAsHeader()) {
                throw new OAuthCredentialsException("A token secret is required to sign the OAuth 1 profile request");
            }
            return new BearerAccessToken(bearer.getToken());
        }
        // regular OAuth flow
        return ((OAuth10Credentials) credentials).getAccessToken();
    }

    /** {@inheritDoc} */
    @Override
    protected void addTokenToProfile(final UserProfile userProfile, final Token tok) {
        val profile = (OAuth10Profile) userProfile;
        val accessToken = (OAuth1AccessToken) tok;
        if (profile != null) {
            val token = accessToken.getToken();
            logger.debug("add access_token to profile");
            profile.setAccessToken(token);
            if (!(accessToken instanceof BearerAccessToken)) {
                profile.setAccessSecret(accessToken.getTokenSecret());
            }
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void signRequest(final OAuthService service, final Token tok, final OAuthRequest request) {
        val token = (OAuth1AccessToken) tok;
        val bearerOnly = token instanceof BearerAccessToken;
        if (!bearerOnly) {
            ((OAuth10aService) service).signRequest(token, request);
        }
        if (bearerOnly || this.configuration.isTokenAsHeader()) {
            request.addHeader(HttpConstants.AUTHORIZATION_HEADER, HttpConstants.BEARER_HEADER_PREFIX + token.getToken());
        }
    }

    private static final class BearerAccessToken extends OAuth1AccessToken {
        @Serial
        private static final long serialVersionUID = 1L;

        private BearerAccessToken(final String token) {
            super(token, Pac4jConstants.EMPTY_STRING);
        }
    }
}
