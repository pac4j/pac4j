package org.pac4j.oauth.profile.wechat;

import com.github.scribejava.core.exceptions.OAuthException;
import com.github.scribejava.core.model.OAuth2AccessToken;
import com.github.scribejava.core.model.Token;
import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.client.IndirectClient;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.oauth.config.OAuth20Configuration;
import org.pac4j.oauth.profile.JsonHelper;
import org.pac4j.oauth.profile.creator.OAuth20ProfileCreator;
import org.pac4j.oauth.util.OAuthHelper;
import org.pac4j.scribe.model.WechatToken;

import java.util.Optional;

/**
 * Specific profile creator for Wechat.
 *
 * @author zhangzhenli
 * @since 3.1.0
 */
public class WechatProfileCreator extends OAuth20ProfileCreator {
    /**
     * <p>Constructor for WechatProfileCreator.</p>
     *
     * @param configuration a {@link OAuth20Configuration} object
     * @param client a {@link IndirectClient} object
     */
    public WechatProfileCreator(OAuth20Configuration configuration, IndirectClient client) {
        super(configuration, client);
    }

    /** {@inheritDoc} */
    @Override
    protected Optional<UserProfile> retrieveUserProfileFromToken(final CallContext context, final Token accessToken) {
        val token = restoreWechatToken(accessToken);
        if (StringUtils.isBlank(token.getOpenid())) {
            throw new OAuthException("Missing OpenID in WeChat access token");
        }
        val profile = super.retrieveUserProfileFromToken(context, token);
        profile.ifPresent(p -> {
            val id = p.getId();
            if ((id != null || !WechatProfileDefinition.isBaseScope(token)) && !token.getOpenid().equals(id)) {
                throw new OAuthException("WeChat user information does not match the requested OpenID");
            }
            p.setId(token.getOpenid());
        });
        return profile;
    }

    private static WechatToken restoreWechatToken(final Token token) {
        if (token instanceof WechatToken wechatToken) {
            return wechatToken;
        }
        if (token instanceof OAuth2AccessToken oauthToken) {
            val raw = OAuthHelper.rawResponseOf(oauthToken);
            val json = JsonHelper.getFirstNode(raw);
            if (json != null) {
                return new WechatToken(oauthToken.getAccessToken(), oauthToken.getTokenType(), oauthToken.getExpiresIn(),
                    oauthToken.getRefreshToken(), oauthToken.getScope(), raw, json.path(WechatProfileDefinition.OPENID).textValue(),
                    json.path(WechatProfileDefinition.UNIONID).textValue());
            }
        }
        throw new OAuthException("Missing WeChat access token response");
    }
}
