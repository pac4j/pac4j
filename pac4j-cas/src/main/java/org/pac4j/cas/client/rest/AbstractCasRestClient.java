package org.pac4j.cas.client.rest;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import lombok.val;
import org.apereo.cas.client.validation.TicketValidationException;
import org.pac4j.cas.config.CasConfiguration;
import org.pac4j.cas.profile.CasProfile;
import org.pac4j.cas.profile.CasRestProfile;
import org.pac4j.cas.util.CasProtocolMessages;
import org.pac4j.core.client.DirectClient;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.profile.ProfileHelper;
import org.pac4j.core.util.HttpUtils;
import org.pac4j.core.util.Pac4jConstants;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import static org.pac4j.core.util.CommonHelper.assertNotBlank;

/**
 * This is {@link CasRestFormClient} able to communicate to
 * a CAS server via its REST api, to retrieve TGTs and STs
 * and to construct CAS principals.
 *
 * @author Misagh Moayyed
 * @since 1.8.0
 */
@Accessors(chain = true)
public abstract class AbstractCasRestClient extends DirectClient {

    @Getter
    @Setter
    protected CasConfiguration configuration;

    /**
     * <p>destroyTicketGrantingTicket.</p>
     *
     * @param profile a {@link CasRestProfile} object
     * @param context a {@link WebContext} object
     */
    public void destroyTicketGrantingTicket(final CasRestProfile profile, final WebContext context) {
        HttpURLConnection connection = null;
        try {
            val deleteURL = buildTicketGrantingTicketUrl(profile, context);
            connection = HttpUtils.openDeleteConnection(deleteURL);
            CasProtocolMessages.sent(CasProtocolMessages.CAS_SERVER, "DELETE " + deleteURL);
            val responseCode = connection.getResponseCode();
            CasProtocolMessages.received(CasProtocolMessages.CAS_SERVER, String.valueOf(responseCode));
            if (responseCode != HttpConstants.OK) {
                throw new TechnicalException("TGT delete request for `" + profile + "` failed: " +
                        HttpUtils.buildHttpErrorMessage(connection));
            }
        } catch (final IOException e) {
            throw new TechnicalException(e);
        } finally {
            HttpUtils.closeConnection(connection);
        }
    }

    /**
     * <p>requestServiceTicket.</p>
     *
     * @param serviceURL a {@link String} object
     * @param profile a {@link CasRestProfile} object
     * @param context a {@link WebContext} object
     * @return a {@link TokenCredentials} object
     */
    public TokenCredentials requestServiceTicket(final String serviceURL, final CasRestProfile profile, final WebContext context) {
        HttpURLConnection connection = null;
        try {
            val ticketURL = buildTicketGrantingTicketUrl(profile, context);

            connection = HttpUtils.openPostConnection(ticketURL);
            val payload = HttpUtils.encodeQueryParam("service", serviceURL);
            CasProtocolMessages.sent(CasProtocolMessages.CAS_SERVER, "POST " + ticketURL + " service=" + serviceURL);

            HttpUtils.postBody(connection, payload);

            val responseCode = connection.getResponseCode();
            if (responseCode == HttpConstants.OK) {
                try (var in = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                    val serviceTicket = in.readLine();
                    CasProtocolMessages.received(CasProtocolMessages.CAS_SERVER, responseCode + " " + serviceTicket);
                    assertNotBlank("serviceTicket", serviceTicket);
                    return new TokenCredentials(serviceTicket);
                }
            }
            CasProtocolMessages.received(CasProtocolMessages.CAS_SERVER, String.valueOf(responseCode));
            throw new TechnicalException("Service ticket request for `" + profile + "` failed: " +
                    HttpUtils.buildHttpErrorMessage(connection));
        } catch (final IOException e) {
            throw new TechnicalException(e);
        } finally {
            HttpUtils.closeConnection(connection);
        }
    }

    private URL buildTicketGrantingTicketUrl(final CasRestProfile profile, final WebContext context) throws MalformedURLException {
        val endpoint = new URL(configuration.computeFinalRestUrl(context));
        val path = endpoint.getPath();
        val separator = path.endsWith("/") ? Pac4jConstants.EMPTY_STRING : "/";
        return new URL(endpoint, path + separator + profile.getTicketGrantingTicketId());
    }

    /**
     * <p>validateServiceTicket.</p>
     *
     * @param serviceURL a {@link String} object
     * @param ticket a {@link TokenCredentials} object
     * @param context a {@link WebContext} object
     * @return a {@link CasProfile} object
     */
    public CasProfile validateServiceTicket(final String serviceURL, final TokenCredentials ticket, final WebContext context) {
        try {
            val assertion = configuration.retrieveTicketValidator(context).validate(ticket.getToken(), serviceURL);
            val principal = assertion.getPrincipal();
            val casProfile = new CasProfile();
            casProfile.setId(ProfileHelper.sanitizeIdentifier(principal.getName()));
            casProfile.addAttributes(principal.getAttributes());
            return casProfile;
        } catch (final TicketValidationException e) {
            throw new TechnicalException(e);
        }
    }
}
