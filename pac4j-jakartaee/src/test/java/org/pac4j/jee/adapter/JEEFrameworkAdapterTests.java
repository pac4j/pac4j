package org.pac4j.jee.adapter;

import lombok.val;
import org.junit.jupiter.api.Test;

import jakarta.annotation.Priority;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests the configuration manager ordering of {@link JEEFrameworkAdapter}.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class JEEFrameworkAdapterTests {

    @Test
    void sortsByPriorityThenDescendingNameWithNullsLast() {
        @Priority(10) record EarlyManager() { }
        @Priority(100) record AlphaManager() { }
        record BetaManager() { }
        val early = new EarlyManager();
        val alpha = new AlphaManager();
        val beta = new BetaManager();
        val managers = Arrays.<Object>asList(alpha, null, beta, early, null);
        val adapter = new JEEFrameworkAdapter();

        managers.sort(adapter::compareManagers);

        assertEquals(Arrays.asList(early, beta, alpha, null, null), managers);
        assertEquals(0, adapter.compareManagers(null, null));
    }
}
