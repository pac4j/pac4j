package org.pac4j.openid4vp.config;

import lombok.extern.slf4j.Slf4j;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.pac4j.core.client.config.BaseClientConfiguration;
import org.pac4j.core.store.Store;
import org.pac4j.core.util.generator.RandomValueGenerator;
import org.pac4j.core.util.generator.ValueGenerator;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.util.Base64URL;
import com.nimbusds.jose.util.X509CertUtils;
import lombok.val;
import org.pac4j.core.exception.TechnicalException;
import lombok.AccessLevel;
import org.pac4j.core.config.properties.JwksProperties;
import org.pac4j.core.config.properties.KeystoreProperties;
import org.pac4j.core.config.properties.ResourceProperties;
import org.pac4j.core.util.Announcement;
import org.pac4j.core.util.JwkHelper;
import org.pac4j.openid4vp.transaction.VpTransaction;
import org.pac4j.openid4vp.transaction.VpTransactionStore;
import org.pac4j.openid4vp.dcql.DcqlQuery;
import org.pac4j.openid4vp.profile.ProfileIdResolver;
import org.pac4j.openid4vp.verifier.CredentialVerifier;
import org.pac4j.openid4vp.verifier.SdJwtVcVerifier;
import org.pac4j.openid4vp.verifier.MdocVerifier;
import org.springframework.core.io.ByteArrayResource;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.cert.CertificateParsingException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentMap;

import static org.pac4j.core.util.CommonHelper.assertNotBlank;
import static org.pac4j.core.util.CommonHelper.assertNotNull;
import static org.pac4j.core.util.CommonHelper.assertTrue;

/**
 * The configuration of an OpenID4VP verifier (relying party).
 *
 * <p>The defaults are the ones mandated by the high assurance interoperability profile (HAIP), which the
 * EUDI architecture and reference framework relies on: the {@code x509_hash} client identifier prefix, a
 * signed request object served by reference, an encrypted response posted directly, and ES256 as the
 * signature algorithm.</p>
 *
 * @author Jerome LELEU
 * @since 6.6.0
 */
@Getter
@Setter
@ToString
@Accessors(chain = true)
@Slf4j
public class OpenId4VpConfiguration extends BaseClientConfiguration {

    private static final Announcement ANNOUNCE_CLEAR_RESPONSE =
        new Announcement("An unencrypted response mode is used: the credentials will travel in clear, readable by whatever "
            + "carries them before they reach this application, be it a TLS termination and its logs or the page itself. The "
            + "high assurance profile mandates an encrypted response mode, and so does the EUDI wallet");

    private static final Announcement ANNOUNCE_UNSIGNED_REQUEST =
        new Announcement("An unsigned request is used: the wallet has no way to authenticate this verifier, the End-User "
            + "only sees where the answer will go, and the request must not be shown as a QR code, where nothing tells "
            + "the End-User who is asking. The high assurance profile mandates a signed request, and so does the EUDI "
            + "wallet: keep this prefix for development");

    /** The default lifetime of a presentation request, in seconds. */
    public static final int DEFAULT_TRANSACTION_LIFETIME_SECONDS = 300;

    /** The signature algorithm mandated by the high assurance profile, and the curve it implies. */
    public static final JWSAlgorithm DEFAULT_SIGNING_ALGORITHM = JWSAlgorithm.ES256;

    /**
     * The identifier of this verifier, without its prefix: a DNS name for {@link ClientIdPrefix#X509_SAN_DNS},
     * the DID for {@link ClientIdPrefix#DECENTRALIZED_IDENTIFIER}. Computed, and not to be set, for the default
     * {@link ClientIdPrefix#X509_HASH} and for {@link ClientIdPrefix#REDIRECT_URI}.
     */
    private String clientId;

    private ClientIdPrefix clientIdPrefix = ClientIdPrefix.X509_HASH;

    private ResponseMode responseMode = ResponseMode.DIRECT_POST_JWT;

    /**
     * The DCQL query: which credentials, with which claims. Built programmatically, or given as JSON with
     * {@link #setDcqlQuery(String)}. Required and checked at initialization, including when {@link #scope}
     * is configured.
     *
     * <p>When {@code scope} is absent or blank, this query is sent as {@code dcql_query}. Otherwise, only
     * the scope alias is sent, and this query must describe the equivalent request. In both cases, a snapshot
     * of this query is saved with the transaction and used to validate the response.</p>
     *
     * @see <a href="https://openid.net/specs/openid-4-verifiable-presentations-1_0.html#dcql_query">
     *     OpenID4VP 1.0, Digital Credentials Query Language</a>
     */
    private DcqlQuery dcqlQuery;

