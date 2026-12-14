package org.pac4j.jwt.credentials.authenticator;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jwt.*;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.credentials.authenticator.Authenticator;
import org.pac4j.core.exception.CredentialsException;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.exception.http.HttpAction;
import org.pac4j.core.profile.ProfileHelper;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.profile.definition.ProfileDefinitionAware;
import org.pac4j.core.profile.jwt.JwtClaims;
import org.pac4j.core.util.Announcement;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.core.util.generator.ValueGenerator;
import org.pac4j.jwt.config.encryption.ECEncryptionConfiguration;
import org.pac4j.jwt.config.encryption.EncryptionConfiguration;
import org.pac4j.jwt.config.encryption.RSAEncryptionConfiguration;
import org.pac4j.jwt.config.signature.SignatureConfiguration;
import org.pac4j.jwt.profile.JwtGenerator;
import org.pac4j.jwt.profile.JwtProfileDefinition;

import java.text.ParseException;
import java.util.*;

import static org.pac4j.core.util.CommonHelper.assertNotBlank;
import static org.pac4j.core.util.CommonHelper.assertNotNull;
import static org.pac4j.core.util.CommonHelper.buildAuthenticationChallenge;

/**
 * Authenticator for JWT. It creates the user profile and stores it in the credentials
 * for the {@link org.pac4j.core.profile.creator.AuthenticatorProfileCreator}.
 *
 * @author Jerome Leleu
 * @since 1.8.0
 */
@ToString
@Getter
@Setter
@Slf4j
@Accessors(chain = true)
public class JwtAuthenticator extends ProfileDefinitionAware implements Authenticator {

    private static final Announcement ANNOUNCE_NOSIGNCONF =
        new Announcement("Encryption configurations have been defined without any signature configuration:"
            + " this is an unusual setup; consider signing JWTs");

    private static final Announcement ANNOUNCE_ENCRYPTOPTIONAL =
        new Announcement("Encryption configurations have been defined, but not enforced so they remain optional");

    private static final String NONSIGNED_JWT_ERROR_MSG
        = "A non-signed JWT cannot be accepted as signature configurations have been defined";

    private List<EncryptionConfiguration> encryptionConfigurations = new ArrayList<>();

    private List<SignatureConfiguration> signatureConfigurations = new ArrayList<>();

    /**
     * Whether to require encrypted JWTs when at least one encryption configuration is defined.
     * Defaults to {@code true}. Set to {@code false} to also accept unencrypted JWTs.
     */
    private boolean encryptionRequired = true;

    private String realmName = Pac4jConstants.DEFAULT_REALM_NAME;

    private volatile Date expirationTime;

    /**
     * The clock skew (in seconds) accepted when checking the expiration ({@code exp}) and not before ({@code nbf}) dates.
     */
    private long clockSkewSeconds = 60;

    private ValueGenerator identifierGenerator;

    /**
     * <p>Constructor for JwtAuthenticator.</p>
     */
    public JwtAuthenticator() {}

    /**
     * <p>Constructor for JwtAuthenticator.</p>
     *
     * @param signatureConfigurations a {@link List} object
     */
    public JwtAuthenticator(final List<SignatureConfiguration> signatureConfigurations) {
        this.signatureConfigurations = new ArrayList<>(signatureConfigurations);
    }

    /**
     * <p>Constructor for JwtAuthenticator.</p>
     *
     * @param signatureConfigurations a {@link List} object
     * @param encryptionConfigurations a {@link List} object
     */
    public JwtAuthenticator(final List<SignatureConfiguration> signatureConfigurations,
        final List<EncryptionConfiguration> encryptionConfigurations) {
        this(signatureConfigurations);
        this.encryptionConfigurations = new ArrayList<>(encryptionConfigurations);
    }

    /**
     * <p>Constructor for JwtAuthenticator.</p>
     *
     * @param signatureConfiguration a {@link SignatureConfiguration} object
     */
    public JwtAuthenticator(final SignatureConfiguration signatureConfiguration) {
        setSignatureConfiguration(signatureConfiguration);
    }

