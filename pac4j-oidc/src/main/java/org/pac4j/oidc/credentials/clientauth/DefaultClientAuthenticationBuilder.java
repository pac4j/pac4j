package org.pac4j.oidc.credentials.clientauth;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.oauth2.sdk.auth.*;
import com.nimbusds.oauth2.sdk.id.Audience;
import com.nimbusds.oauth2.sdk.id.ClientID;
import com.nimbusds.oauth2.sdk.id.JWTID;
import com.nimbusds.openid.connect.sdk.op.OIDCProviderMetadata;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.pac4j.oidc.config.OidcConfiguration;
import org.pac4j.oidc.config.method.PrivateKeyJwtClientAuthnMethodConfig;
import org.pac4j.oidc.exceptions.OidcException;
import org.pac4j.oidc.exceptions.OidcUnsupportedClientAuthMethodException;

import java.net.URI;
import java.security.PrivateKey;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.pac4j.core.util.CommonHelper.assertNotNull;
import static org.pac4j.core.util.CommonHelper.isEmpty;

/**
 * The default client authentication builder.
 *
 * @author Jerome LELEU
 * @since 6.4.0
 */
@Slf4j
@RequiredArgsConstructor
public class DefaultClientAuthenticationBuilder implements ClientAuthenticationBuilder {

    public static final Collection<ClientAuthenticationMethod> SUPPORTED_METHODS =
        Arrays.asList(
            ClientAuthenticationMethod.CLIENT_SECRET_POST,
            ClientAuthenticationMethod.CLIENT_SECRET_BASIC,
            ClientAuthenticationMethod.PRIVATE_KEY_JWT,
            ClientAuthenticationMethod.CLIENT_SECRET_JWT,
            ClientAuthenticationMethod.NONE);

    private final OidcConfiguration configuration;

    private final OIDCProviderMetadata metadata;

    private final AtomicReference<ClientAuthentication> clientAuthenticationRef = new AtomicReference<>();

    /**
     * @deprecated Use {@link #DefaultClientAuthenticationBuilder(OidcConfiguration, OIDCProviderMetadata)}.
     * The provider issuer supplies the JWT audience.
     */
    @Deprecated
    public DefaultClientAuthenticationBuilder(final OidcConfiguration configuration, final OIDCProviderMetadata metadata,
                                              final URI audience) {
        this(configuration, metadata);
    }

    @Override
    public void buildClientAuthentication() {
        val clientAuth = computeClientAuthentication();
        clientAuthenticationRef.set(clientAuth);
    }

    /**
     * Returns the authentication for a request, renewing client assertions and rotated secrets as needed.
     */
    @Override
    public ClientAuthentication getClientAuthentication() {
        val auth = clientAuthenticationRef.get();
        final String secret;
        if (auth instanceof ClientSecretJWT) {
            secret = configuration.getSecret();
        } else if (auth instanceof PlainClientSecret plain) {
            secret = configuration.getSecret();
            if (plain.getClientSecret().getValue().equals(secret)) {
                return auth;
            }
        } else if (auth instanceof PrivateKeyJWT jwt) {
            val config = configuration.getPrivateKeyJwtClientAuthnMethodConfig();
            if (config == null || !config.isUseExpiration() || !isJWTExpired(jwt, config)) {
                return auth;
            }
            secret = null;
        } else {
            return auth;
        }
        val renewed = createClientAuthentication(auth.getMethod(), auth.getClientID(), secret);
        clientAuthenticationRef.set(renewed);
        return renewed;
    }

