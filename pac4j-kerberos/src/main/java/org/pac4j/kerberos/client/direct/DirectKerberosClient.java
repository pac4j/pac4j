package org.pac4j.kerberos.client.direct;

import lombok.extern.slf4j.Slf4j;
import org.pac4j.core.client.DirectClient;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.authenticator.Authenticator;
import org.pac4j.core.profile.creator.ProfileCreator;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.kerberos.credentials.extractor.KerberosExtractor;

import java.util.Optional;

/**
 * <p>This class is the client to authenticate users directly based on Kerberos ticket.
 * (i.e. being a direct client it do not redirects to callback URLs).</p>
 *
 * @author Garry Boyce
 * @since 2.1.0
 */
@Slf4j
public class DirectKerberosClient extends DirectClient {

    /**
     * <p>Constructor for DirectKerberosClient.</p>
     */
    public DirectKerberosClient() {
    }

    /**
     * <p>Constructor for DirectKerberosClient.</p>
     *
     * @param authenticator a {@link Authenticator} object
     */
    public DirectKerberosClient(final Authenticator authenticator) {
        setAuthenticator(authenticator);
    }

    /**
     * <p>Constructor for DirectKerberosClient.</p>
     *
     * @param authenticator a {@link Authenticator} object
     * @param profileCreator a {@link ProfileCreator} object
     */
    public DirectKerberosClient(final Authenticator authenticator, final ProfileCreator profileCreator) {
        setAuthenticator(authenticator);
        setProfileCreator(profileCreator);
    }

    /** {@inheritDoc} */
    @Override
    protected void internalInit(final boolean forceReinit) {
        setCredentialsExtractorIfUndefined(new KerberosExtractor());
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Credentials> getCredentials(final CallContext ctx) {
        // Set the WWW-Authenticate: Negotiate header in case no credentials are found
        // to trigger the SPNEGO process by replying with 401 Unauthorized
        addNegotiateHeader(ctx);
        return super.getCredentials(ctx);
    }

    /** {@inheritDoc} */
    @Override
    protected void checkCredentials(final CallContext ctx, final Credentials credentials) {
        if (credentials != null) {
            super.checkCredentials(ctx, credentials);
        } else if (ctx.webContext().getResponseHeader(HttpConstants.AUTHENTICATE_HEADER).orElse(Pac4jConstants.EMPTY_STRING).isEmpty()) {
            addNegotiateHeader(ctx);
        }
    }

    private void addNegotiateHeader(final CallContext ctx) {
        LOGGER.debug("Adding authenticate negotiate header");
        ctx.webContext().setResponseHeader(HttpConstants.AUTHENTICATE_HEADER, HttpConstants.NEGOTIATE_SCHEME);
    }
}