    /**
     * <p>Constructor for JwtAuthenticator.</p>
     *
     * @param signatureConfiguration a {@link SignatureConfiguration} object
     * @param encryptionConfiguration a {@link EncryptionConfiguration} object
     */
    public JwtAuthenticator(final SignatureConfiguration signatureConfiguration, final EncryptionConfiguration encryptionConfiguration) {
        setSignatureConfiguration(signatureConfiguration);
        setEncryptionConfiguration(encryptionConfiguration);
    }

    /** {@inheritDoc} */
    @Override
    protected void internalInit(final boolean forceReinit) {
        assertNotBlank("realmName", this.realmName);
        setProfileDefinitionIfUndefined(new JwtProfileDefinition());

        validateEncryptionConfiguration();
        if (!encryptionConfigurations.isEmpty() && signatureConfigurations.isEmpty()) {
            ANNOUNCE_NOSIGNCONF.announce();
        }
        if (!encryptionConfigurations.isEmpty() && !encryptionRequired) {
            ANNOUNCE_ENCRYPTOPTIONAL.announce();
        }
    }

    private void validateEncryptionConfiguration() {
        if (signatureConfigurations.isEmpty() && !encryptionConfigurations.isEmpty()
            && encryptionConfigurations.stream().allMatch(config -> config instanceof RSAEncryptionConfiguration
                || config instanceof ECEncryptionConfiguration)) {
            throw new TechnicalException("A signature configuration is required when only asymmetric encryption configurations"
                + " (RSA/EC) are defined");
        }
    }

    /**
     * Validates the token and returns the corresponding claims.
     *
     * @param token the JWT
     * @return the corresponding claims, or null if validation returns no profile
     */
    public Map<String, Object> validateTokenAndGetClaims(final String token) {
        val profile = validateToken(token);
        if (profile == null) {
            return null;
        }

        final Map<String, Object> claims = new HashMap<>(profile.getAttributes());
        claims.put(JwtClaims.SUBJECT, profile.getId());

        return claims;
    }