    /**
     * <p>computeClientAuthentication.</p>
     *
     * @return a {@link ClientAuthentication} object
     */
    protected ClientAuthentication computeClientAuthentication() {
        val clientId = new ClientID(configuration.getClientId());
        val secret = configuration.getSecret();
        if (secret == null && configuration.getPrivateKeyJwtClientAuthnMethodConfig() == null) {
            return null;
        }
        // check authentication methods
        val serverSupportedAuthMethods = this.metadata.getTokenEndpointAuthMethods();
        val preferredMethod = getPreferredAuthenticationMethod(configuration);

        final ClientAuthenticationMethod chosenMethod;
        if (!isEmpty(serverSupportedAuthMethods)) {
            if (preferredMethod != null) {
                if (serverSupportedAuthMethods.contains(preferredMethod)) {
                    chosenMethod = preferredMethod;
                } else {
                    throw new OidcUnsupportedClientAuthMethodException(
                        "Preferred authentication method (" + preferredMethod + ") not supported "
                            + "by provider according to provider metadata (" + serverSupportedAuthMethods + ").");
                }
            } else {
                chosenMethod = firstSupportedMethod(serverSupportedAuthMethods, secret);
            }
        } else {
            chosenMethod = preferredMethod != null ? preferredMethod : ClientAuthenticationMethod.getDefault();
            LOGGER.info("Provider metadata does not provide Token endpoint authentication methods. Using: {}",
                chosenMethod);
        }

        return createClientAuthentication(chosenMethod, clientId, secret);
    }

    private ClientAuthentication createClientAuthentication(final ClientAuthenticationMethod chosenMethod,
                                                           final ClientID clientId, final String secret) {
        if (ClientAuthenticationMethod.CLIENT_SECRET_POST.equals(chosenMethod)) {
            val clientSecret = new Secret(secret);
            return new ClientSecretPost(clientId, clientSecret);
        } else if (ClientAuthenticationMethod.CLIENT_SECRET_BASIC.equals(chosenMethod)) {
            val clientSecret = new Secret(secret);
            return new ClientSecretBasic(clientId, clientSecret);
        } else if (ClientAuthenticationMethod.CLIENT_SECRET_JWT.equals(chosenMethod)) {
            val clientSecretJwtConfig = configuration.getClientSecretJwtClientAuthnMethodConfig();
            assertNotNull("clientSecretJwtConfig", clientSecretJwtConfig);
            val jwsAlgo = clientSecretJwtConfig.getJwsAlgorithm();
            assertNotNull("clientSecretJwtConfig.getJwsAlgorithm()", jwsAlgo);
            val clientSecret = new Secret(secret);
            try {
                return new ClientSecretJWT(clientId, clientAssertionAudience(), jwsAlgo, clientSecret);
            } catch (final JOSEException e) {
                throw new OidcException("Cannot instantiate client secret JWT client authentication method", e);
            }
        } else if (ClientAuthenticationMethod.PRIVATE_KEY_JWT.equals(chosenMethod)) {
            val privateKeyJwtConfig = configuration.getPrivateKeyJwtClientAuthnMethodConfig();
            assertNotNull("privateKeyJwtConfig", privateKeyJwtConfig);
            val jwsAlgo = privateKeyJwtConfig.getJwsAlgorithm();
            assertNotNull("privateKeyJwtConfig.getJwsAlgorithm()", jwsAlgo);
            val privateKey = privateKeyJwtConfig.getPrivateKey();
            assertNotNull("privateKeyJwtConfig.getPrivateKey()", privateKey);
            val keyID = privateKeyJwtConfig.getKeyID();
            val validity = privateKeyJwtConfig.getValidity();
            try {
                return createPrivateKeyJWT(clientId, jwsAlgo, privateKey, keyID, validity);
            } catch (final JOSEException e) {
                throw new OidcException("Cannot instantiate private key JWT client authentication method", e);
            }
        } else if (ClientAuthenticationMethod.NONE.equals(chosenMethod)) {
            return null;
        } else {
            throw new OidcUnsupportedClientAuthMethodException("Unsupported client authentication method: " + chosenMethod);
        }
    }

    private URI clientAssertionAudience() {
        // RFC 10070, sections 4 and 5: the authorization server's issuer is the sole audience at both the token and PAR endpoints.
        return URI.create(metadata.getIssuer().getValue());
    }

