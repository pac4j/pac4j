package org.pac4j.oidc.redirect;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.oauth2.sdk.AuthorizationRequest;
import com.nimbusds.oauth2.sdk.ParseException;
import com.nimbusds.oauth2.sdk.PushedAuthorizationRequest;
import com.nimbusds.oauth2.sdk.PushedAuthorizationResponse;
import com.nimbusds.oauth2.sdk.auth.ClientAuthenticationMethod;
import com.nimbusds.oauth2.sdk.id.State;
import com.nimbusds.oauth2.sdk.pkce.CodeChallenge;
import com.nimbusds.oauth2.sdk.pkce.CodeVerifier;
import com.nimbusds.openid.connect.sdk.AuthenticationRequest;
import com.nimbusds.openid.connect.sdk.Nonce;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.pac4j.core.context.CallContext;
import org.pac4j.oidc.util.OidcProtocolMessages;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.exception.http.RedirectionAction;
import org.pac4j.core.redirect.RedirectionActionBuilder;
import org.pac4j.core.util.*;
import org.pac4j.oidc.client.OidcClient;
import org.pac4j.oidc.config.OidcConfigurationContext;
import org.pac4j.oidc.exceptions.OidcException;
import org.pac4j.oidc.metadata.OidcFederationOpMetadataResolver;
import org.pac4j.oidc.util.OidcConstants;
import org.pac4j.oidc.util.OidcHelper;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

import static org.pac4j.core.util.CommonHelper.assertTrue;

/**
 * Redirect to the OpenID Connect provider.
 *
 * @author Jerome Leleu
 * @since 1.9.2
 */
@Slf4j
public class OidcRedirectionActionBuilder extends InitializableObject implements RedirectionActionBuilder {
    public static final Announcement ANNOUNCE_WITH_STATE_DISABLED = new Announcement(
        "Be careful when disabling 'withState': this disables state validation and can expose the client to CSRF or "
            + "mix-up style attacks.");

    protected OidcClient client;

    private record RequestSigning(JWSAlgorithm algorithm, JWK key) { }

    private volatile RequestSigning signing;

    /**
     * <p>Constructor for OidcRedirectionActionBuilder.</p>
     *
     * @param client a {@link OidcClient} object
     */
    public OidcRedirectionActionBuilder(final OidcClient client) {
        CommonHelper.assertNotNull("client", client);
        this.client = client;
    }

    @Override
    protected void internalInit(boolean forceReinit) {
        val config = client.getConfiguration();
        val requestedAlg = config.getRequestObjectSigningAlgorithm();

        val authMethod = config.getClientAuthenticationMethod();

        // Do not require request object signing when having OIDC explicitly registered client
        val usesClientSecretAuth = config.getSecret() != null && (ClientAuthenticationMethod.CLIENT_SECRET_BASIC.equals(authMethod)
            || ClientAuthenticationMethod.CLIENT_SECRET_POST.equals(authMethod));

        val reqObjSigningRequired = requestedAlg != null;
        val reqObjSigningMandatoryForFederation = config.isFederation()
            && !config.isPushedAuthorizationRequest()
            && !ClientAuthenticationMethod.PRIVATE_KEY_JWT.equals(authMethod)
            && !usesClientSecretAuth;
        if (reqObjSigningRequired || reqObjSigningMandatoryForFederation) {
            assertTrue(config.getRpJwks().isDefined(), "config.rpJwks must be defined to sign request objects");

            config.ensuresMetadataResolverInitialized();
            val opAlgs = config.getOpMetadataResolver().load().getRequestObjectJWSAlgs();
            val matchedAlgs = OidcHelper.matchRPAlgAgainstOPAlgs("Request Object", requestedAlg, opAlgs);
            val algorithm = matchedAlgs.getFirst();
            LOGGER.debug("Algorithm used for request object signing: {}", algorithm);
            val key = JwkHelper.loadJwkFromOrCreateJwks(config.getRpJwks(),
                JWSAlgorithm.Family.EC.contains(algorithm) ? algorithm : null);
            signing = new RequestSigning(algorithm, key);
        } else {
            signing = null;
        }
    }

