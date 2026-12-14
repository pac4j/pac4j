package org.pac4j.test.context.session;

import lombok.val;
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

    // All views of a session share its original store and lock, but each has its own prefix.
    private final MockSessionStore owner;

    protected Map<String, Object> store;

    protected String id;

    public MockSessionStore() {
        this(new HashMap<>());
    }

    public MockSessionStore(final Map<String, Object> store) {
        this.owner = this;
        this.store = store;
        if (!store.isEmpty()) {
            id = UUID.randomUUID().toString();
        }
    }

    private MockSessionStore(final MockSessionStore owner) {
        this.owner = owner;
        this.store = owner.store;
    }

    @Override
    public Optional<String> getSessionId(final WebContext context, final boolean createSession) {
        synchronized (owner) {
            if (createSession) {
                owner.generateIdIfNecessary();
            }
            return Optional.ofNullable(owner.id);
        }
    }

    protected void generateIdIfNecessary() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
    }

    @Override
    public Optional get(final WebContext context, final String key) {
        synchronized (owner) {
            return Optional.ofNullable(store.get(computePrefixedKey(key)));
        }
    }

    @Override
    public void set(final WebContext context, final String key, final Object value) {
        val prefixedKey = computePrefixedKey(key);
        synchronized (owner) {
            if (value != null) {
                store.put(prefixedKey, value);
                owner.generateIdIfNecessary();
            } else if (store.containsKey(prefixedKey)) {
                store.remove(prefixedKey);
            }
        }
    }

    @Override
    public boolean destroySession(final WebContext context) {
        synchronized (owner) {
            store.clear();
            owner.id = null;
        }
        return true;
    }

    @Override
    public Optional<Object> getTrackableSession(final WebContext context) {
        synchronized (owner) {
            return owner.id == null ? Optional.empty() : Optional.of(new TrackedSession(owner, owner.id));
        }
    }

    @Override
    public Optional<SessionStore> buildFromTrackableSession(final WebContext context, final Object trackableSession) {
        if (trackableSession == null) {
            return Optional.empty();
        }
        if (trackableSession instanceof TrackedSession tracked) {
            val original = tracked.owner();
            synchronized (original) {
                if (!tracked.id().equals(original.id)) {
                    return Optional.empty();
                }
                return Optional.of(new MockSessionStore(original).setPrefix(getPrefix()));
            }
        }
        // Older versions exposed the attribute map as the trackable session.
        return Optional.of(new MockSessionStore((Map<String, Object>) trackableSession).setPrefix(getPrefix()));
    }

    @Override
    public boolean renewSession(final WebContext context) {
        synchronized (owner) {
            owner.id = null;
            owner.generateIdIfNecessary();
        }
        return true;
    }
}
