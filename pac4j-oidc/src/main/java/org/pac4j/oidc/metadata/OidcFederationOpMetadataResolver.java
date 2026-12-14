package org.pac4j.oidc.metadata;

import com.nimbusds.oauth2.sdk.auth.ClientAuthentication;
import com.nimbusds.openid.connect.sdk.op.OIDCProviderMetadata;
import lombok.Getter;
import lombok.NonNull;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.pac4j.core.util.InitializableObject;
import org.pac4j.oidc.config.OidcConfiguration;
import org.pac4j.oidc.credentials.clientauth.ClientAuthenticationBuilder;
import org.pac4j.oidc.credentials.clientauth.DefaultClientAuthenticationBuilder;
import org.pac4j.oidc.exceptions.OidcException;
import org.pac4j.oidc.metadata.chain.FederationChainResolver;
import org.pac4j.oidc.metadata.registration.FederationClientRegister;
import org.pac4j.oidc.profile.creator.TokenValidator;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Metadata resolver for federation (https://openid.net/specs/openid-federation-1_0.html).
 *
 * @author Jerome LELEU
 * @since 6.4.0
 */
@Slf4j
public class OidcFederationOpMetadataResolver extends InitializableObject implements IOidcOpMetadataResolver {

    private static final Executor FEDERATION_REFRESH_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        val thread = new Thread(r, "pac4j-oidc-federation-refresh");
        thread.setDaemon(true);
        return thread;
    });

    private record CachedValues(FederationChainResolver.ResolutionResult resolution, TokenValidator tokenValidator,
                                ClientAuthenticationBuilder tokenAuth, ClientAuthenticationBuilder parAuth) {}

    private volatile CachedValues cache;

    private final OidcConfiguration configuration;

    private final FederationChainResolver federationChainResolver = new FederationChainResolver();
    private final FederationClientRegister federationClientRegister = new FederationClientRegister();

    /** How far before expiration to start refreshing the cached chain. */
    @Getter
    @Setter
    @NonNull
    private volatile Duration refreshMargin = Duration.ofMinutes(2);

    private volatile boolean backgroundReloadInProgress;

    public OidcFederationOpMetadataResolver(final OidcConfiguration configuration) {
        this.configuration = configuration;
    }

    @Override
    protected void internalInit(final boolean forceReinit) {
        if (cache == null) {
            LOGGER.debug("Blocking load of the provider metadata via federation");
            reloadSynchronously();
        } else {
            startBackgroundReload();
        }
    }

    @Override
    protected boolean shouldInitialize(final boolean forceReinit) {
        val current = cache;
        if (current == null) {
            return true;
        }
        if (backgroundReloadInProgress) {
            return false;
        }
        val refreshAt = current.resolution().validUntil().minus(refreshMargin);
        if (!Instant.now().isBefore(refreshAt)) {
            return true;
        }
        return super.shouldInitialize(forceReinit);
    }

    protected synchronized void startBackgroundReload() {
        if (backgroundReloadInProgress) {
            return;
        }
        backgroundReloadInProgress = true;
        LOGGER.debug("Starting background refresh provider metadata via federation");
        CompletableFuture.runAsync(() -> {
            try {
                reloadSynchronously();
            } catch (final Exception e) {
                LOGGER.warn("Cannot refresh provider metadata via federation", e);
            } finally {
                backgroundReloadInProgress = false;
            }
        }, FEDERATION_REFRESH_EXECUTOR);
    }

    protected void reloadSynchronously() {
        val result = checkResultExpired(resolveMetadata());
        registerClient(result);
        val metadata = result.metadata();
        val tokenAuth = new DefaultClientAuthenticationBuilder(configuration, metadata,
            metadata.getTokenEndpointURI());
        tokenAuth.buildClientAuthentication();
        val parAuth = new DefaultClientAuthenticationBuilder(configuration, metadata,
            metadata.getPushedAuthorizationRequestEndpointURI());
        parAuth.buildClientAuthentication();
        val validator = createTokenValidator(metadata);

        // The chain may have expired during client registration or validator creation.
        checkResultExpired(result);
        cache = new CachedValues(result, validator, tokenAuth, parAuth);
    }

    protected FederationChainResolver.ResolutionResult resolveMetadata() {
        return federationChainResolver.resolve(configuration);
    }

    protected void registerClient(final FederationChainResolver.ResolutionResult result) {
        federationClientRegister.register(configuration, result.metadata(), result.federationJWKS());
    }

    protected TokenValidator createTokenValidator(final OIDCProviderMetadata metadata) {
        return new TokenValidator(configuration, metadata);
    }

    private FederationChainResolver.ResolutionResult checkResultExpired(final FederationChainResolver.ResolutionResult result) {
        if (result == null || !Instant.now().isBefore(result.validUntil())) {
            throw new OidcException("No valid OpenID Federation trust chain is available");
        }
        return result;
    }

    private CachedValues getInitializedCache() {
        if (cache == null) {
            // InitializableObject.init() returns immediately if another thread is initializing.
            synchronized (this) {
                if (cache == null) {
                    init();
                }
            }
        } else {
            init();
        }
        val current = cache;
        checkResultExpired(current == null ? null : current.resolution());
        return current;
    }

    public List<String> getTrustChain() {
        // Return null before initialization without triggering a load.
        val current = cache;
        return current == null ? null : checkResultExpired(current.resolution()).trustChain();
    }

    @Override
    public OIDCProviderMetadata load() {
        return getInitializedCache().resolution().metadata();
    }

    @Override
    public TokenValidator getTokenValidator() {
        return getInitializedCache().tokenValidator();
    }

    @Override
    public ClientAuthentication getClientAuthenticationTokenEndpoint() {
        return getInitializedCache().tokenAuth().getClientAuthentication();
    }

    @Override
    public ClientAuthentication getClientAuthenticationPAREndpoint() {
        return getInitializedCache().parAuth().getClientAuthentication();
    }
}
