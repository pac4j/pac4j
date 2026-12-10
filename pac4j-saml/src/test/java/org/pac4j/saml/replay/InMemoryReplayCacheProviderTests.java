package org.pac4j.saml.replay;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.opensaml.storage.impl.StorageServiceReplayCache;

import java.io.IOException;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests cleanup of expired records in the shared in-memory replay cache.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public class InMemoryReplayCacheProviderTests {

    @Test
    public void activityReclaimsExpiredRecordsInOtherContexts() throws IOException {
        val provider = new InMemoryReplayCacheProvider();
        val cache = assertInstanceOf(StorageServiceReplayCache.class, provider.get());
        val storage = cache.getStorage();
        val future = Instant.now().plusSeconds(3600);
        storage.create("previous", "expired", "x", Instant.EPOCH.toEpochMilli());
        assertTrue(cache.check("previous", "current", future));

        for (int i = 0; i < 1024; i++) {
            cache.check("active", "message-" + i, future);
        }

        // Unlike read(), delete() reports whether the record still occupies storage after expiry.
        assertFalse(storage.delete("previous", "expired"));
        assertTrue(storage.delete("previous", "current"));
    }
}