    /**
     * An optional alias for the DCQL query: "Such a scope parameter value MUST be an alias for a well-defined DCQL
     * query". The ecosystem defines the supported aliases and their meaning; the wallet must support the chosen alias.
     *
     * <p>When non-blank, this value is sent as {@code scope} instead of {@code dcql_query}.
     * {@link #dcqlQuery} must still contain the equivalent query for response validation: configuring a scope
     * alone is rejected at initialization. When absent or blank, the DCQL query itself is sent.</p>
     *
     * @see <a href="https://openid.net/specs/openid-4-verifiable-presentations-1_0.html#request_scope">
     *     OpenID4VP 1.0, using scope parameter to request presentations</a>
     */
    private String scope;

    /**
     * The attestations about this verifier sent to the wallet, the {@code verifier_info} parameter: what a
     * third party says it is entitled to ask. Stable for a verifier, hence configured once. Empty by default,
     * the parameter is then not sent.
     */
    private List<VerifierAttestation> verifierInfo = new ArrayList<>();

    /**
     * The {@code iss} claim of the signed request object, sent as is. None by default: "The client_id claim is
     * required as defined below and would be redundant with a possible iss claim in the Request Object which is
     * commonly used in JAR. To avoid breaking existing JAR implementations, the iss claim MAY be present in the
     * Request Object. However, if it is present, the Wallet MUST ignore it." Set it for a wallet which still reads
     * it, with the value that wallet expects: the client identifier, or the bare DID with the
     * {@code decentralized_identifier} prefix.
     *
     * @see <a href="https://openid.net/specs/openid-4-verifiable-presentations-1_0.html#section-5">
     *     OpenID4VP 1.0, Authorization Request</a>
     */
    private String requestObjectIssuer;

    /** Where the signing key comes from: a JWKS, or a keystore when it is not defined. */
    private JwksProperties jwks = new JwksProperties();

    private KeystoreProperties keystore = new KeystoreProperties();

    /**
     * Signs the request object, resolved from the sources above at initialization. The signature algorithm is
     * derived from the key itself, so a P-256 key gives the ES256 the profile mandates and there is no second
     * setting to keep in agreement with it.
     */
    @Setter(AccessLevel.NONE)
    @ToString.Exclude
    private JWK requestObjectSigningKey;

    /**
     * The verifiers, by credential format: one for each format the DCQL query asks for, SD-JWT VC and mdoc
     * being registered by default. Their formats are the ones published to the wallet as supported.
     */
    private Map<CredentialFormat, CredentialVerifier> credentialVerifiers = defaultCredentialVerifiers();

    private static Map<CredentialFormat, CredentialVerifier> defaultCredentialVerifiers() {
        val verifiers = new LinkedHashMap<CredentialFormat, CredentialVerifier>();
        verifiers.put(CredentialFormat.SD_JWT_VC, new SdJwtVcVerifier());
        verifiers.put(CredentialFormat.MSO_MDOC, new MdocVerifier());
        return verifiers;
    }

    /**
     * Derives the profile identifier from the verified credentials, as the SAML configuration names the attribute
     * used as identifier. Checked against the DCQL query at initialization. When absent, {@code OpenId4VpClient}
     * uses {@link ProfileIdResolver#issuerAndClaim(String) issuerAndClaim("sub")}, while {@code EudiWalletClient}
     * has no default and refuses to initialize, no PID attribute being assumed to be a stable identifier.
     */
    private ProfileIdResolver profileIdResolver;

    /**
     * How long a presentation request stays valid. It is stamped on each transaction, sent to the wallet in
     * the request object, and the store drops the transaction on that very date.
     */
    private int transactionLifetimeSeconds = DEFAULT_TRANSACTION_LIFETIME_SECONDS;

    private Store<String, VpTransaction> transactionStore = new VpTransactionStore();

    private ValueGenerator nonceGenerator = new RandomValueGenerator(32);

    private ValueGenerator transactionIdGenerator = new RandomValueGenerator(32);

    /**
     * Generates the {@code state} sent with every request invoking a wallet by URL, and checked on the response.
     * It binds the response to the request when no holder binding proof brings the nonce back: "the Verifier MUST
     * include a state parameter [...] ensure that the value is a cryptographically strong pseudo-random number with
     * at least 128 bits of entropy". The default draws two random UUIDs, i.e. 244 random bits.
     *
     * @see <a href="https://openid.net/specs/openid-4-verifiable-presentations-1_0.html#section-5.3">
     *     OpenID4VP 1.0, requesting presentations without holder binding proofs</a>
     */
    private ValueGenerator stateGenerator = new RandomValueGenerator(64);