    @Override
    public Optional<RedirectionAction> getRedirectionAction(final CallContext ctx) {
        init();

        val webContext = ctx.webContext();

        val config = client.getConfiguration();
        val configContext = new OidcConfigurationContext(webContext, config);
        val params = buildParams(webContext);

        val computedCallbackUrl = client.computeFinalCallbackUrl(webContext);
        params.requestObject().put(OidcConstants.REDIRECT_URI, computedCallbackUrl);

        addStateAndNonceParameters(ctx, params);

        var maxAge = configContext.getMaxAge();
        if (maxAge != null) {
            params.requestObject().put(OidcConstants.MAX_AGE, maxAge.toString());
        }
        if (configContext.isForceAuthn()) {
            params.requestObject().put(OidcConstants.PROMPT, "login");
            params.requestObject().put(OidcConstants.MAX_AGE, "0");
        }
        if (configContext.isPassive()) {
            params.requestObject().put(OidcConstants.PROMPT, "none");
        }

        val newParams = new HashMap<>(params.url());
        val requestSigning = signing;
        if (requestSigning != null) {
            val now = new Date();
            val claims = new JWTClaimsSet.Builder()
                .issuer(config.getClientId())
                .audience(config.getOpMetadataResolver().load().getIssuer().getValue())
                .issueTime(now)
                .expirationTime(new Date(now.getTime() + 60_000))
                .jwtID(UUID.randomUUID().toString());
            params.requestObject().forEach((name, value) -> claims.claim(name,
                OidcConstants.MAX_AGE.equals(name) && value != null ? Integer.valueOf(value) : value));
            if (config.getFederation().isSendTrustChain()) {
                val resolver = config.getOpMetadataResolver();
                if (resolver instanceof OidcFederationOpMetadataResolver federationOpMetadataResolver) {
                    val trustChain = federationOpMetadataResolver.getTrustChain();
                    if (trustChain != null) {
                        LOGGER.debug("Adding trust_chain with {} ES", trustChain.size());
                        claims.claim("trust_chain", trustChain);
                    }
                }
            }
            val builtClaims = claims.build();
            val request = JwkHelper.buildSignedJwt(builtClaims, requestSigning.key(), requestSigning.algorithm(), "oauth-authz-req+jwt");
            newParams.put("request", request);
        } else {
            newParams.putAll(params.requestObject());
        }
        val location = buildAuthenticationRequestUrl(ctx, newParams);
        OidcProtocolMessages.sentToBrowser("authentication request URL: " + location);

        return Optional.of(HttpActionHelper.buildRedirectUrlAction(webContext, location));
    }

    /**
     * <p>buildParams.</p>
     *
     * @param webContext a {@link WebContext} object
     * @return a {@link Map} object
     */
    protected Params buildParams(final WebContext webContext) {
        val configContext = new OidcConfigurationContext(webContext, client.getConfiguration());

        val authParams = new Params(new HashMap<>(), new HashMap<>());
        val scope = configContext.getScope().replace(",", " ");
        authParams.requestObject().put(OidcConstants.SCOPE, scope);
        authParams.url().put(OidcConstants.SCOPE, scope);
        val responseType = configContext.getResponseType();
        authParams.requestObject().put(OidcConstants.RESPONSE_TYPE, responseType);
        authParams.url().put(OidcConstants.RESPONSE_TYPE, responseType);
        authParams.requestObject().put(OidcConstants.RESPONSE_MODE, configContext.getResponseMode());
        authParams.requestObject().putAll(configContext.getCustomParams());
        val clientId = configContext.getConfiguration().getClientId();
        authParams.requestObject().put(OidcConstants.CLIENT_ID, clientId);
        authParams.url().put(OidcConstants.CLIENT_ID, clientId);
        val loginHint = configContext.getLoginHint();
        if (loginHint != null && !loginHint.isEmpty()) {
            authParams.requestObject().put(OidcConstants.LOGIN_HINT, loginHint);
        }

        return authParams;
    }

