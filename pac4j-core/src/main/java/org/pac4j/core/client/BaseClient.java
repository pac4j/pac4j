package org.pac4j.core.client;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.authorization.generator.AuthorizationGenerator;
import org.pac4j.core.config.Config;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.authenticator.Authenticator;
import org.pac4j.core.credentials.extractor.CredentialsExtractor;
import org.pac4j.core.exception.CredentialsException;
import org.pac4j.core.logout.handler.SessionLogoutHandler;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.profile.creator.AuthenticatorProfileCreator;
import org.pac4j.core.profile.creator.ProfileCreator;
import org.pac4j.core.profile.factory.ProfileFactory;
import org.pac4j.core.util.Announcement;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.core.util.InitializableObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * This class is the default implementation of an authentication client (whatever the mechanism).
 *
 * @author Jerome Leleu
 * @since 1.4.0
 */
@Getter
@Setter
@ToString(exclude = "logger")
@Accessors(chain = true)
public abstract class BaseClient extends InitializableObject implements Client {

    private static final Announcement ANNOUNCEMENT = new Announcement("Be careful when using the 'setProfileFactoryWhenNotAuthenticated'"
        + " method: a custom profile is returned when the authentication fails or is cancelled and it is stored for the whole session. "
        + "You may need to define additional 'Authorizer's to secure your web resources.");

    protected final Logger logger = LoggerFactory.getLogger(getClass());

    private String name;

    private List<AuthorizationGenerator> authorizationGenerators = new ArrayList<>();

    private CredentialsExtractor credentialsExtractor;

    private Authenticator authenticator;

    private ProfileCreator profileCreator = AuthenticatorProfileCreator.INSTANCE;

    private Map<String, Object> customProperties = new LinkedHashMap<>();

    private ProfileFactory profileFactoryWhenNotAuthenticated;

    private boolean multiProfile = false;

    protected Boolean saveProfileInSession;

    private Config config;

