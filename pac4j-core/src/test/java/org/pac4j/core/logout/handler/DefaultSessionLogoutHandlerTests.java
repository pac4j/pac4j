package org.pac4j.core.logout.handler;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.context.CallContext;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests {@link DefaultSessionLogoutHandler}.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public final class DefaultSessionLogoutHandlerTests {

    @Test
    public void shouldKeepCurrentRecordWhenReceivingLogoutForPreviousLogin() {
        val handler = new DefaultSessionLogoutHandler();
        val webContext = MockWebContext.create();
        val session = new MockSessionStore();
        val ctx = new CallContext(webContext, session);
        handler.recordSession(ctx, "current-login");
        val currentSessionId = session.getSessionId(webContext, false).orElseThrow();

        handler.destroySession(ctx, "previous-login");

        assertEquals(Optional.of("current-login"), handler.cleanRecord(currentSessionId));
    }
}
