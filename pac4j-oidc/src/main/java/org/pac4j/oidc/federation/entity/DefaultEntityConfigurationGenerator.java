package org.pac4j.oidc.federation.entity;

import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.oauth2.sdk.auth.ClientAuthenticationMethod;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.util.InitializableObject;
import org.pac4j.oidc.client.OidcClient;
import org.pac4j.oidc.config.OidcConfiguration;

import java.util.*;
import java.util.stream.Collectors;

import static org.pac4j.core.util.CommonHelper.assertNotBlank;
import static org.pac4j.core.util.JwkHelper.*;

/**
 * The default entity configuration generator.
 *
 * @author Jerome LELEU
 * @since 6.4.0
 */
@Slf4j
@RequiredArgsConstructor
@Accessors(chain = true)
public class DefaultEntityConfigurationGenerator extends InitializableObject implements EntityConfigurationGenerator {

    public static final String ENTITY_STATEMENT_TYPE = "entity-statement+jwt";

    public static final String CONTENT_TYPE = "application/" + ENTITY_STATEMENT_TYPE;

    private final OidcClient client;

    private String data;

    @Setter(AccessLevel.PACKAGE)
    private Date expirationDate;

    @Override
    public String getContentType() {
        return CONTENT_TYPE;
    }

    @Override
    public String generateEntityStatement() {
        init();

        return data;
    }

    @Override
    protected boolean shouldInitialize(final boolean forceReinit) {
        val now = new Date();
        if (expirationDate == null || expirationDate.before(now)) {
            return true;
        }

        return super.shouldInitialize(forceReinit);
    }

    @Override
    protected void internalInit(final boolean forceReinit) {
        val config = client.getConfiguration();
        val federation = config.getFederation();
        val signingKey = resolveSigningKey(federation.getJwks(), federation.getKeystore());

        data = buildConfig(signingKey);
    }

    protected String buildConfig(final JWK signingKey) {
        if (!hasPrivatePart(signingKey)) {
            throw new TechnicalException("Signing key must include private part");
        }

        val config = client.getConfiguration();
        val federation = config.getFederation();
        val callbackURL = client.computeFinalCallbackUrl(null);
        var entityId = federation.getEntityId();
        if (StringUtils.isBlank(entityId)) {
            entityId = client.getCallbackUrl();
            federation.setEntityId(entityId);
        }
        assertNotBlank("entityId", entityId);
        LOGGER.info("Generating entity configuration for: {}", entityId);

        val now = new Date();
        long validityMs = (long) federation.getValidityInDays() * 24 * 60 * 60 * 1000L;
        val expiration = new Date(now.getTime() + validityMs);

        val claimsBuilder = new JWTClaimsSet.Builder()
            .issuer(entityId)
            .subject(entityId)
            .jwtID(UUID.randomUUID().toString())
            .issueTime(now)
            .audience(federation.getTargetOp())
            .expirationTime(expiration)
            .notBeforeTime(now);

        val rpMetadata = new LinkedHashMap<String, Object>();
        rpMetadata.put("redirect_uris", List.of(callbackURL));
        rpMetadata.put("application_type", federation.getApplicationType());
        rpMetadata.put("response_types", federation.getResponseTypes());
        rpMetadata.put("grant_types", federation.getGrantTypes());
        rpMetadata.put("scope", String.join(" ", federation.getScopes()));
        val clientAuth = config.getClientAuthenticationMethod();
        val keys = new LinkedHashSet<JWK>();
        if (clientAuth != null) {
            rpMetadata.put("token_endpoint_auth_method", clientAuth.getValue());
            if (ClientAuthenticationMethod.PRIVATE_KEY_JWT.equals(clientAuth)) {
                val clientAuthConfig = config.getPrivateKeyJwtClientAuthnMethodConfig();
                if (clientAuthConfig != null && clientAuthConfig.getJwsAlgorithm() != null) {
                    rpMetadata.put("token_endpoint_auth_signing_alg", clientAuthConfig.getJwsAlgorithm().getName());
                    val publicKey = clientAuthConfig.getJwk().toPublicJWK();
                    keys.add(publicKey);
                }
            } else if (ClientAuthenticationMethod.CLIENT_SECRET_JWT.equals(clientAuth)) {
                val clientAuthConfig = config.getClientSecretJwtClientAuthnMethodConfig();
                if (clientAuthConfig != null && clientAuthConfig.getJwsAlgorithm() != null) {
                    rpMetadata.put("token_endpoint_auth_signing_alg", clientAuthConfig.getJwsAlgorithm().getName());
                }
            }
        }
        val requestObjectSigningAlg = config.getRequestObjectSigningAlgorithm();
        if (requestObjectSigningAlg != null) {
            rpMetadata.put("request_object_signing_alg", requestObjectSigningAlg.getName());
        }
        val rpJwks = config.getRpJwks();
        if (rpJwks != null && rpJwks.isDefined() && (requestObjectSigningAlg != null || requiresSignedRequestObject(config, clientAuth))) {
            val key = loadJwkFromOrCreateJwks(rpJwks);
            keys.add(key.toPublicJWK());
        }
        if (!keys.isEmpty()) {
            val jwkSet = new JWKSet(new ArrayList<>(keys));
            rpMetadata.put("jwks", jwkSet.toJSONObject());
        }
        rpMetadata.put("client_registration_types", federation.getClientRegistrationTypes());
        val clientName = federation.getContactName();
        if (clientName != null) {
            rpMetadata.put("client_name", clientName);
        }
        val contacts = federation.getContactEmails();
        if (contacts != null && contacts.size() > 0) {
            rpMetadata.put("contacts", contacts);
        }

        val metadata = new LinkedHashMap<String, Object>();
        metadata.put("openid_relying_party", rpMetadata);

        claimsBuilder.claim("metadata", metadata);

        val publicKey = signingKey.toPublicJWK();
        val jwkSet = new JWKSet(publicKey);
        claimsBuilder.claim("jwks", jwkSet.toJSONObject());

        val trustAnchors = federation.getTrustAnchors();
        if (trustAnchors != null && trustAnchors.size() > 0) {
            claimsBuilder.claim("authority_hints", trustAnchors.stream().map(ta -> ta.getIssuer()).collect(Collectors.toList()));
        }

        val claims = claimsBuilder.build();

        val statement = buildSignedJwt(claims, signingKey, ENTITY_STATEMENT_TYPE);
        expirationDate = expiration;
        return statement;
    }

    private boolean requiresSignedRequestObject(final OidcConfiguration config, final ClientAuthenticationMethod method) {
        if (!config.isFederation() || config.isPushedAuthorizationRequest() || ClientAuthenticationMethod.PRIVATE_KEY_JWT.equals(method)) {
            return false;
        }
        val secretAuthentication = ClientAuthenticationMethod.CLIENT_SECRET_BASIC.equals(method)
            || ClientAuthenticationMethod.CLIENT_SECRET_POST.equals(method);
        return !secretAuthentication || config.getSecret() == null;
    }
}