    /** The custom scheme used to invoke a wallet on the same device. */
    private String walletScheme = "openid4vp://";

    /**
     * Return the pac4j callback URL as {@code redirect_uri} in the response to the wallet's POST, so that
     * it opens the browser again on the same device. Disabled by default. The callback URL is captured
     * before invoking the wallet and returned with a fresh {@code response_code}. The callback verifies
     * the code, completes authentication and restores the saved request automatically.
     */
    private boolean useRedirectUri;

    /**
     * How the wallet fetches the request object. Announced in the wallet URL when the request is signed,
     * meaningless otherwise: an unsigned request has no request URI, and the digital credentials API hands
     * the request object over directly.
     */
    private RequestUriMethod requestUriMethod = RequestUriMethod.POST;

    /** {@inheritDoc} */
    @Override
    protected void internalInit(final boolean forceReinit) {
        assertNotNull("clientIdPrefix", clientIdPrefix);
        assertNotNull("responseMode", responseMode);
        assertNotNull("transactionStore", transactionStore);
        assertNotNull("nonceGenerator", nonceGenerator);
        assertNotNull("transactionIdGenerator", transactionIdGenerator);
        assertNotNull("stateGenerator", stateGenerator);
        assertNotNull("requestUriMethod", requestUriMethod);
        assertNotNull("dcqlQuery", dcqlQuery);
        assertNotNull("credentialVerifiers", credentialVerifiers);
        dcqlQuery.check();
        // the presentations come back indexed by the credential query they answer, whose format picks the
        // verifier: a format without any could never be verified, better refused here than at the first response
        dcqlQuery.getCredentials().forEach(credential -> assertNotNull("credentialVerifier for the format "
            + credential.getFormat().getValue() + " of the credential query " + credential.getId(),
            credentialVerifiers.get(credential.getFormat())));
        // a mapping which can never find its identifier fails here, not at every login
        if (profileIdResolver != null) {
            profileIdResolver.check(dcqlQuery);
        }
        assertTrue(transactionLifetimeSeconds > 0, "transactionLifetimeSeconds must be greater than zero");
        assertNotNull("verifierInfo", verifierInfo);
        verifierInfo.forEach(VerifierAttestation::check);
        checkResponseModeBinding();
        if (!responseMode.isEncrypted()) {
            ANNOUNCE_CLEAR_RESPONSE.announce();
        }

        if (clientIdPrefix.isSignedRequest()) {
            if (jwks != null && jwks.isDefined()) {
                makeReadableMultipleTimes(jwks);
            } else if (keystore != null && keystore.getKeystoreGenerator() == null) {
                makeReadableMultipleTimes(keystore);
            }
            requestObjectSigningKey = JwkHelper.resolveSigningKey(jwks, keystore, DEFAULT_SIGNING_ALGORITHM);
        } else {
            // OpenID4VP 1.0, the redirect_uri prefix: "Requests using the redirect_uri Client Identifier Prefix cannot be
            // signed because there is no method for the Wallet to obtain a trusted key for verification"
            // https://openid.net/specs/openid-4-verifiable-presentations-1_0.html#client_identifier_prefixes
            requestObjectSigningKey = null;
            ANNOUNCE_UNSIGNED_REQUEST.announce();
        }
        if (publishesCertificateChain()) {
            assertTrue(requestObjectSigningKey.getX509CertChain() != null && !requestObjectSigningKey.getX509CertChain().isEmpty(),
                "the signing key must carry a certificate chain for the " + clientIdPrefix.getValue()
                    + " client identifier prefix: load it from a keystore, or from a JWKS holding a x5c member");
            requestObjectSigningKey = withoutTrustAnchor(requestObjectSigningKey);
        }
        if (clientIdPrefix == ClientIdPrefix.X509_HASH) {
            // the identifier is the certificate itself: computed rather than typed, so that it cannot diverge
            clientId = computeCertificateHash();
        }
        if (clientIdPrefix == ClientIdPrefix.DECENTRALIZED_IDENTIFIER) {
            // OpenID4VP 1.0, the decentralized_identifier prefix: "a particular public key used to sign the request
            // in question MUST be identified by the kid in the JOSE Header"
            // https://openid.net/specs/openid-4-verifiable-presentations-1_0.html#client_identifier_prefixes
            assertTrue(requestObjectSigningKey.getKeyID() != null,
                "the signing key must carry a key identifier for the decentralized_identifier client identifier prefix: "
                    + "the wallet looks the key up in the DID document by the kid of the request object");
        }
        if (clientIdPrefix == ClientIdPrefix.REDIRECT_URI) {
            // the identifier is the response URI of each transaction: derived there, never typed here
            clientId = null;
        } else {
            assertNotBlank("clientId", clientId);
        }
        if (clientIdPrefix == ClientIdPrefix.X509_SAN_DNS) {
            checkClientIdIsASubjectAlternativeName();
        }
        LOGGER.debug("OpenID4VP configuration checked: {} credential queries, verifier formats={}, signed requests={}",
            dcqlQuery.getCredentials().size(), credentialVerifiers.keySet(), clientIdPrefix.isSignedRequest());
    }

