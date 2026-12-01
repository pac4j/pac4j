package org.pac4j.oidc.util;

import com.nimbusds.oauth2.sdk.ResponseType;
import com.nimbusds.openid.connect.sdk.OIDCResponseTypeValue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * OpenID Connect constants.
 *
 * @author Jerome LELEU
 * @since 6.6.0
 */
public interface OidcConstants {

    /** The parameter carrying the client secret, in the client_secret_post authentication (OpenID Connect Core 1.0, section 9). */
    String CLIENT_SECRET = "client_secret";

    /** The parameter carrying the client assertion, in the client_secret_jwt and private_key_jwt authentications
     * (OpenID Connect Core 1.0, section 9). */
    String CLIENT_ASSERTION = "client_assertion";

    /**
     * Constant <code>LOGIN_HINT="login_hint"</code>
     */
    String LOGIN_HINT = "login_hint";
    /**
     * Constant <code>SCOPE="scope"</code>
     */
    String SCOPE = "scope";
    /**
     * Constant <code>CUSTOM_PARAMS="custom_params"</code>
     */
    String CUSTOM_PARAMS = "custom_params";
    /**
     * Constant <code>RESPONSE_TYPE="response_type"</code>
     */
    String RESPONSE_TYPE = "response_type";
    /**
     * Constant <code>RESPONSE_MODE="response_mode"</code>
     */
    String RESPONSE_MODE = "response_mode";
    /**
     * Constant <code>REDIRECT_URI="redirect_uri"</code>
     */
    String REDIRECT_URI = "redirect_uri";
    /**
     * Constant <code>CLIENT_ID="client_id"</code>
     */
    String CLIENT_ID = "client_id";
    /**
     * Constant <code>STATE="state"</code>
     */
    String STATE = "state";
    /**
     * Constant <code>MAX_AGE="max_age"</code>
     */
    String MAX_AGE = "max_age";
    /**
     * Constant <code>PROMPT="prompt"</code>
     */
    String PROMPT = "prompt";
    /**
     * Constant <code>NONCE="nonce"</code>
     */
    String NONCE = "nonce";
    /**
     * Constant <code>CODE_CHALLENGE="code_challenge"</code>
     */
    String CODE_CHALLENGE = "code_challenge";
    /**
     * Constant <code>CODE_CHALLENGE_METHOD="code_challenge_method"</code>
     */
    String CODE_CHALLENGE_METHOD = "code_challenge_method";

    /**
     * Constant <code>AUTHORIZATION_CODE_FLOWS</code>
     */
    List<ResponseType> AUTHORIZATION_CODE_FLOWS = List.of(new ResponseType(ResponseType.Value.CODE));
    /**
     * Constant <code>IMPLICIT_FLOWS</code>
     */
    List<ResponseType> IMPLICIT_FLOWS = Collections
        .unmodifiableList(Arrays.asList(new ResponseType(OIDCResponseTypeValue.ID_TOKEN),
            new ResponseType(OIDCResponseTypeValue.ID_TOKEN, ResponseType.Value.TOKEN)));
    /**
     * Constant <code>HYBRID_CODE_FLOWS</code>
     */
    List<ResponseType> HYBRID_CODE_FLOWS = Collections.unmodifiableList(Arrays.asList(
        new ResponseType(ResponseType.Value.CODE, OIDCResponseTypeValue.ID_TOKEN),
        new ResponseType(ResponseType.Value.CODE, ResponseType.Value.TOKEN),
        new ResponseType(ResponseType.Value.CODE, OIDCResponseTypeValue.ID_TOKEN, ResponseType.Value.TOKEN)));

    /** Default maximum clock skew in seconds. */
    int DEFAULT_MAX_CLOCK_SKEW = 30;

    /** How many seconds before expiration an access token is considered expired by default. */
    int DEFAULT_TOKEN_EXPIRATION_ADVANCE = 0;
}
