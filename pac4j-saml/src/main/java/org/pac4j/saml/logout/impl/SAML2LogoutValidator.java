package org.pac4j.saml.logout.impl;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import lombok.val;
import net.shibboleth.shared.net.URIComparator;
import org.apache.commons.lang3.StringUtils;
import org.opensaml.saml.common.SAMLObject;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.core.*;
import org.opensaml.saml.saml2.encryption.Decrypter;
import org.opensaml.xmlsec.signature.support.SignatureTrustEngine;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.logout.LogoutType;
import org.pac4j.core.logout.handler.SessionLogoutHandler;
import org.pac4j.core.util.Announcement;
import org.pac4j.saml.context.SAML2MessageContext;
import org.pac4j.saml.credentials.SAML2AuthenticationCredentials;
import org.pac4j.saml.credentials.SAML2Credentials;
import org.pac4j.saml.crypto.SAML2SignatureTrustEngineProvider;
import org.pac4j.saml.exceptions.SAMLEndpointMismatchException;
import org.pac4j.saml.exceptions.SAMLException;
import org.pac4j.saml.profile.impl.AbstractSAML2ResponseValidator;
import org.pac4j.saml.replay.ReplayCacheProvider;
import org.pac4j.saml.util.Configuration;

import java.util.List;

/**
 * Validator for SAML logout requests/responses from the IdP.
 *
 * @author Matthieu Taggiasco
 * @author Jerome Leleu
 * @since 2.0.0
 */
@Getter
@Setter
@Accessors(chain = true)
public class SAML2LogoutValidator extends AbstractSAML2ResponseValidator {

    private static final Announcement ANNOUNCE_UNSIGNED_LOGOUT_REQUEST = new Announcement(null,
        "An unsigned SAML LogoutRequest is accepted because it carries a SessionIndex, although the SAML specification "
            + "requires it to be signed. This tolerance may be removed in a future version to require the signature: "
            + "configure your IdP to sign its logout requests", true);

    /**
     * Logouts are only successful if the IdP was able to inform all services, otherwise it will
     * respond with PartialLogout. This setting allows clients to ignore such server-side problems.
     */
    private boolean isPartialLogoutTreatedAsSuccess = false;

    /**
     * Expected destination endpoint when validating saml2 logout responses.
     * If left blank, will use the SLO endpoint from metadata context.
     */
    private String expectedDestination;

    /**
     * <p>Constructor for SAML2LogoutValidator.</p>
     *
     * @param engine a {@link SAML2SignatureTrustEngineProvider} object
     * @param decrypter a {@link Decrypter} object
     * @param logoutHandler a {@link SessionLogoutHandler} object
     * @param replayCache a {@link ReplayCacheProvider} object
     * @param uriComparator a {@link URIComparator} object
     */
    public SAML2LogoutValidator(final SAML2SignatureTrustEngineProvider engine, final Decrypter decrypter,
                                final SessionLogoutHandler logoutHandler, final ReplayCacheProvider replayCache,
                                final URIComparator uriComparator) {
        super(engine, decrypter, logoutHandler, replayCache, uriComparator);
    }

    /**
     * {@inheritDoc}
     *
     * Validates the SAML protocol logout request/response.
     */
    @Override
    public Credentials validate(final SAML2MessageContext context) {
        val message = (SAMLObject) context.getMessageContext().getMessage();

        // IDP-initiated
        if (message instanceof LogoutRequest logoutRequest) {
            val engine = this.signatureTrustEngineProvider.build();
            validateLogoutRequest(logoutRequest, context, engine);
            return new SAML2Credentials(LogoutType.UNDEFINED, context);

        // SP-initiated
        } else if (message instanceof LogoutResponse logoutResponse) {
            val engine = this.signatureTrustEngineProvider.build();
            validateLogoutResponse(logoutResponse, context, engine);
            return new SAML2Credentials(LogoutType.UNDEFINED, context);
        }

        throw new SAMLException("SAML message must be a LogoutRequest or LogoutResponse type");
    }



    /**
     * Validates the SAML logout request.
     *
     * @param logoutRequest the logout request
     * @param context       the context
     * @param engine        the signature engine
     */
    protected void validateLogoutRequest(final LogoutRequest logoutRequest, final SAML2MessageContext context,
                                         final SignatureTrustEngine engine) {

        if (logger.isTraceEnabled()) {
            logger.trace("Validating logout request:\n{}", Configuration.serializeSamlObject(logoutRequest));
        }
        validateSignatureIfItExists(logoutRequest.getSignature(), context, engine);
        validateRedirectBindingSignatureIfItExists(context, engine);

        // Logout requests omit the IssueInstant check for compatibility with CAS v5.
        validateIssuerIfItExists(logoutRequest.getIssuer(), context);

        var nameId = logoutRequest.getNameID();
        val encryptedID = logoutRequest.getEncryptedID();
        if (encryptedID != null) {
            nameId = decryptEncryptedId(encryptedID, decrypter);
        }

        val samlNameId = SAML2AuthenticationCredentials.SAMLNameID.from(nameId);
        val authenticated = context.getSAMLPeerEntityContext().isAuthenticated();
        val sessionIndexes = logoutRequest.getSessionIndexes();
        if (sessionIndexes == null || sessionIndexes.isEmpty()) {
            destroySession(context, null, samlNameId, authenticated);
        } else {
            for (val index : sessionIndexes) {
                destroySession(context, index == null ? null : index.getValue(), samlNameId, authenticated);
                if (!authenticated) {
                    break;
                }
            }
        }
    }