    // The client revalidates the configuration after applying its settings. Only open streams need buffering.
    private static void makeReadableMultipleTimes(final ResourceProperties properties) {
        synchronized (properties) {
            val resource = properties.getResource();
            if (resource != null && resource.isOpen()) {
                try {
                    properties.setResource(new ByteArrayResource(resource.getContentAsByteArray()));
                } catch (final IOException e) {
                    throw new TechnicalException(e);
                }
            }
        }
    }

    /**
     * Sets the query used to validate the response. It is also sent to the wallet unless {@link #scope}
     * is non-blank, in which case it must describe the equivalent request represented by that alias.
     * The query is required and checked at initialization.
     *
     * @param dcqlQuery the query; null clears it and causes initialization to fail
     * @return this configuration
     */
    public OpenId4VpConfiguration setDcqlQuery(final DcqlQuery dcqlQuery) {
        this.dcqlQuery = dcqlQuery;
        return this;
    }

    /**
     * Parses and sets the query from its JSON form, with the same sending and validation rules as
     * {@link #setDcqlQuery(DcqlQuery)}. Parsing happens immediately; the query is required and checked
     * at initialization.
     *
     * @param dcqlQuery the query as JSON text; null clears it and causes initialization to fail
     * @return this configuration
     */
    public OpenId4VpConfiguration setDcqlQuery(final String dcqlQuery) {
        this.dcqlQuery = dcqlQuery == null ? null : DcqlQuery.parse(dcqlQuery);
        return this;
    }

    /**
     * <p>Refuse a response mode which belongs to the other binding: a wallet invoked by a URL posts its
     * answer, it cannot return it through the digital credentials API.</p>
     */
    protected void checkResponseModeBinding() {
        assertTrue(!responseMode.isOverDcApi(), "the " + responseMode.getValue() + " response mode belongs to the digital "
            + "credentials API: a wallet invoked by a URL posts its answer, use " + ResponseMode.DIRECT_POST_JWT.getValue());
    }

    /**
     * <p>For the {@code x509_san_dns} prefix, the client identifier must be a DNS name found among the
     * subject alternative names of the leaf certificate, otherwise the wallet refuses the request.</p>
     *
     * @see <a href="https://openid.net/specs/openid-4-verifiable-presentations-1_0.html#client_identifier_prefixes">
 *     OpenID4VP 1.0, the x509_san_dns prefix</a>
     */
    protected void checkClientIdIsASubjectAlternativeName() {
        try {
            val leaf = X509CertUtils.parse(requestObjectSigningKey.getX509CertChain().get(0).decode());
            val names = leaf.getSubjectAlternativeNames();
            val dnsNames = new ArrayList<String>();
            if (names != null) {
                for (val name : names) {
                    // a general name is a pair: its type, then its value; 2 is dNSName
                    if (Integer.valueOf(2).equals(name.get(0))) {
                        dnsNames.add(String.valueOf(name.get(1)));
                    }
                }
            }
            assertTrue(dnsNames.stream().anyMatch(clientId::equalsIgnoreCase),
                "the client identifier '" + clientId + "' must be a dNSName subject alternative name of the leaf "
                    + "certificate for the x509_san_dns client identifier prefix, but it holds: " + dnsNames);
        } catch (final CertificateParsingException e) {
            throw new TechnicalException(e);
        }
    }

