package org.pac4j.core.util;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.store.GuavaStore;
import org.pac4j.test.util.TestsHelper;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This class tests the {@link InitializableObject} class.
 *
 * @author Jerome Leleu
 * @since 1.4.0
 */
@Slf4j
public final class InitializableObjectTests {

    @Test
    public void testInitCalledOnlyOnce() {
        var io = new CustomInitializableObject(false);
        assertEquals(0, io.getCounter());
        assertEquals(0, io.getNbAttempts());
        assertNull(io.getLastAttempt());

        io.init();
        assertEquals(1, io.getCounter());
        assertEquals(1, io.getNbAttempts());
        assertNotNull(io.getLastAttempt());

        io.init();
        assertEquals(1, io.getCounter());
        assertEquals(1, io.getNbAttempts());
        assertNotNull(io.getLastAttempt());
    }

    @Test
    public void testInitCalledOnlyOnceDespiteFailuresButNotEnoughTimeBetweenRetries() {
        var io = new CustomInitializableObject(true);
        assertEquals(0, io.getCounter());
        assertEquals(0, io.getNbAttempts());
        assertNull(io.getLastAttempt());

        catchInit(io);
        assertEquals(1, io.getCounter());
        assertEquals(1, io.getNbAttempts());
        assertNotNull(io.getLastAttempt());

        catchInit(io);
        assertEquals(1, io.getCounter());
        assertEquals(1, io.getNbAttempts());
        assertNotNull(io.getLastAttempt());
    }

    private void catchInit(final InitializableObject initializableObject) {
        try {
            initializableObject.init();
        } catch (final TechnicalException e) {
            LOGGER.debug("Expected TechnicalException");
        }
    }

    @Test
    public void testInitCalledTwiceBecauseOfFailuresAndEnoughTimeBetweenRetries() {
        var io = new CustomInitializableObject(true);
        io.setMinTimeIntervalBetweenAttemptsInMilliseconds(200);
        assertEquals(0, io.getCounter());
        assertEquals(0, io.getNbAttempts());
        assertNull(io.getLastAttempt());

        catchInit(io);
        assertEquals(1, io.getCounter());
        assertEquals(1, io.getNbAttempts());
        assertNotNull(io.getLastAttempt());
        TestsHelper.wait(400);

        catchInit(io);
        assertEquals(2, io.getCounter());
        assertEquals(2, io.getNbAttempts());
        assertNotNull(io.getLastAttempt());
    }

    @Test
    public void testInitNotCalledBecauseOfMaxAttempts() {
        var io = new CustomInitializableObject(false);
        io.setMaxAttempts(0);
        assertEquals(0, io.getCounter());
        assertEquals(0, io.getNbAttempts());
        assertNull(io.getLastAttempt());

        catchInit(io);
        assertEquals(0, io.getCounter());
        assertEquals(0, io.getNbAttempts());
        assertNull(io.getLastAttempt());
    }

    @Test
    public void testReentrantInitCallIsIgnored() {
        var io = new ReentrantInitializableObject();
        io.setMinTimeIntervalBetweenAttemptsInMilliseconds(-1);
        assertEquals(0, io.getCounter());
        assertEquals(0, io.getNbAttempts());
        assertNull(io.getLastAttempt());

        io.init();
        assertEquals(1, io.getCounter());
        assertEquals(1, io.getNbAttempts());
        assertNotNull(io.getLastAttempt());
        assertTrue(io.isInitialized());
    }

    @Test
    public void testConcurrentFirstReadWaitsForInitializedStore() throws Exception {
        var initializing = new CompletableFuture<Void>();
        var proceed = new CompletableFuture<Void>();
        var store = new GuavaStore<String, String>(10, 1, TimeUnit.MINUTES) {
            @Override
            protected void beforeInternalInit(final boolean forceReinit) {
                initializing.complete(null);
                proceed.join();
            }
        };
        var first = CompletableFuture.runAsync(() -> store.init(), Thread.ofPlatform().daemon()::start);
        initializing.get(5, TimeUnit.SECONDS);
        var reading = new CompletableFuture<Void>();
        var second = CompletableFuture.supplyAsync(() -> {
            reading.complete(null);
            return store.get("missing");
        }, Thread.ofPlatform().daemon()::start);
        try {
            reading.get(5, TimeUnit.SECONDS);
            assertThrows(TimeoutException.class, () -> second.get(100, TimeUnit.MILLISECONDS));
        } finally {
            proceed.complete(null);
        }
        first.get(5, TimeUnit.SECONDS);
        assertTrue(second.get(5, TimeUnit.SECONDS).isEmpty());
        assertEquals(1, store.getNbAttempts());
    }

    @Test
    public void testConcurrentCyclicInitializationCompletes() throws Exception {
        class LinkedObject extends InitializableObject {
            private final CompletableFuture<Void> entered = new CompletableFuture<>();
            private LinkedObject peer;

            @Override
            protected void internalInit(final boolean forceReinit) {
                entered.complete(null);
                peer.entered.join();
                peer.init();
            }
        }
        var first = new LinkedObject();
        var second = new LinkedObject();
        first.peer = second;
        second.peer = first;
        CompletableFuture.allOf(
            CompletableFuture.runAsync(() -> first.init(), Thread.ofPlatform().daemon()::start),
            CompletableFuture.runAsync(() -> second.init(), Thread.ofPlatform().daemon()::start)
        ).get(5, TimeUnit.SECONDS);
        assertTrue(first.isInitialized());
        assertTrue(second.isInitialized());
    }

    private static final class CustomInitializableObject extends InitializableObject {

        private int counter;

        private boolean fails;

        public CustomInitializableObject(final boolean fails) {
            this.fails = fails;
        }

        @Override
        protected void internalInit(final boolean forceReinit) {
            this.counter++;
            if (fails) {
                throw new TechnicalException("Initialization fails");
            }
        }

        public int getCounter() {
            return this.counter;
        }
    }

    private static final class ReentrantInitializableObject extends InitializableObject {

        private int counter;

        @Override
        protected void internalInit(final boolean forceReinit) {
            this.counter++;
            init();
        }

        public int getCounter() {
            return this.counter;
        }
    }
}
