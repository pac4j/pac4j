package org.pac4j.scribe.model;

import com.github.scribejava.core.model.OAuth2AccessToken;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import org.pac4j.oauth.util.OAuthHelper;

import java.io.Serial;

/**
 * Weibo token extra.
 * <p>More info at: <a href="http://open.weibo.com/wiki/Oauth2/access_token">Oauth2/access token</a></p>
 *
 * @author zhangzhenli
 * @since 3.1.0
 */
@Getter
@Setter
@EqualsAndHashCode(callSuper = true)
public class WeiboToken extends OAuth2AccessToken {

    @Serial
    private static final long serialVersionUID = 1489916603771001585L;
    private String uid;

    /**
     * <p>Constructor for WeiboToken.</p>
     *
     * @param accessToken a {@link OAuth2AccessToken} object
     * @param uid a {@link String} object
     */
    public WeiboToken(OAuth2AccessToken accessToken, String uid) {
        super(accessToken.getAccessToken(), accessToken.getTokenType(), accessToken.getExpiresIn(),
            accessToken.getRefreshToken(), accessToken.getScope(),
            OAuthHelper.rawResponseOf(accessToken));
        this.uid = uid;
    }
}