    /** {@inheritDoc} */
    @Override
    public String getName() {
        if (StringUtils.isBlank(this.name)) {
            return this.getClass().getSimpleName();
        }
        return this.name;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Credentials> getCredentials(final CallContext ctx) {
        init();
        Credentials credentials = null;
        try {
            credentials = this.credentialsExtractor.extract(ctx).orElse(null);
            checkCredentials(ctx, credentials);
            return Optional.ofNullable(credentials);
        } catch (final CredentialsException e) {
            checkCredentials(ctx, credentials);
            logger.info("Failed to retrieve credentials: {}", e.getMessage());
            logger.debug("Failed to retrieve redentials", e);
        }
        return Optional.empty();
    }

    /** {@inheritDoc} */
    @Override
    public final Optional<Credentials> validateCredentials(final CallContext ctx, final Credentials credentials) {
        if (credentials != null) {
            init();
            val t0 = System.currentTimeMillis();
            try {
                return internalValidateCredentials(ctx, credentials);
            } finally {
                val t1 = System.currentTimeMillis();
                logger.debug("Credentials validation took: {} ms", t1 - t0);
            }
        }
        return Optional.empty();
    }

    /**
     * <p>internalValidateCredentials.</p>
     *
     * @param ctx a {@link CallContext} object
     * @param credentials a {@link Credentials} object
     * @return a {@link Optional} object
     */
    protected Optional<Credentials> internalValidateCredentials(final CallContext ctx, final Credentials credentials) {
        Credentials newCredentials = null;
        try {
            newCredentials = this.authenticator.validate(ctx, credentials).orElse(null);
            checkCredentials(ctx, newCredentials);
            return Optional.ofNullable(newCredentials);
        } catch (final CredentialsException e) {
            checkCredentials(ctx, newCredentials);
            logger.info("Failed to validate credentials: {}", e.getMessage());
            logger.debug("Failed to validate credentials", e);
            return Optional.empty();
        }
    }

    /**
     * Check the credentials.
     *
     * @param ctx the context
     * @param credentials the credentials
     */
    protected void checkCredentials(final CallContext ctx, final Credentials credentials) {}

    /** {@inheritDoc} */
    @Override
    public final Optional<UserProfile> getUserProfile(CallContext ctx, final Credentials credentials) {
        init();
        logger.debug("credentials: {}", credentials);
        if (credentials == null) {
            if (profileFactoryWhenNotAuthenticated != null) {
                val customProfile = profileFactoryWhenNotAuthenticated.apply(new Object[] {ctx.webContext()});
                logger.debug("force custom profile when not authenticated: {}", customProfile);
                return Optional.ofNullable(customProfile);
            } else {
                return Optional.empty();
            }
        }

        val created = postProfileCreation(ctx, credentials, createProfile(ctx, credentials));
        logger.debug("profile: {}", created);
        if (created.isEmpty()) {
            return created;
        }

        var profile = created.get();
        profile.setClientName(getName());
        for (val generator : authorizationGenerators) {
            val result = generator.generate(ctx, profile);
            if (result.isEmpty()) {
                return result;
            }
            val next = result.get();
            if (next != profile && next.getClientName() == null) {
                next.setClientName(getName());
            }
            profile = next;
        }
        return Optional.of(profile);
    }

    /**
     * Create the authenticated profile before applying authorization generators.
     *
     * @param ctx the call context
     * @param credentials the credentials
     * @return the created profile
     */
    protected Optional<UserProfile> createProfile(final CallContext ctx, final Credentials credentials) {
        return this.profileCreator.create(ctx, credentials);
    }

    /**
     * Inspect the result of profile creation before applying authorization generators.
     *
     * @param ctx the call context
     * @param credentials the credentials used to create the profile
     * @param profile the result of profile creation
     * @return the profile to use, or empty to reject it
     */
    protected Optional<UserProfile> postProfileCreation(final CallContext ctx, final Credentials credentials,
                                                        final Optional<UserProfile> profile) {
        return profile;
    }

    /**
     * Whether validation was delegated to the profile creator and it returned no profile.
     *
     * @param profile the result of profile creation
     * @return whether the profile creator rejected the credentials
     */
    protected boolean rejectedByProfileCreator(final Optional<UserProfile> profile) {
        return profile.isEmpty() && getAuthenticator() == Authenticator.ALWAYS_VALIDATE;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<UserProfile> renewUserProfile(final CallContext ctx, final UserProfile profile) {
        return Optional.empty();
    }

    /**
     * Notify of the web session renewal.
     *
     * @param ctx          the context
     * @param oldSessionId the old session identifier
     */
    public void notifySessionRenewal(final CallContext ctx, final String oldSessionId) {}

    /**
     * <p>Setter for the field <code>authorizationGenerators</code>.</p>
     *
     * @param authorizationGenerators a {@link List} object
     */
    public void setAuthorizationGenerators(final List<AuthorizationGenerator> authorizationGenerators) {
        CommonHelper.assertNotNull("authorizationGenerators", authorizationGenerators);
        this.authorizationGenerators = new ArrayList<>(authorizationGenerators);
    }

    /**
     * <p>Setter for the field <code>authorizationGenerators</code>.</p>
     *
     * @param authorizationGenerators a {@link AuthorizationGenerator} object
     */
    public void setAuthorizationGenerators(final AuthorizationGenerator... authorizationGenerators) {
        CommonHelper.assertNotNull("authorizationGenerators", authorizationGenerators);
        this.authorizationGenerators = new ArrayList<>(Arrays.asList(authorizationGenerators));
    }

    /**
     * <p>addAuthorizationGenerator.</p>
     *
     * @param authorizationGenerator a {@link AuthorizationGenerator} object
     */
    public void addAuthorizationGenerator(final AuthorizationGenerator authorizationGenerator) {
        CommonHelper.assertNotNull("authorizationGenerator", authorizationGenerator);
        this.authorizationGenerators.add(authorizationGenerator);
    }

    /**
     * <p>setCredentialsExtractorIfUndefined.</p>
     *
     * @param credentialsExtractor a {@link CredentialsExtractor} object
     */
    protected void setCredentialsExtractorIfUndefined(final CredentialsExtractor credentialsExtractor) {
        if (this.credentialsExtractor == null) {
            this.credentialsExtractor = credentialsExtractor;
        }
    }

    /**
     * <p>setAuthenticatorIfUndefined.</p>
     *
     * @param authenticator a {@link Authenticator} object
     */
    protected void setAuthenticatorIfUndefined(final Authenticator authenticator) {
        if (this.authenticator == null) {
            this.authenticator = authenticator;
        }
    }

    /**
     * <p>setProfileCreatorIfUndefined.</p>
     *
     * @param profileCreator a {@link ProfileCreator} object
     */
    protected void setProfileCreatorIfUndefined(final ProfileCreator profileCreator) {
        if (this.profileCreator == null || this.profileCreator == AuthenticatorProfileCreator.INSTANCE) {
            this.profileCreator = profileCreator;
        }
    }

    /**
     * <p>Setter for the field <code>customProperties</code>.</p>
     *
     * @param customProperties a {@link Map} object
     */
    public void setCustomProperties(final Map<String, Object> customProperties) {
        CommonHelper.assertNotNull("customProperties", customProperties);
        this.customProperties =  customProperties;
    }

    /**
     * <p>Setter for the field <code>profileFactoryWhenNotAuthenticated</code>.</p>
     *
     * @param profileFactoryWhenNotAuthenticated a {@link ProfileFactory} object
     */
    public void setProfileFactoryWhenNotAuthenticated(final ProfileFactory profileFactoryWhenNotAuthenticated) {
        ANNOUNCEMENT.announce();
        this.profileFactoryWhenNotAuthenticated = profileFactoryWhenNotAuthenticated;
    }

    /**
     * <p>isMultiProfile.</p>
     *
     * @param context a {@link WebContext} object
     * @param profile a {@link UserProfile} object
     * @return a boolean
     */
    public boolean isMultiProfile(final WebContext context, final UserProfile profile) {
        return multiProfile;
    }

    /**
     * <p>Getter for the field <code>saveProfileInSession</code>.</p>
     *
     * @param context a {@link WebContext} object
     * @param profile a {@link UserProfile} object
     * @return a {@link Boolean} object
     */
    public Boolean getSaveProfileInSession(final WebContext context, final UserProfile profile) {
        return saveProfileInSession;
    }

    public SessionLogoutHandler findSessionLogoutHandler() {
        if (getConfig() != null) {
            return getConfig().getSessionLogoutHandler();
        }
        return null;
    }
}
