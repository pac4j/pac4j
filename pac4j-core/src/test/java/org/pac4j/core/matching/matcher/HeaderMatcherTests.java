package org.pac4j.core.matching.matcher;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.test.util.TestsHelper;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;
import org.pac4j.test.util.TestsConstants;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link HeaderMatcher}.
 *
 * @author Jerome Leleu
 * @since 1.9.3
 */
public final class HeaderMatcherTests implements TestsConstants {

    @Test
    public void testNullHeaderName() {
        val matcher = new HeaderMatcher();
        TestsHelper.expectException(() -> matcher.matches(new CallContext(MockWebContext.create(), new MockSessionStore())),
            TechnicalException.class, "headerName cannot be blank");
    }

    @Test
    public void testNullExpectedValueHeader() {
        Matcher matcher = new HeaderMatcher(NAME, null);
        val context = MockWebContext.create().addRequestHeader(NAME, VALUE);
        assertFalse(matcher.matches(new CallContext(context, new MockSessionStore())));
    }

    @Test
    public void testNullExpectedValueNull() {
        Matcher matcher = new HeaderMatcher(NAME, null);
        val context = MockWebContext.create();
        assertTrue(matcher.matches(new CallContext(context, new MockSessionStore())));
    }

    @Test
    public void testClearExpectedValue() {
        val matcher = new HeaderMatcher(NAME, VALUE);
        matcher.setExpectedValue(null);
        val context = MockWebContext.create().addRequestHeader(NAME, VALUE);
        assertFalse(matcher.matches(new CallContext(context, new MockSessionStore())));
    }

    @Test
    public void testClearExpectedValueWhileMatching() throws Exception {
        val matcher = new HeaderMatcher(NAME, VALUE);
        val ctx = new CallContext(MockWebContext.create().addRequestHeader(NAME, VALUE), new MockSessionStore());
        val start = new CountDownLatch(1);
        try (val executor = Executors.newSingleThreadExecutor()) {
            val writer = executor.submit(() -> {
                start.await();
                for (int i = 0; i < 10_000; i++) {
                    matcher.setExpectedValue(VALUE);
                    matcher.setExpectedValue(null);
                }
                return null;
            });
            start.countDown();
            for (int i = 0; i < 100_000; i++) {
                matcher.matches(ctx);
            }
            writer.get();
        }
        assertFalse(matcher.matches(ctx));
    }

    @Test
    public void testRegexExpectedRightValueHeader() {
        Matcher matcher = new HeaderMatcher(NAME, ".*A.*");
        val context = MockWebContext.create().addRequestHeader(NAME, "BAC");
        assertTrue(matcher.matches(new CallContext(context, new MockSessionStore())));
    }

    @Test
    public void testRegexExpectedBadValueHeader() {
        Matcher matcher = new HeaderMatcher(NAME, ".*A.*");
        val context = MockWebContext.create().addRequestHeader(NAME, "BOC");
        assertFalse(matcher.matches(new CallContext(context, new MockSessionStore())));
    }

    @Test
    public void testRegexExpectedNullHeader() {
        Matcher matcher = new HeaderMatcher(NAME, ".*A.*");
        val context = MockWebContext.create();
        assertFalse(matcher.matches(new CallContext(context, new MockSessionStore())));
    }
}