    protected void addStateAndNonceParameters(final CallContext ctx, final Params params) {
        val webContext = ctx.webContext();
        val sessionStore = ctx.sessionStore();
        val config = client.getConfiguration();

        // Init state for CSRF mitigation
        if (config.isWithState()) {
            val state = new State(config.getStateGenerator().generateValue(ctx));
            params.requestObject().put(OidcConstants.STATE, state.getValue());
            sessionStore.set(webContext, client.getStateSessionAttributeName(), state);
        } else {
            ANNOUNCE_WITH_STATE_DISABLED.announce();
        }

        // Init nonce for replay attack mitigation
        if (config.isUseNonce()) {
            val nonce = new Nonce();
            params.requestObject().put(OidcConstants.NONCE, nonce.getValue());
            sessionStore.set(webContext, client.getNonceSessionAttributeName(), nonce.getValue());
        }

        var pkceMethod = config.findPkceMethod();
        if (pkceMethod != null) {
            val verifier = new CodeVerifier(config.getCodeVerifierGenerator().generateValue(ctx));
            sessionStore.set(webContext, client.getCodeVerifierSessionAttributeName(), verifier);
            params.requestObject().put(OidcConstants.CODE_CHALLENGE, CodeChallenge.compute(pkceMethod, verifier).getValue());
            params.requestObject().put(OidcConstants.CODE_CHALLENGE_METHOD, pkceMethod.getValue());
        }
    }

    protected String buildAuthenticationRequestUrl(final CallContext ctx, final Map<String, String> params) {
        final Map<String, String> newParams;

        val config = client.getConfiguration();
        if (config.isPushedAuthorizationRequest()) {
            val parUrl = config.getOpMetadataResolver().load().getPushedAuthorizationRequestEndpointURI();
            if (parUrl == null) {
                throw new OidcException("Pushed authorization request URL is undefined");
            }
            val multiParams = new HashMap<String, List<String>>();
            for (val entry: params.entrySet()) {
                val key = entry.getKey();
                val value = entry.getValue();
                if (value != null) {
                    multiParams.put(key, List.of(value));
                }
            }
            try {
                val authzRequest = AuthorizationRequest.parse(multiParams);
                val clientAuth = config.getOpMetadataResolver().getClientAuthenticationPAREndpoint();
                val parRequest = clientAuth == null ? new PushedAuthorizationRequest(parUrl, authzRequest)
                    : new PushedAuthorizationRequest(parUrl, clientAuth, authzRequest);
                val request = parRequest.toHTTPRequest();
                val response = config.send(request, ctx);
                val parResponse = PushedAuthorizationResponse.parse(response);

                if (parResponse.indicatesSuccess()) {
                    val successResponse = parResponse.toSuccessResponse();
                    val requestUri = successResponse.getRequestURI();

                    newParams = new HashMap<>();
                    newParams.put(OidcConstants.CLIENT_ID, params.get(OidcConstants.CLIENT_ID));
                    newParams.put("request_uri", requestUri.toString());

                } else {
                    val errorResponse = parResponse.toErrorResponse();
                    throw new OidcException(errorResponse.getErrorObject().getDescription());
                }
            } catch (final IOException | ParseException e) {
                throw new OidcException("Cannot send PAR request", e);
            }
        } else {
            newParams = params;
        }

        // Build authentication request query string
        String queryString;
        try {
            val urlParams = newParams.entrySet().stream().collect(
                Collectors.toMap(Map.Entry::getKey, e -> Collections.singletonList(e.getValue())));
            queryString = AuthenticationRequest.parse(urlParams).toQueryString();
            queryString = queryString.replace("+", "%20");
        } catch (final Exception e) {
            throw new OidcException(e);
        }
        val endpoint = config.getOpMetadataResolver().load().getAuthorizationEndpointURI();
        if (endpoint.getRawQuery() == null) {
            return endpoint + "?" + queryString;
        }
        return endpoint + (endpoint.getRawQuery().isEmpty() ? Pac4jConstants.EMPTY_STRING : "&") + queryString;
    }
}

