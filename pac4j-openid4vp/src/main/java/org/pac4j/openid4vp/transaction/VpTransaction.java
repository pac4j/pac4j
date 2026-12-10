package org.pac4j.openid4vp.transaction;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.core.util.ProtocolMessages;
import org.pac4j.openid4vp.config.ResponseMode;
import org.pac4j.openid4vp.verifier.VerifiedCredential;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * A pending presentation request.
 *
 * <p>Unlike the other indirect clients, the nonce cannot live in the web session: the two wallet legs
 * (fetching the request object and posting the response) carry no session at all. It lives here instead,
 * the session only keeping the transaction identifier.</p>
 *
 * <p>The request parameters and the DCQL query are stored as JSON strings. The ephemeral encryption key
 * is kept in its JWK form.</p>
 *
 * <p>The expiration date is held here rather than in the store, because it is also the one sent to the
 * wallet in the request object: there is only one lifetime, and this is it. The store reads it when the
 * transaction is stored.</p>
 *
 * @author Jerome LELEU
 * @since 6.6.0
 */
@Slf4j
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true)
@JsonIgnoreProperties(value = {"answered", "validated"}, allowGetters = true)
@Accessors(chain = true)
public class VpTransaction implements Serializable {

    @Serial
    private static final long serialVersionUID = 5811913231571905129L;

    /** The status of a transaction before it exists, for the logs. */
    public static final String NONE = "-";

    /** The status of a transaction the browser came back for, removed from the store, for the logs. */
    public static final String CONSUMED = "CONSUMED";

    /**
     * The lifecycle of a transaction. A transaction is removed from the store as soon as it is consumed.
     */
    public enum Status {
        /** Created by the redirection action builder, waiting for the wallet. */
        CREATED,
        /** The wallet fetched the signed request object. */
        REQUEST_RETRIEVED,
        /** The wallet posted its response, the browser can now be served. */
        RESPONSE_RECEIVED
    }

    @ToString.Include
    private String id;

    private String nonce;

    private String state;

    /** The browser callback URL, captured before invoking the wallet when redirects are enabled. */
    private String browserCallbackUrl;

    /** The authorization parameters actually sent, kept as JSON for response validation and holder binding. */
    private String requestParameters;

    /** The configured DCQL query saved as JSON for response validation, even when only a scope alias was sent. */
    private String dcqlQuery;

    /** The response mode saved when the authorization request was built. */
    @ToString.Include
    private ResponseMode responseMode;

    /** The state returned outside an encrypted response. */
    private String responseState;

    private Instant createdAt;

    @ToString.Include
    private Instant expiresAt;

    @ToString.Include
    private Status status = Status.CREATED;

    /**
     * The nonce the wallet posted to the request URI, if it did: the request object must carry it back in a
     * {@code wallet_nonce} claim, or the wallet terminates.
     */
    private String walletNonce;

    /** The metadata the wallet posted to the request URI, if it did: a JSON object, kept raw. */
    private String walletMetadata;

    /** The ephemeral response encryption key of this transaction, in its JWK form, private part included. */
    private String encryptionKey;

    /** The raw response posted by the wallet in an encrypted response mode: the JWE of the {@code response} parameter. */
    private String rawResponse;

    /** The raw {@code vp_token} posted by the wallet in a clear response mode: a JSON object, as a string. */
    private String rawVpToken;

    /** The error the wallet answered with, if it did, and its description. */
    private String error;

    private String errorDescription;

    /** The code handed to the wallet and given back by the browser to claim the response. */
    private String responseCode;

    /**
     * The presentations of the answer, as read when it was validated at its reception: with the verified credentials and
     * the user profile, what the browser takes as is, so that nothing is verified twice.
     */
    private Map<String, List<String>> validatedVpToken;

    /** The credentials verified at the reception of the answer, indexed by the identifier of their DCQL credential query. */
    private Map<String, List<VerifiedCredential>> verifiedCredentials;

    /** The user profile built at the reception of the answer. */
    private UserProfile userProfile;

    /**
     * <p>Whether the answer was validated at its reception.</p>
     *
     * @return a boolean
     */
    public boolean isValidated() {
        return verifiedCredentials != null && userProfile != null;
    }

    /**
     * <p>Whether the wallet answered, with presentations or with an error.</p>
     *
     * @return a boolean
     */
    public boolean isAnswered() {
        return rawResponse != null || rawVpToken != null || error != null;
    }

    /**
     * Copy the pending request so a wallet response can be read and validated independently of the stored
     * transaction. The response fields start empty.
     *
     * @return the request ready to receive a wallet response
     */
    public VpTransaction copyForWalletResponse() {
        return new VpTransaction().setId(id).setNonce(nonce).setState(state).setBrowserCallbackUrl(browserCallbackUrl)
            .setRequestParameters(requestParameters).setDcqlQuery(dcqlQuery).setResponseMode(responseMode)
            .setCreatedAt(createdAt).setExpiresAt(expiresAt).setStatus(status)
            .setWalletNonce(walletNonce).setWalletMetadata(walletMetadata).setEncryptionKey(encryptionKey);
    }

    /**
     * <p>The answer of the wallet alone, to be stored under its own key: whatever rewrites the transaction
     * meanwhile, such as a request object served again, cannot erase it. It expires with the transaction.</p>
     *
     * @return the answer, as a transaction holding only its identifier, its expiration and the response
     */
    public VpTransaction toResponse() {
        return new VpTransaction().setId(id).setExpiresAt(expiresAt).setStatus(Status.RESPONSE_RECEIVED)
            .setRawResponse(rawResponse).setRawVpToken(rawVpToken).setResponseState(responseState)
            .setResponseCode(responseCode)
            .setError(error).setErrorDescription(errorDescription)
            .setValidatedVpToken(validatedVpToken).setVerifiedCredentials(verifiedCredentials).setUserProfile(userProfile);
    }

    /**
     * <p>Take the answer of the wallet back into this transaction, when the browser claims it.</p>
     *
     * @param response the answer, as built by {@link #toResponse()}
     * @return this transaction, answered
     */
    public VpTransaction withResponse(final VpTransaction response) {
        return setStatus(Status.RESPONSE_RECEIVED).setRawResponse(response.getRawResponse())
            .setRawVpToken(response.getRawVpToken()).setResponseState(response.getResponseState())
            .setResponseCode(response.getResponseCode())
            .setError(response.getError()).setErrorDescription(response.getErrorDescription())
            .setValidatedVpToken(response.getValidatedVpToken()).setVerifiedCredentials(response.getVerifiedCredentials())
            .setUserProfile(response.getUserProfile());
    }

    /**
     * <p>Log a change of status of a transaction, at debug level, as {@code transaction <id>: <from> -> <to>}.</p>
     *
     * @param transactionId the identifier of the transaction
     * @param from the former status, {@link #NONE} for a new transaction
     * @param to the new status, {@link #CONSUMED} for a transaction removed from the store
     * @param detail what caused it, or null
     */
    public static void logTransition(final String transactionId, final Object from, final Object to, final String detail) {
        if (LOGGER.isDebugEnabled()) {
            LOGGER.debug("transaction {}: {} -> {}{}", ProtocolMessages.oneLine(transactionId), from, to,
                detail == null ? Pac4jConstants.EMPTY_STRING : " (" + ProtocolMessages.oneLine(detail) + ")");
        }
    }
}
