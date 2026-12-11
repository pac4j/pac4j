package org.pac4j.test.context.session;

import org.pac4j.core.context.WebContext;
import org.pac4j.core.context.session.PrefixedSessionStore;
import org.pac4j.core.context.session.SessionStore;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Mock a session store in memory.
 *
 * @author Jerome Leleu
 * @since 1.9.0
 */
public class MockSessionStore extends PrefixedSessionStore {

    private record TrackedSession(MockSessionStore owner, String id) {}

    protected Map<String, Object> store;

    protected String id;

    public MockSessionStore() {
        this(new HashMap<>());
    }

    public MockSessionStore(final Map<String, Object> store) {
        this.store = store;
    }

    @Override
    public Optional<String> getSessionId(final WebContext context, final boolean createSession) {
        if (createSession) {
            generateIdIfNecessary();
        }
        return Optional.ofNullable(id);
    }

    protected void generateIdIfNecessary() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
    }

    @Override
    public Optional get(final WebContext context, final String key) {
        return Optional.ofNullable(store.get(computePrefixedKey(key)));
    }

    @Override
    public void set(final WebContext context, final String key, final Object value) {
        final String prefixedKey = computePrefixedKey(key);
        if (value == null) {
            if (store.containsKey(prefixedKey)) {
                store.remove(prefixedKey);
            }
        } else {
            store.put(prefixedKey, value);
            generateIdIfNecessary();
        }
    }

    @Override
    public boolean destroySession(final WebContext context) {
        store.clear();
        id = null;
        return true;
    }

    @Override
    public Optional<Object> getTrackableSession(final WebContext context) {
        return id == null ? Optional.empty() : Optional.of(new TrackedSession(this, id));
    }

    @Override
    public Optional<SessionStore> buildFromTrackableSession(final WebContext context, final Object trackableSession) {
        if (trackableSession == null) {
            return Optional.empty();
        }
        if (trackableSession instanceof TrackedSession tracked) {
            return tracked.id().equals(tracked.owner().id) ? Optional.of(tracked.owner()) : Optional.empty();
        }
        // Older versions exposed the attribute map as the trackable session.
        return Optional.of(new MockSessionStore((Map<String, Object>) trackableSession).setPrefix(getPrefix()));
    }

    @Override
    public boolean renewSession(final WebContext context) {
        id = null;
        generateIdIfNecessary();
        return true;
    }
}
