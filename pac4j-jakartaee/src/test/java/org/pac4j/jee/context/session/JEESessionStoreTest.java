package org.pac4j.jee.context.session;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.jee.context.JEEContext;
import org.slf4j.LoggerFactory;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

final class JEESessionStoreTest {

    @Test
    void rebuiltStoreFollowsRenewedSession() {
        val request = mock(HttpServletRequest.class);
        val context = new JEEContext(request, mock(HttpServletResponse.class));
        val session = mock(HttpSession.class);
        val trackedSession = mock(HttpSession.class);
        val replacement = mock(HttpSession.class);
        when(session.getId()).thenReturn("session-id");
        when(trackedSession.getId()).thenReturn("session-id");
        when(request.getSession(false)).thenReturn(session);
        when(request.getSession(true)).thenReturn(replacement);
        when(session.getAttributeNames()).thenReturn(Collections.enumeration(Collections.singleton("language")));
        when(session.getAttribute("language")).thenReturn("fr");
        val store = new JEESessionStore().buildFromTrackableSession(context, trackedSession).orElseThrow();

        assertTrue(store.renewSession(context));
        verify(replacement).setAttribute("language", "fr");
        assertSame(replacement, store.getTrackableSession(context).orElseThrow());
    }

    @Test
    void rebuiltStoreNeedsAnAssociatedRequestToRenew() {
        val request = mock(HttpServletRequest.class);
        val replacement = mock(HttpSession.class);
        when(request.getSession(true)).thenReturn(replacement);
        val context = new JEEContext(request, mock(HttpServletResponse.class));
        val session = mock(HttpSession.class);
        val store = new JEESessionStore().buildFromTrackableSession(context, session).orElseThrow();

        assertFalse(store.renewSession(context));
        verify(request, never()).getSession(true);
        assertSame(session, store.getTrackableSession(context).orElseThrow());
    }

    @Test
    void defaultStoreKeepsLookingUpTheRequestSessionAfterRenewal() {
        val request = mock(HttpServletRequest.class);
        val context = new JEEContext(request, mock(HttpServletResponse.class));
        val session = mock(HttpSession.class);
        when(request.getSession(true)).thenReturn(session);
        val store = JEESessionStoreFactory.INSTANCE.newSessionStore(null);

        assertTrue(store.renewSession(context));
        val nextRequest = new JEEContext(mock(HttpServletRequest.class), mock(HttpServletResponse.class));
        assertTrue(store.getTrackableSession(nextRequest).isEmpty());
    }

    @Test
    void destroyAlreadyInvalidatedTrackableSession() {
        val session = mock(HttpSession.class);
        val store = new JEESessionStore().buildFromTrackableSession(null, session).orElseThrow();
        doThrow(new IllegalStateException("Session already invalidated")).when(session).invalidate();

        assertTrue(store.destroySession(null));
    }

    @Test
    void masksOnlyThePrivateKeyOnWriteAndRead() {
        val key = "pac4jDPoPKey|ES256";
        val nonceKey = "pac4jDPoPNonce|https://op.example";
        val privateKey = "{\"kty\":\"EC\",\"d\":\"private-test-value\"}";
        val session = mock(HttpSession.class);
        val request = mock(HttpServletRequest.class);
        val context = new JEEContext(request, mock(HttpServletResponse.class));
        when(request.getSession(anyBoolean())).thenReturn(session);
        val store = new JEESessionStore();
        store.setPrefix("app.");
        when(session.getAttribute("app." + key)).thenReturn(privateKey);
        when(session.getAttribute("app." + nonceKey)).thenReturn("test-nonce");

        val logger = (Logger) LoggerFactory.getLogger(JEESessionStore.class);
        val previousLevel = logger.getLevel();
        val appender = new ListAppender<ILoggingEvent>();
        appender.start();
        logger.addAppender(appender);
        try {
            logger.setLevel(Level.DEBUG);
            store.set(context, key, privateKey);
            verify(session).setAttribute("app." + key, privateKey);
            assertEquals(privateKey, store.get(context, key).orElseThrow());
            store.set(context, nonceKey, "test-nonce");
            assertEquals("test-nonce", store.get(context, nonceKey).orElseThrow());

            val messages = appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
            assertTrue(messages.contains("createSession: false, session present: true"));
            assertTrue(messages.contains("Set key: app." + key + " for value: *****"));
            assertTrue(messages.contains("Get value: ***** for key: app." + key));
            assertTrue(messages.contains("Set key: app." + nonceKey + " for value: test-nonce"));
            assertTrue(messages.contains("Get value: test-nonce for key: app." + nonceKey));
            assertTrue(messages.stream().noneMatch(message -> message.contains("private-test-value")));
        } finally {
            logger.detachAppender(appender);
            logger.setLevel(previousLevel);
            appender.stop();
        }
    }
}
