package org.pac4j.core.util;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.UnsynchronizedAppenderBase;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.test.util.TestsConstants;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link Announcement}.
 *
 * @author Jerome LELEU
 * @since 6.4.3
 */
public class AnnouncementTests implements TestsConstants {

    @Test
    public void test() {
        val announcement = new Announcement("X", "msg", true);
        assertFalse(announcement.isAnnounced());
        announcement.announce();
        assertTrue(announcement.isAnnounced());
    }

    @Test
    public void testConcurrentCallsLogOnce() throws Exception {
        val announcement = new Announcement("Concurrent calls");
        val firstLog = new CompletableFuture<Void>();
        val release = new CompletableFuture<Void>();
        val count = new AtomicInteger();
        val appender = new UnsynchronizedAppenderBase<ILoggingEvent>() {
            @Override
            protected void append(final ILoggingEvent event) {
                if (count.incrementAndGet() == 1) {
                    firstLog.complete(null);
                    release.join();
                }
            }
        };
        val logger = (Logger) LoggerFactory.getLogger(Announcement.class);
        appender.start();
        logger.addAppender(appender);
        try {
            val first = CompletableFuture.runAsync(announcement::announce, Thread::startVirtualThread);
            firstLog.get(5, TimeUnit.SECONDS);
            CompletableFuture.runAsync(announcement::announce, Thread::startVirtualThread).get(5, TimeUnit.SECONDS);
            release.complete(null);
            first.get(5, TimeUnit.SECONDS);
            assertEquals(1, count.get());
        } finally {
            release.complete(null);
            logger.detachAppender(appender);
        }
    }
}
