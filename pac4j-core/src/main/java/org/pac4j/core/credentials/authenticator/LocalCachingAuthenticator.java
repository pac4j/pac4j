package org.pac4j.core.credentials.authenticator;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.profile.ProfileHelper;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.store.GuavaStore;
import org.pac4j.core.store.Store;
import org.pac4j.core.util.InitializableObject;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * An authenticator that caches the result of an authentication based on the credentials.
 *
 * Add the <code>guava</code> dependency to use this class.
 *
 * @author Misagh Moayyed
 * @since 1.8
 */
@Getter
@Setter
@Slf4j
@ToString
@Accessors(chain = true)
public class LocalCachingAuthenticator extends InitializableObject implements Authenticator {

    private Authenticator delegate;
    private int cacheSize;
    private int timeout;
    private TimeUnit timeUnit;

    private Store<Credentials, UserProfile> store;

    /**
     * <p>Constructor for LocalCachingAuthenticator.</p>
     */
    public LocalCachingAuthenticator() {}

    /**
     * <p>Constructor for LocalCachingAuthenticator.</p>
     *
     * @param delegate a {@link Authenticator} object
     * @param store a {@link Store} object
     */
    public LocalCachingAuthenticator(final Authenticator delegate, final Store<Credentials, UserProfile> store) {
        this.delegate = delegate;
        this.store = store;
    }

    /**
     * <p>Constructor for LocalCachingAuthenticator.</p>
     *
     * @param delegate a {@link Authenticator} object
     * @param cacheSize a int
     * @param timeout a int
     * @param timeUnit a {@link TimeUnit} object
     */
    public LocalCachingAuthenticator(final Authenticator delegate, final int cacheSize,
                                     final int timeout, final TimeUnit timeUnit) {
        this.delegate = delegate;
        this.cacheSize = cacheSize;
        this.timeout = timeout;
        this.timeUnit = timeUnit;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Credentials> validate(final CallContext ctx, final Credentials credentials) {
        init();

        val optProfile = this.store.get(credentials);
        if (optProfile.isPresent()) {
            credentials.setUserProfile(ProfileHelper.copy(optProfile.get()));
            LOGGER.debug("Found cached credential. Using cached profile {}...", optProfile.get());
            return Optional.of(credentials);
        }

        LOGGER.debug("No cached credentials found. Delegating authentication to {}...", delegate);
        val result = delegate.validate(ctx, credentials);
        // A profile alone cannot reconstruct replacement credentials or the DPoP binding of a token on a subsequent cache hit.
        result.filter(validated -> validated == credentials && !isDPoPBound(validated))
            .map(Credentials::getUserProfile)
            .ifPresent(profile -> {
                LOGGER.debug("Caching credential. Using profile {}...", profile);
                // each request changes its profile (client name, roles...): it only works on a copy of the cached one
                store.set(credentials, ProfileHelper.copy(profile));
            });
        return result;
    }

    private static boolean isDPoPBound(final Credentials credentials) {
        return credentials instanceof TokenCredentials token && Boolean.TRUE.equals(token.getDpopBound());
    }

    /** {@inheritDoc} */
    @Override
    protected void internalInit(final boolean forceReinit) {
        if (this.store == null) {
            this.store = new GuavaStore<>(cacheSize, timeout, timeUnit);
        }

        if (delegate instanceof InitializableObject initializableObject) {
            initializableObject.init(forceReinit);
        }
    }

    /**
     * <p>removeFromCache.</p>
     *
     * @param credentials a {@link Credentials} object
     */
    public void removeFromCache(final Credentials credentials) {
        storeForCacheOperations().remove(credentials);
    }

    /**
     * <p>isCached.</p>
     *
     * @param credentials a {@link Credentials} object
     * @return a boolean
     */
    public boolean isCached(final Credentials credentials) {
        return storeForCacheOperations().get(credentials).isPresent();
    }

    private Store<Credentials, UserProfile> storeForCacheOperations() {
        if (store == null) {
            init();
        }
        return store;
    }
}