    private ClientAuthenticationMethod getPreferredAuthenticationMethod(OidcConfiguration config) {
        val configurationMethod = config.getClientAuthenticationMethod();
        if (configurationMethod == null) {
            return null;
        }

        if (!SUPPORTED_METHODS.contains(configurationMethod)) {
            throw new OidcUnsupportedClientAuthMethodException("Configured authentication method (" + configurationMethod +
                ") is not supported.");
        }

        return configurationMethod;
    }

    private ClientAuthenticationMethod firstSupportedMethod(
        final Collection<ClientAuthenticationMethod> serverSupportedAuthMethods,
        final String secret) {
        val allowedMethods = configuration.getSupportedClientAuthenticationMethods();
        val supportedMethods = allowedMethods == null ? SUPPORTED_METHODS : allowedMethods;
        return serverSupportedAuthMethods.stream()
            .filter(supportedMethods::contains)
            .filter(method -> canUse(method, secret))
            .findFirst()
            .orElseThrow(() -> new OidcUnsupportedClientAuthMethodException(
                "None of the Token endpoint provider metadata authentication methods are supported: " + serverSupportedAuthMethods));
    }

    private boolean canUse(final ClientAuthenticationMethod method, final String secret) {
        if (ClientAuthenticationMethod.PRIVATE_KEY_JWT.equals(method)) {
            return configuration.getPrivateKeyJwtClientAuthnMethodConfig() != null;
        } else if (ClientAuthenticationMethod.CLIENT_SECRET_JWT.equals(method)) {
            return secret != null && configuration.getClientSecretJwtClientAuthnMethodConfig() != null;
        } else if (ClientAuthenticationMethod.NONE.equals(method)) {
            return Set.of(ClientAuthenticationMethod.NONE).equals(configuration.getSupportedClientAuthenticationMethods());
        }
        return secret != null && (ClientAuthenticationMethod.CLIENT_SECRET_BASIC.equals(method)
            || ClientAuthenticationMethod.CLIENT_SECRET_POST.equals(method));
    }

    /**
     * Check if the PrivateKeyJWK is expired
     * @param privateKey the key to test
     * @return true if expired
     */
    private boolean isJWTExpired(PrivateKeyJWT privateKey, PrivateKeyJwtClientAuthnMethodConfig privateKeyJwtConfig) {
        try {
            val expirationTime = privateKey.getJWTAuthenticationClaimsSet().getExpirationTime();
            val nowWithTolerance = Instant.now().plusSeconds(Math.max(0, privateKeyJwtConfig.getKeyClockSkew()));
            return expirationTime.before(Date.from(nowWithTolerance));
        } catch (RuntimeException e) {
            throw new OidcException("An unexpected error occured while checking PrivateKeyJWT expiration occurred.", e);
        }
    }

    /**
     * Create a private key JWT
     * Permits to sets the validity of the key
     * @param clientID The client identifier. Used to specify the issuer and the subject
     * @param jwsAlgorithm The expected RSA or EC signature algorithm (RS256, ...)
     * @param privateKey the private key for signing (RSA ou EC)
     * @param keyID Optional identifier for the key
     * @param keyValidity validity of the key in seconds (the stored validity is no more precise)
     */
    private PrivateKeyJWT createPrivateKeyJWT(final ClientID clientID,
                                              final JWSAlgorithm jwsAlgorithm,
                                              final PrivateKey privateKey,
                                              final String keyID,
                                              final long keyValidity) throws JOSEException {

        var aud = new Audience(clientAssertionAudience());
        var expirationDate = new Date(new Date().getTime() + keyValidity * 1000L);
        var claimSet = new JWTAuthenticationClaimsSet(clientID, aud.toSingleAudienceList(), expirationDate, null, new Date(), new JWTID());

        return new PrivateKeyJWT(claimSet, jwsAlgorithm, privateKey, keyID, null, null, null);
    }
}
