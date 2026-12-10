package org.pac4j.saml.store;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.opensaml.core.xml.XMLObject;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.context.session.SessionStore;
import org.pac4j.saml.util.Configuration;

import java.util.LinkedHashMap;
import java.util.Optional;

/**
 * Stores SAML messages as XML strings in an HTTP session attribute.
 *
 * @author Vladimir Schäfer
 */
@Slf4j
@RequiredArgsConstructor
public class HttpSessionStore implements SAMLMessageStore {

    /**
     * The web context to store data.
     */
    private final WebContext context;

    private final SessionStore sessionStore;

    private static final String SAML_STORAGE_KEY = "_springSamlStorageKey";


    /**
     * {@inheritDoc}
     *
     * Stores a request message into the repository. RequestAbstractType must have an ID
     * set. Any previous message with the same ID will be overwritten.
     */
    @Override
    public void set(final String messageID, final XMLObject message) {
        LOGGER.debug("Storing message {} in session", messageID);
        val serialized = Configuration.serializeSamlObject(message).toString();
        synchronized (context) {
            val messages = getMessages();
            messages.put(messageID, serialized);
            updateSession(messages);
        }
    }

    /**
     * {@inheritDoc}
     *
     * Returns the previously stored message with the given ID, if present.
     * <p>
     * Message is stored in String format and must be unmarshalled into XMLObject. Call to this
     * method may thus be expensive.
     * <p>
     * Messages are automatically cleared upon successful reception, as we presume that there
     * are never multiple ongoing SAML exchanges for the same session. This saves memory used by
     * the session.
     */
    @Override
    public Optional<XMLObject> get(final String messageID) {
        final String message;
        synchronized (context) {
            val messages = getMessages();
            message = messages.get(messageID);
            if (message == null) {
                LOGGER.debug("Message {} not found in session", messageID);
                return Optional.empty();
            }
            LOGGER.debug("Message {} found in session, clearing", messageID);
            messages.clear();
            updateSession(messages);
        }
        return Configuration.deserializeSamlObject(message);
    }

    @SuppressWarnings("unchecked")
    private LinkedHashMap<String, String> getMessages() {
        return (LinkedHashMap<String, String>) sessionStore.get(context, SAML_STORAGE_KEY).orElseGet(LinkedHashMap::new);
    }

    /**
     * Updates session with the internalMessages key. Some application servers require session value to be updated
     * in order to replicate the session across nodes or persist it correctly.
     */
    private void updateSession(final LinkedHashMap<String, String> messages) {
        sessionStore.set(context, SAML_STORAGE_KEY, messages);
    }

    /** {@inheritDoc} */
    @Override
    public void remove(final String key) {
        synchronized (context) {
            val messages = getMessages();
            if (messages.remove(key) != null) {
                updateSession(messages);
            }
        }
    }
}
