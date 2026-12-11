package org.pac4j.test.mongo;

import de.flapdoodle.commons.reverse.TransitionWalker.ReachedState;
import de.flapdoodle.embed.mongo.distribution.Version;
import de.flapdoodle.embed.mongo.transitions.ImmutableMongod;
import de.flapdoodle.embed.mongo.transitions.RunningMongodProcess;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/**
 * Tests ownership of the embedded MongoDB process across starts and stops.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class MongoServerTests {

    private final MongoServer server = new MongoServer();
    private final ReachedState<RunningMongodProcess> running = mock();

    private MockedConstruction<ImmutableMongod> mockProcessStarts() {
        return mockConstruction(ImmutableMongod.class,
            (mongod, context) -> when(mongod.start(Version.Main.V6_0)).thenReturn(running));
    }

    @Test
    void rejectsASecondStartUntilTheFirstProcessIsStopped() {
        try (val launches = mockProcessStarts()) {
            server.start(27017);
            assertThrows(IllegalStateException.class, () -> server.start(27018));
            server.stop();

            verify(running).close();
            server.start(27018);
            server.stop();
            assertEquals(2, launches.constructed().size());
        }
    }

    @Test
    void stopsTheProcessOnlyOnce() {
        try (val launches = mockProcessStarts()) {
            server.stop();
            server.start(27017);
            server.stop();
            server.stop();

            assertEquals(1, launches.constructed().size());
            verify(running).close();
        }
    }
}
