package org.pac4j.oidc.credentials;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.nimbusds.jwt.JWT;
import com.nimbusds.jwt.JWTParser;
import com.nimbusds.oauth2.sdk.AuthorizationCode;
import com.nimbusds.oauth2.sdk.token.AccessToken;
import com.nimbusds.oauth2.sdk.token.RefreshToken;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import net.minidev.json.JSONObject;
import org.pac4j.core.credentials.Credentials;

import java.io.Serial;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Credentials containing the authorization code sent by the OpenID Connect server.
 *
 * @author Michael Remond
 * @author Jerome Leleu
 * @since 1.7.0
 */
@Getter
@Setter
@ToString(exclude = {"code", "accessToken", "refreshToken", "idToken"})
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
@NoArgsConstructor
@Accessors(chain = true)
public class OidcCredentials extends Credentials {

    @Serial
    private static final long serialVersionUID = 6772331801527223938L;

    @EqualsAndHashCode.Include
    private String code;

    private Map<String, ?> accessToken;

    private Map<String, ?> refreshToken;

    private String idToken;

    /** Flag set to true if the OidcCredentials are obtained by refreshing the token */
    private boolean refreshedCredentials;

    @EqualsAndHashCode.Include
    private List<?> tokensWithoutCode() {
        if (code != null) {
            return null;
        }
        return Arrays.asList(idToken, accessToken != null ? accessToken.get("access_token") : null,
            refreshToken != null ? refreshToken.get("refresh_token") : null);
    }

    @JsonIgnore
    public AuthorizationCode toAuthorizationCode() {
        return code != null ? new AuthorizationCode(this.code) : null;
    }

    @JsonIgnore
    public AccessToken toAccessToken() {
        try {
            return accessToken != null ? AccessToken.parse(new JSONObject(accessToken)) : null;
        } catch (final Exception e) {
            throw new IllegalArgumentException(e);
        }
    }

    @JsonIgnore
    public RefreshToken toRefreshToken() {
        try {
            return refreshToken != null ? RefreshToken.parse(new JSONObject(refreshToken)) : null;
        } catch (final Exception e) {
            throw new IllegalArgumentException(e);
        }
    }

    @JsonIgnore
    public JWT toIdToken() {
        try {
            return idToken != null ? JWTParser.parse(this.idToken) : null;
        } catch (final Exception e) {
            throw new IllegalArgumentException(e);
        }
    }

    @JsonIgnore
    public void setAccessTokenObject(final AccessToken accessToken) {
        setAccessToken(accessToken.toJSONObject());
    }

    @JsonIgnore
    public void setRefreshTokenObject(final RefreshToken refreshToken) {
        setRefreshToken(refreshToken.toJSONObject());
    }
}
