package org.pac4j.oidc.metadata.registration;

import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.apache.commons.lang3.StringUtils.isNotBlank;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.proc.BadJOSEException;
import com.nimbusds.oauth2.sdk.ResponseType;
import com.nimbusds.oauth2.sdk.auth.ClientAuthenticationMethod;
import com.nimbusds.oauth2.sdk.http.HTTPRequest;
import com.nimbusds.oauth2.sdk.id.Audience;
import com.nimbusds.openid.connect.sdk.federation.entities.EntityStatement;
import com.nimbusds.openid.connect.sdk.federation.entities.EntityStatementClaimsVerifier;
import com.nimbusds.openid.connect.sdk.federation.registration.ClientRegistrationType;
import com.nimbusds.openid.connect.sdk.op.OIDCProviderMetadata;
import java.io.IOException;
import java.nio.file.Path;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.util.FileHelper;
import org.pac4j.oidc.config.OidcConfiguration;
import org.pac4j.oidc.credentials.clientauth.DefaultClientAuthenticationBuilder;
import org.pac4j.oidc.exceptions.OidcException;
import org.pac4j.oidc.util.OidcConstants;

/**
 * Handles OpenID Federation client registration logic for OP in federation.
 *
 * @author Jerome LELEU
 * @since 6.4.0
 */
@Slf4j
public class FederationClientRegister {

    private static final List<List<ResponseType>> PREFERRED_RESPONSE_TYPES = List.of(
        OidcConstants.AUTHORIZATION_CODE_FLOWS,
        OidcConstants.HYBRID_CODE_FLOWS,
        OidcConstants.IMPLICIT_FLOWS
    );
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    public void register(final OidcConfiguration configuration, final OIDCProviderMetadata metadata, final JWKSet federationJWKS) {
        val entityId = configuration.getFederation().getEntityId();
        val definedClientId = configuration.getClientId();
        if (isNotBlank(definedClientId)) {
            return;
        }

        LOGGER.debug("ClientID is not defined");
        val opRegistrationTypes = metadata.getClientRegistrationTypes();
        if (opRegistrationTypes == null || opRegistrationTypes.isEmpty()) {
            throw new OidcException("OP does not support any client registration types and RP clientID is not defined -> failing");
        }

        val rpRegistrationTypes = configuration.getFederation().getClientRegistrationTypes();
        if (opRegistrationTypes.contains(ClientRegistrationType.AUTOMATIC)
            && rpRegistrationTypes.contains(ClientRegistrationType.AUTOMATIC.getValue())) {
            LOGGER.debug("Automatic registration by OP (supported by RP) -> setting clientId as entityId for further operation");
            configuration.setClientId(entityId);
        } else if (opRegistrationTypes.contains(ClientRegistrationType.EXPLICIT)
            && rpRegistrationTypes.contains(ClientRegistrationType.EXPLICIT.getValue())) {
            performExplicitRegistration(configuration, metadata, entityId, federationJWKS);
        } else {
            LOGGER.warn("Registration via federation is skipped due to OP/RP configuration");
        }
    }

    protected void performExplicitRegistration(final OidcConfiguration configuration,
                                               final OIDCProviderMetadata metadata,
                                               final String entityId,
                                               final JWKSet federationJWKS) {
        val registrationEndpoint = metadata.getFederationRegistrationEndpointURI();
        if (registrationEndpoint == null) {
            throw new OidcException("Client registration endpoint is not defined and only explicit registration is accepted by the OP");
        }
        LOGGER.debug("Registration endpoint exists and only explicit registration by OP (and RP) -> performing explicit registration");

        val generator = configuration.getFederation().getEntityConfigurationGenerator();
        val entityConfig = generator.generateEntityStatement();

        try {
            val request = new HTTPRequest(HTTPRequest.Method.POST, registrationEndpoint);
            request.setContentType(EntityStatement.CONTENT_TYPE.toString());
            request.setBody(entityConfig);
            configuration.configureHttpRequest(request);
            val response = request.send();
            val code = response.getStatusCode();
            if (code != 200 && code != 201) {
                throw new OidcException("Cannot explicitly register the client " + entityId
                    + " (code=" + code + ", error=" + response.getStatusMessage() + ")");
            }
            LOGGER.debug("Received registration response with status {}", code);
            val statement = ExplicitRegistrationResponse.parse(response.getContent());
            val type = statement.getSignedStatement().getHeader().getType();
            if (type != null && !JOSEObjectType.JWT.equals(type) &&
                !ExplicitRegistrationResponse.EXPLICIT_RESPONSE_JOSE_OBJECT_TYPE.equals(type)) {
                throw new OidcException("Unexpected explicit registration response typ: " + type);
            }
            statement.verifySignature(federationJWKS);
            // jwks property is optional in the registration response
            val claimsVerifier = new EntityStatementClaimsVerifier(new Audience(entityId));
            claimsVerifier.verify(statement.getSignedStatement().getJWTClaimsSet(), null);
            val expectedIssuer = metadata.getIssuer().getValue();
            val issuer = statement.getClaimsSet().getIssuerEntityID();
            if (issuer == null || !expectedIssuer.equals(issuer.getValue())) {
                throw new OidcException("Unexpected explicit registration response issuer: " + issuer);
            }
            val payload = OBJECT_MAPPER.readTree(statement.getSignedStatement().getPayload().toString());
            applyRegistration(configuration, entityId, payload.path("metadata").path("openid_relying_party"));
        } catch (final IOException | JOSEException | BadJOSEException | ParseException
                       | com.nimbusds.oauth2.sdk.ParseException e) {
            LOGGER.error("Explicit registration fails, no automatic option -> failing definitely");
            throw new TechnicalException(e);
        }
    }

