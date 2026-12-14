package org.pac4j.jwt;

import lombok.val;
import org.pac4j.test.util.Executable;

import java.util.Date;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Runs JWT operations while another thread sets and clears the expiration time.
 *
 * @author Codex
 * @since 7.0.0
 */
public final class ExpirationTimeTestHelper {

    private ExpirationTimeTestHelper() {}

    public static void whileUpdatingExpiration(final Consumer<Date> setter, final Date expiration,
                                               final Executable read) throws Exception {
        val started = new CountDownLatch(1);
        val stop = new AtomicBoolean();
        try (val executor = Executors.newSingleThreadExecutor()) {
            val writer = executor.submit(() -> {
                started.countDown();
                while (!stop.get()) {
                    setter.accept(expiration);
                    setter.accept(null);
                }
            });
            try {
                started.await();
                for (int i = 0; i < 20_000; i++) {
                    read.execute();
                }
            } finally {
                stop.set(true);
                writer.get();
            }
        }
    }
}
