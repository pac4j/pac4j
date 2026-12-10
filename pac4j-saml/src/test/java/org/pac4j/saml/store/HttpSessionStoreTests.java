package org.pac4j.saml.store;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.opensaml.saml.saml2.core.NameID;
import org.opensaml.saml.saml2.core.impl.NameIDBuilder;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests the SAML message store backed by HTTP session attributes.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public class HttpSessionStoreTests {

    private final MockWebContext context = MockWebContext.create();
    private final MockSessionStore session = new MockSessionStore();
    private final HttpSessionStoreFactory factory = new HttpSessionStoreFactory();

    @Test
    public void missingMessagesDoNotCreateASession() {
        val store = factory.getMessageStore(context, session);
        assertTrue(store.get("missing").isEmpty());
        assertTrue(session.getSessionId(context, false).isEmpty());
        store.remove("missing");
        assertTrue(session.getSessionId(context, false).isEmpty());
    }

    @Test
    public void removesOnlyTheRequestedMessage() {
        val store = factory.getMessageStore(context, session);
        val message = new NameIDBuilder().buildObject();
        message.setValue("first");
        store.set("one", message);
        message.setValue("second");
        store.set("two", message);
        store.set("three", message);

        factory.getMessageStore(context, session).remove("one");
        val reader = factory.getMessageStore(context, session);
        assertTrue(reader.get("one").isEmpty());
        assertEquals("second", ((NameID) reader.get("two").orElseThrow()).getValue());
        assertTrue(reader.get("two").isEmpty());
        assertTrue(reader.get("three").isEmpty());
    }

    @Test
    public void exchangesMessagesWhenTheSessionIdIsUnavailable() {
        val sessionWithoutId = spy(session);
        doReturn(Optional.empty()).when(sessionWithoutId).getSessionId(eq(context), anyBoolean());
        val store = factory.getMessageStore(context, sessionWithoutId);
        val message = new NameIDBuilder().buildObject();
        message.setValue("sample");
        store.set("one", message);
        assertEquals("sample", ((NameID) store.get("one").orElseThrow()).getValue());
    }
}