    private void applyRegistration(final OidcConfiguration configuration, final String entityId, final JsonNode rp)
        throws IOException, com.nimbusds.oauth2.sdk.ParseException {
        val clientId = rp.path("client_id").asText(null);
        if (isBlank(clientId)) {
            throw new OidcException("Explicit registration response for " + entityId + " is missing the client_id");
        }
        val authMethod = rp.path("token_endpoint_auth_method").asText(null);
        val method = isNotBlank(authMethod) ? ClientAuthenticationMethod.parse(authMethod) : null;
        if (method != null && !DefaultClientAuthenticationBuilder.SUPPORTED_METHODS.contains(method)) {
            throw new OidcException("Unsupported token_endpoint_auth_method returned by explicit registration: " + authMethod);
        }
        val responseType = selectResponseType(rp.path("response_types"));
        val secret = rp.path(OidcConstants.CLIENT_SECRET).asText(null);
        val secretExportFile = configuration.getFederation().getSecretExportFile();
        if (isNotBlank(secret)) {
            if (isBlank(secretExportFile)) {
                throw new OidcException("Client secret export file is required");
            }
            FileHelper.savePrivateFile(Path.of(secretExportFile), secret);
            configuration.setSecret(secret);
        }
        val scope = rp.path("scope").asText(null);
        if (isNotBlank(scope)) {
            configuration.setScope(scope);
        }
        if (method != null) {
            configuration.setClientAuthenticationMethod(method);
        }
        val requestObjectSigningAlg = rp.path("request_object_signing_alg").asText(null);
        if (isNotBlank(requestObjectSigningAlg)) {
            configuration.setRequestObjectSigningAlgorithm(JWSAlgorithm.parse(requestObjectSigningAlg));
        }
        val idTokenSigningAlg = rp.path("id_token_signed_response_alg").asText(null);
        if (isNotBlank(idTokenSigningAlg)) {
            configuration.setIdTokenSigningAlgorithmAsString(idTokenSigningAlg);
        }
        if (responseType != null) {
            configuration.setResponseType(responseType.toString());
        }
        configuration.setClientId(clientId);
        logSeparator();
        LOGGER.warn("/!\\ Explicit registration of the client '{}' returns id: [{}]. This information won't be repeated. "
            + "You MUST add this value to your configuration before the next application startup!", entityId, clientId);
        if (isNotBlank(secret)) {
            LOGGER.warn("/!\\ The received secret has been saved into the file: {}", secretExportFile);
        }
        logSeparator();
    }

    protected void logSeparator() {
        LOGGER.warn("/!\\ ================================================");
    }

    private static ResponseType selectResponseType(final JsonNode node) throws com.nimbusds.oauth2.sdk.ParseException {
        val types = new ArrayList<ResponseType>();
        if (node.isArray()) {
            for (val entry : node) {
                if (isNotBlank(entry.textValue())) {
                    types.add(ResponseType.parse(entry.textValue()));
                }
            }
        } else if (isNotBlank(node.textValue())) {
            types.add(ResponseType.parse(node.textValue()));
        }
        if (types.isEmpty()) {
            return null;
        }
        return PREFERRED_RESPONSE_TYPES.stream().flatMap(Collection::stream).filter(types::contains).findFirst()
            .orElseThrow(() -> new OidcException("No supported response_type returned by explicit registration: " + types));
    }
}
