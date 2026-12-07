package org.pac4j.cas.credentials.authenticator;

import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.cas.config.CasConfiguration;
import org.pac4j.cas.profile.CasRestProfile;
import org.pac4j.cas.util.CasProtocolMessages;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.UsernamePasswordCredentials;
import org.pac4j.core.credentials.authenticator.Authenticator;
import org.pac4j.core.exception.CredentialsException;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.core.util.HttpUtils;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.core.util.ProtocolMessages;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

import static org.pac4j.core.context.HttpConstants.APPLICATION_FORM_ENCODED_HEADER_VALUE;
import static org.pac4j.core.context.HttpConstants.CONTENT_TYPE_HEADER;

/**
 * This is a specific Authenticator to deal with the CAS REST API.
 *
 * @author Misagh Moayyed
 * @since 1.8.0
 */
public class CasRestAuthenticator implements Authenticator {

    protected CasConfiguration configuration;

    /**
     * <p>Constructor for CasRestAuthenticator.</p>
     *
     * @param configuration a {@link CasConfiguration} object
     */
    public CasRestAuthenticator(final CasConfiguration configuration) {
        CommonHelper.assertNotNull("configuration", configuration);
        this.configuration = configuration;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Credentials> validate(final CallContext ctx, final Credentials cred) {
        val credentials = (UsernamePasswordCredentials) cred;
        if (credentials == null || credentials.getPassword() == null || credentials.getUsername() == null) {
            throw new TechnicalException("Credentials are required");
        }
        val ticketGrantingTicketId = requestTicketGrantingTicket(credentials.getUsername(), credentials.getPassword(), ctx.webContext());
        credentials.setUserProfile(new CasRestProfile(ticketGrantingTicketId, credentials.getUsername()));
        return Optional.of(credentials);
    }

    private String requestTicketGrantingTicket(final String username, final String password, final WebContext context) {
        HttpURLConnection connection = null;
        try {
            val headers = new HashMap<String, String>();
            headers.put(CONTENT_TYPE_HEADER, APPLICATION_FORM_ENCODED_HEADER_VALUE);

            val restUrl = this.configuration.computeFinalRestUrl(context);
            connection = HttpUtils.openPostConnection(new URL(restUrl), headers);
            val payload = HttpUtils.encodeQueryParam(Pac4jConstants.USERNAME, username)
                    + "&" + HttpUtils.encodeQueryParam(Pac4jConstants.PASSWORD, password);
            CasProtocolMessages.sent(CasProtocolMessages.CAS_SERVER, "POST " + restUrl + " "
                + ProtocolMessages.formParameters(List.of(new String[] {Pac4jConstants.USERNAME, username},
                    new String[] {Pac4jConstants.PASSWORD, password}), Pac4jConstants.PASSWORD));

            HttpUtils.postBody(connection, payload);

            val locationHeader = connection.getHeaderField("location");
            val responseCode = connection.getResponseCode();
            CasProtocolMessages.received(CasProtocolMessages.CAS_SERVER, responseCode + " location: " + locationHeader);
            if (responseCode == HttpConstants.CREATED) {
                return extractTicketGrantingTicketId(locationHeader);
            }

            throw new CredentialsException("Ticket granting ticket request failed: " + locationHeader + " " + responseCode +
                HttpUtils.buildHttpErrorMessage(connection));
        } catch (final IOException e) {
            throw new TechnicalException(e);
        } finally {
            HttpUtils.closeConnection(connection);
        }
    }

    private static String extractTicketGrantingTicketId(final String location) {
        try {
            val path = location == null ? null : new URI(location).getRawPath();
            if (StringUtils.isEmpty(path) || path.endsWith("/")) {
                throw new CredentialsException("CAS returned no ticket identifier in the Location header");
            }
            return path.substring(path.lastIndexOf('/') + 1);
        } catch (final URISyntaxException e) {
            throw new CredentialsException("CAS returned an invalid Location header", e);
        }
    }
}
