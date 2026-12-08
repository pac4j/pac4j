package org.pac4j.core.util;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.pac4j.core.util.Pac4jConstants.EMPTY_STRING;

/**
 * A warning logged once, whatever the number of times the situation is met.
 *
 * <p>Two kinds of warnings go through it. A configuration which deserves attention, built with the message
 * alone: an option weakening the security, a matcher whose definition is easy to get wrong, a profile
 * returned although the authentication failed. And a change coming in a later version, built with that
 * version and optionally a pointer to the mailing list, so that an application can be adapted before it
 * breaks.</p>
 *
 * <p>Declare it as a constant and call {@link #announce()} where the situation is met, so that the message
 * is written once rather than at every request.</p>
 *
 * @author Jerome LELEU
 * @since 6.4.3
 */
@Slf4j
@RequiredArgsConstructor
public final class Announcement {

    private final AtomicBoolean announced = new AtomicBoolean();

    private final String version;

    private final String message;

    private final boolean mailing;

    public Announcement(final String message) {
        this(null, message, false);
    }

    boolean isAnnounced() {
        return announced.get();
    }

    public Announcement announce() {
        if (announced.compareAndSet(false, true)) {
            var contact = " (\u2709 contact `pac4j-dev@googlegroups.com` for discussions)";
            if (!mailing) {
                contact = EMPTY_STRING;
            }
            var inversion = EMPTY_STRING;
            if (version != null) {
                inversion = "In version " + version + ", ";
            }
            LOGGER.warn("\u26A0 {}{}{}", inversion, message, contact);
        }
        return this;
    }
}