    /**
     * <p>The signing key with the trust anchor removed from its certificate chain, when the chain ends with
     * one: HAIP has it that "The X.509 certificate of the trust anchor MUST NOT be included in the x5c JOSE
     * header of the request object". A keystore hands the chain over whole, root included, so it is trimmed
     * here once and for all, the leaf and the intermediates staying in place.</p>
     *
     * @param key the signing key as loaded
     * @return the key to sign and publish with
     * @see <a href="https://openid.net/specs/openid4vc-high-assurance-interoperability-profile-1_0.html">HAIP</a>
     */
    protected JWK withoutTrustAnchor(final JWK key) {
        val chain = key.getX509CertChain();
        if (chain == null || chain.size() < 2) {
            return key;
        }
        val last = X509CertUtils.parse(chain.get(chain.size() - 1).decode());
        if (last == null || !last.getSubjectX500Principal().equals(last.getIssuerX500Principal())) {
            return key;
        }
        try {
            last.verify(last.getPublicKey());
        } catch (final GeneralSecurityException e) {
            // A rollover certificate can have the same issuer and subject but be signed with the previous key.
            return key;
        }
        val trimmed = chain.subList(0, chain.size() - 1);
        if (key instanceof ECKey ecKey) {
            return new ECKey.Builder(ecKey).x509CertChain(trimmed).build();
        }
        if (key instanceof RSAKey rsaKey) {
            return new RSAKey.Builder(rsaKey).x509CertChain(trimmed).build();
        }
        return key;
    }

    /**
     * <p>The value of the {@code x509_hash} client identifier: the base64url-encoded SHA-256 hash of the
     * DER-encoded leaf certificate. Always computed from the first certificate of the chain, the one published
     * in the request object, rather than read from a {@code x5t#S256} thumbprint which a hand-written JWKS may
     * have let drift from it: the wallet hashes what it receives, so must we.</p>
     *
     * @see <a href="https://openid.net/specs/openid-4-verifiable-presentations-1_0.html#client_identifier_prefixes">
 *     OpenID4VP 1.0, the x509_hash prefix</a>
     *
     * @return the hash
     */
    protected String computeCertificateHash() {
        try {
            val leaf = requestObjectSigningKey.getX509CertChain().get(0).decode();
            return Base64URL.encode(MessageDigest.getInstance("SHA-256").digest(leaf)).toString();
        } catch (final NoSuchAlgorithmException e) {
            throw new TechnicalException(e);
        }
    }

    /**
     * <p>Whether the certificate chain must be published in the request object: the wallet trusts this
     * verifier through its certificate rather than through its key.</p>
     *
     * @return a boolean
     */
    public boolean publishesCertificateChain() {
        return clientIdPrefix == ClientIdPrefix.X509_SAN_DNS || clientIdPrefix == ClientIdPrefix.X509_HASH;
    }

    /**
     * <p>The signature algorithm of the request object, derived from the signing key.</p>
     *
     * @return a {@link JWSAlgorithm} object
     */
    public JWSAlgorithm computeRequestObjectSigningAlgorithm() {
        return JwkHelper.determineAlgorithm(requestObjectSigningKey, false);
    }

    /**
     * <p>The client identifier as sent to the wallet: the prefix, then the identifier itself.</p>
     *
     * @return a {@link String} object
     */
    public String computeClientId() {
        assertTrue(clientIdPrefix != ClientIdPrefix.REDIRECT_URI,
            "the redirect_uri client identifier is the response URI of a transaction: compute it with that URI");
        return clientIdPrefix.getValue() + ":" + clientId;
    }

    /**
     * <p>The client identifier of a transaction, for the {@code redirect_uri} prefix: the response URI itself,
     * which the wallet may use as such to post its answer.</p>
     *
     * @param responseUri the response URI of the transaction
     * @return the client identifier
     */
    public String computeClientId(final String responseUri) {
        if (clientIdPrefix == ClientIdPrefix.REDIRECT_URI) {
            return clientIdPrefix.getValue() + ":" + responseUri;
        }
        return computeClientId();
    }

    /**
     * Set the verifiers by format. A {@link ConcurrentMap} is shared with the caller so that
     * {@link #addCredentialVerifier} can update it during iteration. Other maps are copied in iteration order.
     *
     * @param credentialVerifiers the verifiers by format
     * @return this configuration
     */
    public OpenId4VpConfiguration setCredentialVerifiers(final Map<CredentialFormat, CredentialVerifier> credentialVerifiers) {
        if (credentialVerifiers == null || credentialVerifiers instanceof ConcurrentMap<?, ?>) {
            this.credentialVerifiers = credentialVerifiers;
        } else {
            this.credentialVerifiers = new LinkedHashMap<>(credentialVerifiers);
        }
        return this;
    }

    /**
     * <p>Register a verifier for the format it declares.</p>
     *
     * @param verifier a {@link CredentialVerifier} object
     * @return this configuration
     */
    public OpenId4VpConfiguration addCredentialVerifier(final CredentialVerifier verifier) {
        assertNotNull("verifier", verifier);
        credentialVerifiers.put(verifier.getFormat(), verifier);
        return this;
    }
}
