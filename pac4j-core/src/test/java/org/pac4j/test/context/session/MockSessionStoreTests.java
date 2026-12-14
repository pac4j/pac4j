package org.pac4j.test.context.session;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.test.context.MockWebContext;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Optional;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the lifecycle of the in-memory session used by the mock store.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class MockSessionStoreTests {

    private final MockWebContext context = MockWebContext.create();

    @Test
    void createsDistinctIdentifiersForSeparateSessions() {
        val identifiers = new HashSet<String>();
        for (int i = 0; i < 3; i++) {
            val store = new MockSessionStore();
            val id = store.getSessionId(context, true).orElseThrow();
            assertEquals(Optional.of(id), store.getSessionId(context, false));
            assertTrue(identifiers.add(id));
        }
    }

    @Test
    void renewsTheIdentifierAndPreservesAttributes() {
        val store = new MockSessionStore();
        store.set(context, "language", "fr");
        val oldId = store.getSessionId(context, false).orElseThrow();
        val previousSession = store.getTrackableSession(context).orElseThrow();

        assertTrue(store.renewSession(context));
        assertNotEquals(oldId, store.getSessionId(context, false).orElseThrow());
        assertEquals(Optional.of("fr"), store.get(context, "language"));
        assertTrue(store.buildFromTrackableSession(context, previousSession).isEmpty());
    }

    @Test
    void removesAttributesWithoutCreatingASession() {
        val attributes = new HashMap<String, Object>();
        val store = new MockSessionStore(attributes).setPrefix("app.");

        store.set(context, "language", null);
        assertTrue(store.getSessionId(context, false).isEmpty());
        assertTrue(store.getTrackableSession(context).isEmpty());
        store.set(context, "language", "fr");
        assertEquals("fr", attributes.get("app.language"));
        store.set(context, "language", null);
        assertFalse(attributes.containsKey("app.language"));
        assertTrue(store.getSessionId(context, false).isPresent());
    }

    @Test
    void rebuildsTheTrackedSessionWithItsIdentifierAndPrefixedAttributes() {
        val store = new MockSessionStore().setPrefix("app.");
        store.set(context, "language", "fr");
        val tracked = store.getTrackableSession(context).orElseThrow();
        val anotherStore = new MockSessionStore().setPrefix("app.");

        val rebuilt = anotherStore.buildFromTrackableSession(context, tracked).orElseThrow();
        assertEquals(store.getSessionId(context, false), rebuilt.getSessionId(context, false));
        assertEquals(Optional.of("fr"), rebuilt.get(context, "language"));
        assertTrue(rebuilt.destroySession(context));
        assertTrue(store.getSessionId(context, false).isEmpty());

        store.set(context, "language", "en");
        assertTrue(anotherStore.buildFromTrackableSession(context, tracked).isEmpty());
        assertEquals(Optional.of("en"), store.get(context, "language"));
    }

    @Test
    void tracksPreloadedAttributesWithoutAnInitialWrite() {
        val attributes = new HashMap<String, Object>();
        attributes.put("language", "fr");
        val store = new MockSessionStore(attributes);
        val tracked = store.getTrackableSession(context).orElseThrow();
        val rebuilt = store.buildFromTrackableSession(context, tracked).orElseThrow();
        assertTrue(store.getSessionId(context, false).isPresent());
        assertEquals(store.getSessionId(context, false), rebuilt.getSessionId(context, false));
        assertEquals(Optional.of("fr"), rebuilt.get(context, "language"));
    }

    @Test
    void rebuiltStoresShareTheSessionButHaveIndependentPrefixes() {
        val original = new MockSessionStore().setPrefix("app.");
        original.set(context, "language", "fr");
        val tracked = original.getTrackableSession(context).orElseThrow();
        val factory = new MockSessionStore().setPrefix("other.");
        val rebuilt = assertInstanceOf(MockSessionStore.class, factory.buildFromTrackableSession(context, tracked).orElseThrow());
        assertNotSame(original, rebuilt);
        assertEquals("other.", rebuilt.getPrefix());
        rebuilt.set(context, "language", "de");
        assertEquals(Optional.of("fr"), original.get(context, "language"));

        rebuilt.setPrefix("app.");
        rebuilt.set(context, "language", "en");
        assertEquals(Optional.of("en"), original.get(context, "language"));
        assertEquals("other.", factory.getPrefix());
        assertTrue(rebuilt.renewSession(context));
        assertEquals(original.getSessionId(context, false), rebuilt.getSessionId(context, false));
        assertTrue(original.buildFromTrackableSession(context, tracked).isEmpty());
    }

    @Test
    void keepsTheSessionTrackableDuringConcurrentRenewal() throws Exception {
        val store = new MockSessionStore();
        store.set(context, "language", "fr");
        val start = new CyclicBarrier(2);
        try (val executor = Executors.newSingleThreadExecutor()) {
            val writer = executor.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                for (int i = 0; i < 1_000; i++) {
                    store.renewSession(context);
                }
                return null;
            });
            start.await(10, TimeUnit.SECONDS);
            for (int i = 0; i < 1_000; i++) {
                val tracked = store.getTrackableSession(context).orElseThrow();
                // Renewal between the two calls may have invalidated this handle.
                store.buildFromTrackableSession(context, tracked).ifPresent(rebuilt ->
                    assertEquals(Optional.of("fr"), rebuilt.get(context, "language")));
            }
            writer.get(10, TimeUnit.SECONDS);
        }
    }

    @Test
    void acceptsLegacyAttributeMapsAndAnAbsentHandle() {
        val store = new MockSessionStore().setPrefix("app.");
        val attributes = new HashMap<String, Object>();
        attributes.put("app.language", "fr");

        assertTrue(store.buildFromTrackableSession(context, null).isEmpty());
        val rebuilt = store.buildFromTrackableSession(context, attributes).orElseThrow();
        assertEquals(Optional.of("fr"), rebuilt.get(context, "language"));
        assertTrue(rebuilt.getTrackableSession(context).isPresent());
        rebuilt.set(context, "language", "en");
        assertEquals("en", attributes.get("app.language"));
    }
}
