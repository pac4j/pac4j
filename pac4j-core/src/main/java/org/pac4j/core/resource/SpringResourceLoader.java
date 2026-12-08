package org.pac4j.core.resource;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.pac4j.core.util.InitializableObject;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;

import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Caches a value loaded from a Spring resource. If a reload fails, callers can keep using
 * the previous value until the next check. Subclasses must follow the publication contract
 * of {@link #internalLoad()}.
 *
 * @author Jerome LELEU
 * @since 6.0.0
 */
@Slf4j
@RequiredArgsConstructor
public abstract class SpringResourceLoader<M> extends InitializableObject {
    private static final long NO_LAST_MODIFIED = -1;
    private static final long RETRY_DELAY_BEFORE_FIRST_LOAD = 2_000;
    private static final long RETRY_DELAY_AFTER_FIRST_LOAD = 60_000;

    private final Lock lock = new ReentrantLock();
    private volatile long lastCheckedResourceTimestamp = NO_LAST_MODIFIED;
    private volatile long lastLoadedResourceTimestamp = NO_LAST_MODIFIED;
    private volatile long lastTimeCheckedForChanges;

    protected final Resource resource;

    /** The last value successfully produced by {@link #internalLoad()}. */
    protected volatile M loaded;

    /** {@inheritDoc} */
    protected final void internalInit(final boolean forceReinit) {
        lock.lock();
        try {
            hasChanged();
            loadResource();
        } finally {
            lock.unlock();
        }
    }

    /**
     * Reloads the resource when a change is detected and the check interval has elapsed.
     * Concurrent callers can read the previous value while a reload is in progress.
     *
     * @return the last successfully loaded value, or null if no value is available yet
     */
    public final M load() {
        if (lock.tryLock()) {
            try {
                if (shouldCheckForChanges() && hasChanged()) {
                    try {
                        loadResource();
                    } catch (final RuntimeException e) {
                        if (loaded == null) {
                            throw e;
                        }
                        LOGGER.error("Failed to reload resource, serving last known value", e);
                    }
                }
            } finally {
                lock.unlock();
            }
        }
        return loaded;
    }

    private void loadResource() {
        val localTimestamp = lastCheckedResourceTimestamp;
        internalLoad();
        lastLoadedResourceTimestamp = localTimestamp;
    }

    /**
     * Checks the resource against the last successful load and restarts the check interval.
     *
     * @return whether the resource needs loading
     */
    public boolean hasChanged() {
        lastTimeCheckedForChanges = System.currentTimeMillis();
        if (resource == null) {
            return false;
        }
        if (resource instanceof ByteArrayResource) {
            return loaded == null;
        }
        try {
            lastCheckedResourceTimestamp = resource.lastModified();
        } catch (final Exception e) {
            lastCheckedResourceTimestamp = NO_LAST_MODIFIED;
        }
        val changed = loaded == null || lastLoadedResourceTimestamp != lastCheckedResourceTimestamp;
        LOGGER.debug("Loaded resource timestamp: {} / checked resource timestamp: {} -> hasChanged: {}",
            lastLoadedResourceTimestamp, lastCheckedResourceTimestamp, changed);
        return changed;
    }

    protected boolean shouldCheckForChanges() {
        val now = System.currentTimeMillis();
        val elapsed = now - lastTimeCheckedForChanges;
        var minimumDelay = RETRY_DELAY_AFTER_FIRST_LOAD;
        if (loaded == null) {
            minimumDelay = RETRY_DELAY_BEFORE_FIRST_LOAD;
        }
        val shouldCheck = elapsed >= minimumDelay;
        LOGGER.debug("elapsed: {} / checkInterval: {} -> shouldCheck: {}", elapsed, minimumDelay, shouldCheck);
        return shouldCheck;
    }

    /**
     * Reads the resource and prepares the replacement value. Implementations must complete all
     * work that can fail before assigning to {@link #loaded} or replacing any associated state.
     * Assign {@code loaded} last so concurrent readers can continue using the previous value
     * while the replacement is being prepared.
     */
    protected abstract void internalLoad();

    /**
     * @return the resource timestamp observed before the last successful load, or -1 if unavailable
     */
    public long getLastModified() {
        return lastLoadedResourceTimestamp;
    }
}
