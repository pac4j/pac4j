package org.pac4j.core.util;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.pac4j.core.exception.TechnicalException;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Object that can be (re-)initialized.
 * To avoid deadlock during first initialization, do not wait for asynchronous tasks that call {@link #init()} on this instance.
 * A nested call to {@link #init()} may return before another thread finishes initializing the dependency, even without a cycle.
 *
 * @author Jerome Leleu
 * @since 1.4.0
 */
@Slf4j
@ToString
@Getter
@Accessors(chain = true)
public abstract class InitializableObject {

    private static final String UNKNOWN = "unknown";
    private static final ThreadLocal<Boolean> INITIALIZING_ON_THIS_THREAD = ThreadLocal.withInitial(() -> false);

    private final AtomicBoolean initialized = new AtomicBoolean(false);
    private volatile boolean initializing;

    /** Not limited by default (-1): otherwise, an identity provider down for the first attempts would block its client until a restart. */
    @Setter
    private volatile int maxAttempts = -1;

    private final AtomicInteger nbAttempts = new AtomicInteger(0);

    private volatile Long lastAttempt;

    @Setter
    private volatile long minTimeIntervalBetweenAttemptsInMilliseconds = 5000;

    /**
     * Initialize the object.
     *
     * @param caller the caller
     */
    public void init(final String caller) {
        init(caller, false);
    }

    /**
     * Initialize the object.
     */
    public void init() {
        init(false);
    }

    /**
     * Re-initialize the object.
     */
    public void reinit() {
        init(true);
    }

    /**
     * (Re)-initialize the object.
     *
     * @param forceReinit whether the object should be re-initialized
     */
    public void init(final boolean forceReinit) {
        init(UNKNOWN, forceReinit);
    }

    /**
     * (Re)-initialize the object.
     * A caller waits for another thread to finish the first initialization. If the caller is
     * itself initializing an object, it skips an initialization already in progress so cyclic
     * dependencies can complete.
     *
     * @param caller the caller
     * @param forceReinit whether the object should be re-initialized
     * @throws TechnicalException if the object is still uninitialized after a failed attempt and this call does not retry it
     */
    public void init(final String caller, final boolean forceReinit) {
        final boolean alreadyInitializing = initializing;
        if (alreadyInitializing) {
            // Nested calls must not wait on one another. A reloading object is already usable.
            if (isInitialized() || INITIALIZING_ON_THIS_THREAD.get()) {
                LOGGER.info("Initializing: {}, ignoring caller: {}", this.getClass().getSimpleName(), caller);
                return;
            }
        } else if (isInitialized() && !shouldInitialize(forceReinit)) {
            return;
        }

        synchronized (this) {
            // Acquiring this lock also lets a first caller wait for an initialization already in progress.
            if (!alreadyInitializing && shouldInitialize(forceReinit)) {
                initialize(forceReinit);
            } else if (!isInitialized() && nbAttempts.get() > 0) {
                val name = getClass().isAnonymousClass() ? getClass().getName() : getClass().getSimpleName();
                throw new TechnicalException(name + " initialization failed");
            }
        }
    }

    private void initialize(final boolean forceReinit) {
        LOGGER.debug("Initializing: {} (nb: {}, last: {})", this.getClass().getSimpleName(), nbAttempts, lastAttempt);
        final boolean outermost = !INITIALIZING_ON_THIS_THREAD.get();
        if (outermost) {
            INITIALIZING_ON_THIS_THREAD.set(true);
        }
        initializing = true;
        nbAttempts.incrementAndGet();
        lastAttempt = System.currentTimeMillis();
        try {
            beforeInternalInit(forceReinit);
            internalInit(forceReinit);
            afterInternalInit(forceReinit);
            initialized.set(true);
        } finally {
            initializing = false;
            if (outermost) {
                INITIALIZING_ON_THIS_THREAD.remove();
            }
        }
    }

    /**
     * <p>isInitialized.</p>
     *
     * @return a boolean
     */
    public final boolean isInitialized() {
        return initialized.get();
    }

    /**
     * <p>shouldInitialize.</p>
     *
     * @param forceReinit a boolean
     * @return a boolean
     */
    protected boolean shouldInitialize(final boolean forceReinit) {
        if (forceReinit) {
            return true;
        }

        final boolean notInitialized = !initialized.get();
        final boolean notTooManyAttempts = maxAttempts == -1 || nbAttempts.get() < maxAttempts;
        final boolean enoughTimeSinceLastAttempt = lastAttempt == null
            || (System.currentTimeMillis() - lastAttempt) > minTimeIntervalBetweenAttemptsInMilliseconds;

        return notInitialized && notTooManyAttempts && enoughTimeSinceLastAttempt;
    }

    /**
     * Internal initialization of the object.
     *
     * @param forceReinit a boolean
     */
    protected abstract void internalInit(final boolean forceReinit);

    /**
     * <p>beforeInternalInit.</p>
     *
     * @param forceReinit a boolean
     */
    protected void beforeInternalInit(final boolean forceReinit) {}

    /**
     * <p>afterInternalInit.</p>
     *
     * @param forceReinit a boolean
     */
    protected void afterInternalInit(final boolean forceReinit) {}

    /**
     * <p>Getter for the field <code>nbAttempts</code>.</p>
     *
     * @return a int
     */
    public int getNbAttempts() {
        return nbAttempts.get();
    }
}
