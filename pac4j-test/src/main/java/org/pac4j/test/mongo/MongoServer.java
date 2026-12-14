package org.pac4j.test.mongo;

import de.flapdoodle.commons.reverse.TransitionWalker;
import de.flapdoodle.commons.reverse.transitions.Start;
import de.flapdoodle.embed.mongo.config.Net;
import de.flapdoodle.embed.mongo.distribution.Version;
import de.flapdoodle.embed.mongo.transitions.Mongod;
import de.flapdoodle.embed.mongo.transitions.RunningMongodProcess;
import org.pac4j.test.util.TestsConstants;

/**
 * Simulates a MongoDB server.
 *
 * @author Jerome Leleu
 * @since 1.8.0
 */
public final class MongoServer implements TestsConstants {

    private TransitionWalker.ReachedState<RunningMongodProcess> running;

    public synchronized void start(final int port) {
        if (running != null) {
            throw new IllegalStateException("MongoDB server already started");
        }
        this.running = Mongod.builder()
            .net(Start.to(Net.class).initializedWith(Net.of("localhost", port, false)))
            .build()
            .start(Version.Main.V6_0);
    }

    public synchronized void stop() {
        if (running != null) {
            try {
                running.close();
            } finally {
                running = null;
            }
        }
    }
}
