package org.pac4j.core.util;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.store.GuavaStore;
import org.pac4j.test.util.TestsHelper;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This class tests the {@link InitializableObject} class.
 *
 * @author Jerome Leleu
 * @since 1.4.0
 */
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
        io.setMinTimeIntervalBetweenAttemptsInMilliseconds(Long.MAX_VALUE);
        assertEquals(0, io.getCounter());
        assertEquals(0, io.getNbAttempts());
        assertNull(io.getLastAttempt());

        assertThrows(TechnicalException.class, io::init);
        assertEquals(1, io.getCounter());
        assertEquals(1, io.getNbAttempts());
        assertNotNull(io.getLastAttempt());

        val failure = assertThrows(TechnicalException.class, io::init);
        assertEquals("CustomInitializableObject initialization failed", failure.getMessage());
        assertEquals(1, io.getCounter());
        assertEquals(1, io.getNbAttempts());
        assertNotNull(io.getLastAttempt());
    }

    @Test
    public void testSuccessfulRetryAfterFailure() {
        val io = new CustomInitializableObject(true);
        io.setMinTimeIntervalBetweenAttemptsInMilliseconds(-1);
        assertThrows(TechnicalException.class, io::init);
        assertFalse(io.isInitialized());

        io.fails = false;
        io.init();
        assertTrue(io.isInitialized());
        io.init();
        assertEquals(2, io.getNbAttempts());
    }

    @Test
    public void testNumberOfAttemptsIsNotLimitedByDefault() {
        val io = new CustomInitializableObject(true);
        io.setMinTimeIntervalBetweenAttemptsInMilliseconds(-1);
        for (var attempt = 1; attempt <= 10; attempt++) {
            assertThrows(TechnicalException.class, io::init);
            assertEquals(attempt, io.getNbAttempts());
        }

        io.fails = false;
        io.init();
        assertTrue(io.isInitialized());
    }

    @Test
    public void testFailedReinitKeepsPreviouslyInitializedObjectUsable() {
        val io = new CustomInitializableObject(false);
        io.init();
        io.fails = true;
        assertThrows(TechnicalException.class, io::reinit);

        io.init();
        assertTrue(io.isInitialized());
        assertEquals(2, io.getNbAttempts());
    }

    @Test
    public void testFailureReportedAfterMaxAttemptsUntilForcedRetry() {
        val io = new CustomInitializableObject(true);
        io.setMaxAttempts(1);
        io.setMinTimeIntervalBetweenAttemptsInMilliseconds(-1);
        assertThrows(TechnicalException.class, io::init);
        io.fails = false;
        assertThrows(TechnicalException.class, io::init);
        assertEquals(1, io.getNbAttempts());

        io.reinit();
        assertTrue(io.isInitialized());
        assertEquals(2, io.getNbAttempts());
    }

    @Test
    public void testInitCalledTwiceBecauseOfFailuresAndEnoughTimeBetweenRetries() {
        var io = new CustomInitializableObject(true);
        io.setMinTimeIntervalBetweenAttemptsInMilliseconds(200);
        assertEquals(0, io.getCounter());
        assertEquals(0, io.getNbAttempts());
        assertNull(io.getLastAttempt());

        assertThrows(TechnicalException.class, io::init);
        assertEquals(1, io.getCounter());
        assertEquals(1, io.getNbAttempts());
        assertNotNull(io.getLastAttempt());
        TestsHelper.wait(400);

        assertThrows(TechnicalException.class, io::init);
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

        io.init();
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

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void testConcurrentFirstReadWaitsForStoreInitialization(final boolean fails) throws Exception {
        var initializing = new CompletableFuture<Void>();
        var proceed = new CompletableFuture<Void>();
        var store = new GuavaStore<String, String>(10, 1, TimeUnit.MINUTES) {
            @Override
            protected void beforeInternalInit(final boolean forceReinit) {
                initializing.complete(null);
                proceed.join();
                if (fails) {
                    throw new IllegalStateException("Store initialization failed");
                }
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
        if (fails) {
            val firstFailure = assertThrows(ExecutionException.class, () -> first.get(5, TimeUnit.SECONDS));
            assertInstanceOf(IllegalStateException.class, firstFailure.getCause());
            val secondFailure = assertThrows(ExecutionException.class, () -> second.get(5, TimeUnit.SECONDS));
            assertInstanceOf(TechnicalException.class, secondFailure.getCause());
            assertFalse(store.isInitialized());
        } else {
            first.get(5, TimeUnit.SECONDS);
            assertTrue(second.get(5, TimeUnit.SECONDS).isEmpty());
        }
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