    private void destroySession(final SAML2MessageContext context, final String sessionIndex,
                                final SAML2AuthenticationCredentials.SAMLNameID samlNameId, final boolean authenticated) {
        val sloKey = computeSloKey(sessionIndex, samlNameId);
        if (sloKey != null && logoutHandler != null) {
            // only an authenticated logout request may destroy a session identified by a NameID (too guessable)
            if (!authenticated) {
                if (StringUtils.isBlank(sessionIndex)) {
                    throw new SAMLException("Refusing to destroy a session keyed on the NameID "
                        + "for an unauthenticated logout request");
                }
                // the IdP must sign its LogoutRequest (SAML Profiles 2.0, §4.4.4.1): an opaque SessionIndex is tolerated instead
                ANNOUNCE_UNSIGNED_LOGOUT_REQUEST.announce();
            }
            logoutHandler.destroySession(context.getCallContext(), sloKey);
        }
    }

    /**
     * Validates the SAML logout response.
     *
     * @param logoutResponse the logout response
     * @param context        the context
     * @param engine         the signature engine
     */
    protected void validateLogoutResponse(final LogoutResponse logoutResponse, final SAML2MessageContext context,
                                          final SignatureTrustEngine engine) {

        if (logger.isTraceEnabled()) {
            logger.trace("Validating logout response:\n{}", Configuration.serializeSamlObject(logoutResponse));
        }
        validateSuccess(logoutResponse.getStatus());

        validateSignatureIfItExists(logoutResponse.getSignature(), context, engine);
        validateRedirectBindingSignatureIfItExists(context, engine);

        validateIssueInstant(logoutResponse.getIssueInstant());

        validateIssuerIfItExists(logoutResponse.getIssuer(), context);

        validateDestinationEndpoint(logoutResponse, context);
    }

    /**
     * <p>validateDestinationEndpoint.</p>
     *
     * @param logoutResponse a {@link LogoutResponse} object
     * @param context a {@link SAML2MessageContext} object
     */
    protected void validateDestinationEndpoint(final StatusResponseType logoutResponse, final SAML2MessageContext context) {
        var expected = this.expectedDestination;
        if (StringUtils.isBlank(expected)) {
            val binding = context.getSAMLBindingContext().getBindingUri();
            val services = context.getSPSSODescriptor().getSingleLogoutServices();
            var match = services.stream()
                .filter(service -> binding == null || binding.equals(service.getBinding()))
                .findFirst();
            // The POST decoder reports HTTP-POST for SimpleSign responses too.
            if (match.isEmpty() && SAMLConstants.SAML2_POST_BINDING_URI.equals(binding)) {
                match = services.stream()
                    .filter(service -> SAMLConstants.SAML2_POST_SIMPLE_SIGN_BINDING_URI.equals(service.getBinding()))
                    .findFirst();
            }
            val endpoint = match.orElseThrow(() -> new SAMLEndpointMismatchException("No single logout service for binding " + binding));
            expected = StringUtils.defaultIfEmpty(endpoint.getResponseLocation(), endpoint.getLocation());
        }

        val isDestinationMandatory = context.getSaml2Configuration().isResponseDestinationAttributeMandatory();
        verifyEndpoint(List.of(expected), logoutResponse.getDestination(), isDestinationMandatory);
    }

    /** {@inheritDoc} */
    @Override
    protected void validateSuccess(Status status) {

        if (isPartialLogoutTreatedAsSuccess && status != null && status.getStatusCode() != null) {

            if (StatusCode.PARTIAL_LOGOUT.equals(status.getStatusCode().getValue())) {
                logger.debug(
                    "Response status code is {} and partial logouts are configured to be treated as success => validation successful!",
                    StatusCode.PARTIAL_LOGOUT);
                return;
            }

            logger.debug("Response status code: {}", status.getStatusCode().getValue());

            val subCode = status.getStatusCode().getStatusCode();
            if (StatusCode.RESPONDER.equals(status.getStatusCode().getValue())
                && subCode != null && StatusCode.PARTIAL_LOGOUT.equals(subCode.getValue())) {
                logger.debug(
                    "Response sub-status code is {} and partial logouts are configured to be treated as success => validation successful!",
                    StatusCode.PARTIAL_LOGOUT);
                return;
            }
        }

        super.validateSuccess(status);
    }
}
