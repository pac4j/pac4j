package org.pac4j.saml.replay;

import lombok.val;
import net.shibboleth.shared.component.ComponentInitializationException;
import org.opensaml.storage.ReplayCache;
import org.opensaml.storage.impl.MemoryStorageService;
import org.opensaml.storage.impl.StorageServiceReplayCache;
import org.pac4j.saml.exceptions.SAMLException;

import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Default replay cache provider which stores the identifiers in memory. This
 * implementation will not work in a clustered environment and requires the same
 * instance is used for all SAML authentications.
 *
 * @author Jerome LELEU
 */
public class InMemoryReplayCacheProvider implements ReplayCacheProvider {
    private StorageServiceReplayCache cache;

    /**
     * <p>Constructor for InMemoryReplayCacheProvider.</p>
     */
    public InMemoryReplayCacheProvider() {
        try {
            val storageService = new ReplayStorageService();
            storageService.setId("pac4j-replay-storage");
            storageService.initialize();

            cache = new StorageServiceReplayCache();
            cache.setStorage(storageService);
            cache.initialize();
        } catch (final ComponentInitializationException e) {
            throw new SAMLException(e);
        }
    }

    /** {@inheritDoc} */
    @Override
    public ReplayCache get() {
        return cache;
    }

    private static final class ReplayStorageService extends MemoryStorageService {
        private static final int CLEANUP_INTERVAL = 1024;
        private final AtomicInteger insertions = new AtomicInteger();

        @Override
        public boolean create(final String context, final String key, final String value, final Long expiration) throws IOException {
            val created = super.create(context, key, value, expiration);
            // Reclaim expired records across all contexts without keeping a timer alive for each client.
            if (created && insertions.incrementAndGet() % CLEANUP_INTERVAL == 0) {
                Objects.requireNonNull(super.getCleanupTask()).run();
            }
            return created;
        }
    }
}
