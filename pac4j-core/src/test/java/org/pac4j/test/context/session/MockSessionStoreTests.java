package org.pac4j.test.context.session;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.test.context.MockWebContext;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Optional;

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
    void acceptsLegacyAttributeMapsAndAnAbsentHandle() {
        val store = new MockSessionStore().setPrefix("app.");
        val attributes = new HashMap<String, Object>();
        attributes.put("app.language", "fr");

        assertTrue(store.buildFromTrackableSession(context, null).isEmpty());
        val rebuilt = store.buildFromTrackableSession(context, attributes).orElseThrow();
        assertEquals(Optional.of("fr"), rebuilt.get(context, "language"));
        rebuilt.set(context, "language", "en");
        assertEquals("en", attributes.get("app.language"));
    }
}
