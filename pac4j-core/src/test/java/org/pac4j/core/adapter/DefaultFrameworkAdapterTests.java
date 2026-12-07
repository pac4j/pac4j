package org.pac4j.core.adapter;

import lombok.val;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests the configuration manager ordering of {@link DefaultFrameworkAdapter}.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class DefaultFrameworkAdapterTests {

    @Test
    void sortsPresentManagersByDescendingNameBeforeNull() {
        record AlphaManager() { }
        record BetaManager() { }
        val alpha = new AlphaManager();
        val beta = new BetaManager();
        val managers = Arrays.<Object>asList(alpha, null, beta, null);
        val adapter = new DefaultFrameworkAdapter();

        managers.sort(adapter::compareManagers);

        assertEquals(Arrays.asList(beta, alpha, null, null), managers);
        assertEquals(0, adapter.compareManagers(null, null));
    }
}