    /**
     * Validates the token and returns the corresponding user profile.
     *
     * @param token the JWT
     * @return the corresponding user profile
     */
    public UserProfile validateToken(final String token) {
        val credentials = new TokenCredentials(token);
        try {
            validate(new CallContext(null, null), credentials);
        } catch (final HttpAction e) {
            throw new TechnicalException(e);
        } catch (final CredentialsException e) {
            LOGGER.warn("Failed to retrieve or validate credentials: {}", e.getMessage());
            LOGGER.debug("Failed to retrieve or validate credentials", e);
            return null;
        }
        return credentials.getUserProfile();
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Credentials> validate(final CallContext ctx, final Credentials cred) {
        init();
        // Initialization retries may be delayed after a failure; always enforce this security check.
        validateEncryptionConfiguration();

        val credentials = (TokenCredentials) cred;
        val token = credentials.getToken();

        if (ctx != null) {
            val webContext = ctx.webContext();
            if (webContext != null) {
                // set the www-authenticate in case of error
                webContext.setResponseHeader(HttpConstants.AUTHENTICATE_HEADER,
                    buildAuthenticationChallenge(HttpConstants.BEARER_HEADER_PREFIX, realmName));
            }
        }

        try {
            // Parse the token
            var jwt = JWTParser.parse(token);

            if (encryptionRequired && !encryptionConfigurations.isEmpty() && !(jwt instanceof EncryptedJWT)) {
                throw new CredentialsException(
                    "A non-encrypted JWT cannot be accepted as encryption configurations have been defined and are required");
            }

            if (jwt instanceof PlainJWT) {
                if (signatureConfigurations.isEmpty()) {
                    LOGGER.debug("JWT is not signed and no signature configurations -> verified");
                } else {
                    throw new CredentialsException(NONSIGNED_JWT_ERROR_MSG);
                }
            } else {

                SignedJWT signedJWT = null;
                if (jwt instanceof SignedJWT) {
                    signedJWT = (SignedJWT) jwt;
                }

                // encrypted?
                if (jwt instanceof EncryptedJWT encryptedJWT) {
                    LOGGER.debug("JWT is encrypted");

                    EncryptionConfiguration usedEncryptionConfiguration = null;
                    val header = encryptedJWT.getHeader();
                    val algorithm = header.getAlgorithm();
                    val method = header.getEncryptionMethod();
                    for (val config : encryptionConfigurations) {
                        if (config.supports(algorithm, method)) {
                            LOGGER.debug("Using encryption configuration: {}", config);
                            try {
                                config.decrypt(encryptedJWT);
                                signedJWT = encryptedJWT.getPayload().toSignedJWT();
                                if (signedJWT != null) {
                                    jwt = signedJWT;
                                }
                                usedEncryptionConfiguration = config;
                                break;
                            } catch (final JOSEException e) {
                                LOGGER.debug("Decryption fails with encryption configuration: {}, passing to the next one", config);
                            }
                        }
                    }
                    if (usedEncryptionConfiguration == null) {
                        throw invalidJwt("No encryption algorithm found for JWT", token);
                    }
                    // Even when other (e.g. symmetric) encryption configurations are also defined, a token that
                    // was actually decrypted via an asymmetric (RSA/EC) configuration proves nothing about its
                    // sender: the encryption key is public. Without a signature to check, such a token must
                    // still be rejected, regardless of what other encryption configurations are also configured.
                    if (signatureConfigurations.isEmpty()
                        && (usedEncryptionConfiguration instanceof RSAEncryptionConfiguration
                            || usedEncryptionConfiguration instanceof ECEncryptionConfiguration)) {
                        throw invalidJwt("A JWT decrypted using an asymmetric (RSA/EC) encryption "
                            + "configuration cannot be accepted without a signature configuration", token);
                    }
                }

                // signed?
                if (!signatureConfigurations.isEmpty()) {
                    if (signedJWT == null) {
                        throw new CredentialsException(NONSIGNED_JWT_ERROR_MSG);
                    }

                    LOGGER.debug("JWT is signed");

                    var verified = false;
                    var found = false;
                    val algorithm = signedJWT.getHeader().getAlgorithm();
                    for (val config : signatureConfigurations) {
                        if (config.supports(algorithm)) {
                            LOGGER.debug("Using signature configuration: {}", config);
                            try {
                                verified = config.verify(signedJWT);
                                found = true;
                                if (verified) {
                                    break;
                                }
                            } catch (final JOSEException e) {
                                LOGGER.debug("Verification fails with signature configuration: {}, passing to the next one", config);
                            }
                        }
                    }
                    if (!found) {
                        throw invalidJwt("No signature algorithm found for JWT", token);
                    }
                    if (!verified) {
                        throw invalidJwt("JWT verification failed", token);
                    }
                }
            }

            credentials.setTokenConfirmation(jwt.getJWTClaimsSet().getClaim("cnf"));
            createJwtProfile(ctx, credentials, jwt);

        } catch (final ParseException e) {
            throw new CredentialsException("Cannot decrypt / verify JWT", e);
        }

        return Optional.of(credentials);
    }

    private static CredentialsException invalidJwt(final String reason, final String token) {
        LOGGER.debug("{}: {}", reason, token);
        return new CredentialsException(reason);
    }

    /**
     * <p>createJwtProfile.</p>
     *
     * @param ctx a {@link CallContext} object
     * @param credentials a {@link TokenCredentials} object
     * @param jwt a {@link JWT} object
     * @throws ParseException if any.
     */
    @SuppressWarnings("unchecked")
    protected void createJwtProfile(final CallContext ctx, final TokenCredentials credentials, final JWT jwt) throws ParseException {
        val claimSet = jwt.getJWTClaimsSet();
        var subject = claimSet.getSubject();
        if (subject == null) {
            if (identifierGenerator != null) {
                subject = identifierGenerator.generateValue(ctx);
            }
            if (subject == null) {
                throw new TechnicalException("The JWT must contain a subject or an id must be generated via the identifierGenerator");
            }
        }

        // RFC 7519 §4.1.4 and §4.1.5: a small leeway may be provided to account for clock skew
        val now = new Date();
        val expTime = claimSet.getExpirationTime();
        if (expTime != null) {
            if (expTime.before(new Date(now.getTime() - clockSkewSeconds * 1000))) {
                throw new CredentialsException("The JWT is expired");
            }
            val expirationLimit = expirationTime;
            if (expirationLimit != null && expTime.after(expirationLimit)) {
                throw new CredentialsException("The JWT expiration exceeds the configured limit");
            }
        }

        val nbfTime = claimSet.getNotBeforeTime();
        if (nbfTime != null && nbfTime.after(new Date(now.getTime() + clockSkewSeconds * 1000))) {
            throw new CredentialsException("The JWT is not yet valid");
        }

        val attributes = new HashMap<>(claimSet.getClaims());
        attributes.remove(JwtClaims.SUBJECT);

        Collection<String> roles = (List<String>) attributes.remove(JwtGenerator.INTERNAL_ROLES);
        val linkedId = (String) attributes.remove(JwtGenerator.INTERNAL_LINKEDID);

        val profile = getProfileDefinition().newProfile(subject);
        profile.setId(ProfileHelper.sanitizeIdentifier(subject));
        getProfileDefinition().convertAndAdd(profile, attributes, null);

        if (roles != null) {
            profile.addRoles(roles);
        }
        if (linkedId != null) {
            profile.setLinkedId(linkedId);
        }
        credentials.setUserProfile(profile);
    }

    /**
     * <p>setSignatureConfiguration.</p>
     *
     * @param signatureConfiguration a {@link SignatureConfiguration} object
     */
    public void setSignatureConfiguration(final SignatureConfiguration signatureConfiguration) {
        addSignatureConfiguration(signatureConfiguration);
    }

    /**
     * <p>addSignatureConfiguration.</p>
     *
     * @param signatureConfiguration a {@link SignatureConfiguration} object
     */
    public void addSignatureConfiguration(final SignatureConfiguration signatureConfiguration) {
        assertNotNull("signatureConfiguration", signatureConfiguration);
        signatureConfigurations.add(signatureConfiguration);
    }

    /**
     * <p>Setter for the field <code>signatureConfigurations</code>.</p>
     *
     * @param signatureConfigurations a {@link List} object
     */
    public void setSignatureConfigurations(final List<SignatureConfiguration> signatureConfigurations) {
        assertNotNull("signatureConfigurations", signatureConfigurations);
        this.signatureConfigurations = new ArrayList<>(signatureConfigurations);
    }

    /**
     * <p>setEncryptionConfiguration.</p>
     *
     * @param encryptionConfiguration a {@link EncryptionConfiguration} object
     */
    public void setEncryptionConfiguration(final EncryptionConfiguration encryptionConfiguration) {
        addEncryptionConfiguration(encryptionConfiguration);
    }

    /**
     * <p>addEncryptionConfiguration.</p>
     *
     * @param encryptionConfiguration a {@link EncryptionConfiguration} object
     */
    public void addEncryptionConfiguration(final EncryptionConfiguration encryptionConfiguration) {
        assertNotNull("encryptionConfiguration", encryptionConfiguration);
        encryptionConfigurations.add(encryptionConfiguration);
    }

    /**
     * <p>Setter for the field <code>encryptionConfigurations</code>.</p>
     *
     * @param encryptionConfigurations a {@link List} object
     */
    public void setEncryptionConfigurations(final List<EncryptionConfiguration> encryptionConfigurations) {
        assertNotNull("encryptionConfigurations", encryptionConfigurations);
        this.encryptionConfigurations = new ArrayList<>(encryptionConfigurations);
    }

    /**
     * <p>Setter for the field <code>expirationTime</code>.</p>
     *
     * @param expirationTime a {@link Date} object
     */
    public void setExpirationTime(final Date expirationTime) {
        this.expirationTime = expirationTime == null ? null : new Date(expirationTime.getTime());
    }

    /**
     * <p>Getter for the field <code>expirationTime</code>.</p>
     *
     * @return a {@link Date} object
     */
    public Date getExpirationTime() {
        val expirationLimit = expirationTime;
        return expirationLimit == null ? null : new Date(expirationLimit.getTime());
    }
}
