package org.pac4j.core.logout;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.http.WithLocationAction;
import org.pac4j.test.context.MockWebContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * Tests {@link CasLogoutActionBuilder}.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public final class CasLogoutActionBuilderTests {

    @Test
    public void shouldAppendServiceParameterBeforeFragment() {
        val builder = new CasLogoutActionBuilder("https://cas.example.org/logout?locale=fr#message", "service");
        val ctx = new CallContext(MockWebContext.create(), null);
        val action = builder.getLogoutAction(ctx, null, "https://app.example.org/home").orElseThrow();

        assertEquals("https://cas.example.org/logout?locale=fr&service=https%3A%2F%2Fapp.example.org%2Fhome#message",
            assertInstanceOf(WithLocationAction.class, action).getLocation());
    }
}
