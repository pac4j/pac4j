package org.pac4j.core.credentials;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.io.Serial;

/**
 * Custom credentials whose class does not define its own equality.
 *
 * @author Jerome LELEU
 * @since 7.0.0
 */
@Getter
@RequiredArgsConstructor
public final class BadgeCredentials extends Credentials {

    @Serial
    private static final long serialVersionUID = 2389140377524685170L;

    private final String badge;
}
