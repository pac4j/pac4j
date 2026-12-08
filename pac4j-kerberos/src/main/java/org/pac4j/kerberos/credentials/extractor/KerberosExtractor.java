package org.pac4j.kerberos.credentials.extractor;

import lombok.val;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.extractor.CredentialsExtractor;
import org.pac4j.core.credentials.extractor.HeaderExtractor;
import org.pac4j.kerberos.credentials.KerberosCredentials;

import java.util.Base64;
import java.util.Optional;

/**
 * To extract Kerberos headers.
 *
 * @author Garry Boyce
 * @since 2.1.0
 */
public class KerberosExtractor implements CredentialsExtractor {

    /** {@inheritDoc} */
    @Override
    public Optional<Credentials> extract(final CallContext ctx) {
        val token = extractAuthorizationToken(ctx);
        if (token.isEmpty()) {
            return Optional.empty();
        }
        final byte[] kerberosTicket;
        try {
            kerberosTicket = Base64.getDecoder().decode(token.get());
        } catch (final IllegalArgumentException e) {
            return Optional.empty();
        }

        return Optional.of(new KerberosCredentials(kerberosTicket));
    }

    private static Optional<String> extractAuthorizationToken(final CallContext ctx) {
        return HeaderExtractor.readHeader(ctx, HttpConstants.AUTHORIZATION_HEADER)
            .flatMap(value -> HeaderExtractor.tokenAfterScheme(value, HttpConstants.NEGOTIATE_SCHEME, HttpConstants.KERBEROS_SCHEME))
            .filter(token -> !token.isEmpty());
    }
}
