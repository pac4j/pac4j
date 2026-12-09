package org.pac4j.oauth.profile.facebook;

import com.github.scribejava.core.builder.api.DefaultApi20;
import com.github.scribejava.core.exceptions.OAuthException;
import com.github.scribejava.core.model.*;
import com.github.scribejava.core.oauth.OAuth20Service;
import lombok.val;
import org.pac4j.core.client.IndirectClient;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.HttpCommunicationException;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.oauth.config.OAuth20Configuration;
import org.pac4j.oauth.profile.creator.OAuth20ProfileCreator;

import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

/**
 * A specific Facebook profile creator.
 *
 * @author Jerome Leleu
 * @since 2.0.0
 */
public class FacebookProfileCreator extends OAuth20ProfileCreator {

    private static final String EXCHANGE_TOKEN_URL = "https://graph.facebook.com/v2.8/oauth/access_token?grant_type=fb_exchange_token";

    private static final String EXCHANGE_TOKEN_PARAMETER = "fb_exchange_token";

    /**
     * <p>Constructor for FacebookProfileCreator.</p>
     *
     * @param configuration a {@link OAuth20Configuration} object
     * @param client a {@link IndirectClient} object
     */
    public FacebookProfileCreator(final OAuth20Configuration configuration, final IndirectClient client) {
        super(configuration, client);
    }

    /** {@inheritDoc} */
    @Override
    protected Optional<UserProfile> retrieveUserProfileFromToken(final CallContext context, final Token accessToken) {
        val profileDefinition = configuration.getProfileDefinition();
        val facebookConfiguration = (FacebookConfiguration) configuration;
        val profileUrl = profileDefinition.getProfileUrl(accessToken, configuration);
        val service = (OAuth20Service) this.configuration.buildService(context, client);
        val body = sendRequestForData(service, accessToken, profileUrl, profileDefinition.getProfileVerb());
        if (body == null) {
            throw new HttpCommunicationException("No data found for OAuth profile");
        }
        val profile = profileDefinition.extractUserProfile(body);
        addTokenToProfile(profile, accessToken);
        if (profile != null && facebookConfiguration.isRequiresExtendedToken()) {
            var url = CommonHelper.addParameter(EXCHANGE_TOKEN_URL, OAuthConstants.CLIENT_ID, configuration.getKey());
            url = CommonHelper.addParameter(url, OAuthConstants.CLIENT_SECRET, configuration.getSecret());
            url = addExchangeToken(url, (OAuth2AccessToken) accessToken);
            val request = createOAuthRequest(url, Verb.GET);
            val t0 = System.currentTimeMillis();
            try (val response = service.execute(request)) {
                // ScribeJava closes the transport's body stream when it reads it.
                response.getBody();
                logger.debug("Facebook token exchange took {} ms", System.currentTimeMillis() - t0);
                val code = response.getCode();
                if (code == 200) {
                    val token = ((DefaultApi20) configuration.getApi()).getAccessTokenExtractor().extract(response);
                    addTokenToProfile(profile, token);
                } else {
                    logger.error("Cannot get extended token: HTTP {}", code);
                }
            } catch (final IOException | InterruptedException | ExecutionException e) {
                throw CommonHelper.withCauseAndRestoreInterrupt(new HttpCommunicationException("Error exchanging Facebook token"), e);
            } catch (final OAuthException e) {
                throw CommonHelper.withCauseAndRestoreInterrupt(new HttpCommunicationException("Error extracting Facebook token"), e);
            }
        }
        return Optional.ofNullable(profile);
    }

    /**
     * Adds the token to the URL in question. If we require appsecret_proof, then this method
     * will also add the appsecret_proof parameter to the URL, as Facebook expects.
     *
     * @param url the URL to modify
     * @param accessToken the token we're passing back and forth
     * @return url with additional parameter(s)
     */
    protected String addExchangeToken(final String url, final OAuth2AccessToken accessToken) {
        val facebookConfiguration = (FacebookConfiguration) configuration;
        var computedUrl = url;
        if (facebookConfiguration.isUseAppsecretProof()) {
            val profileDefinition = (FacebookProfileDefinition) configuration.getProfileDefinition();
            computedUrl = profileDefinition.computeAppSecretProof(computedUrl, accessToken, facebookConfiguration);
        }
        return CommonHelper.addParameter(computedUrl, EXCHANGE_TOKEN_PARAMETER, accessToken.getAccessToken());
    }
}
