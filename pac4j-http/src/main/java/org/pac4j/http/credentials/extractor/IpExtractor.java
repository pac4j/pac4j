package org.pac4j.http.credentials.extractor;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import lombok.val;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.credentials.extractor.CredentialsExtractor;
import org.pac4j.core.util.Announcement;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.core.util.Pac4jConstants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * To extract a remote IP address.
 * Search for headers as defined in an array.
 * The first match will be returned as specified for {@code enhanced for} iteration over arrays.
 * Each configured header should contain a single client IP address. The entire value is passed to the authenticator.
 * Set {@link #setProxyIp(String)} to accept headers only from that proxy.
 *
 * @author Jerome Leleu
 * @author Guilherme I F L Weizenmann
 * @since 1.8.0
 */
@Getter
@Setter
@ToString
@Accessors(chain = true)
public class IpExtractor implements CredentialsExtractor {

    private static final Announcement ANNOUNCE_MULTIPLE_IPS = new Announcement(
        "IpExtractor expects a single client IP address and received a value containing a comma. "
            + "The authenticator receives the entire value. Configure your trusted proxy to overwrite the IP header "
            + "with a single client address.");

    private List<String> alternateIpHeaders = Collections.emptyList();

    @Getter
    private String proxyIp = Pac4jConstants.EMPTY_STRING;

    /**
     * <p>Constructor for IpExtractor.</p>
     */
    public IpExtractor() {}

    /**
     * <p>Constructor for IpExtractor.</p>
     *
     * @param alternateIpHeaders a {@link String} object
     */
    public IpExtractor(String... alternateIpHeaders) {
        this.alternateIpHeaders = Arrays.asList(alternateIpHeaders);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Credentials> extract(final CallContext ctx) {
        val webContext = ctx.webContext();
        final Optional<String> ip;
        if (alternateIpHeaders.isEmpty()) {
            ip = Optional.ofNullable(webContext.getRemoteAddr());
        } else {
            val requestSourceIp = webContext.getRemoteAddr();
            if (this.proxyIp.isEmpty()) {
                ip = ipFromHeaders(webContext);
            }
            // if using proxy, check if the ip proxy is correct
            else if (this.proxyIp.equals(requestSourceIp)) {
                ip = ipFromHeaders(webContext);
            } else {
                ip = Optional.empty();
            }
        }

        if (ip.isEmpty()) {
            return Optional.empty();
        }

        val address = ip.get();
        if (address.contains(",")) {
            ANNOUNCE_MULTIPLE_IPS.announce();
        }
        return Optional.of(new TokenCredentials(address));
    }

    private Optional<String> ipFromHeaders(WebContext context) {
        Optional<String> ip;
        for (var header : alternateIpHeaders) {
            ip = context.getRequestHeader(header);
            if (ip.isPresent() && !ip.get().isEmpty()) {
                return ip;
            }
        }
        return Optional.empty();
    }

    /**
     * <p>Setter for the field <code>proxyIp</code>.</p>
     *
     * @param proxyIp Set the IP to verify the proxy request source.
     *               Setting {@code null} or {@code ""} (empty string) disabled the proxy IP check.
     */
    public void setProxyIp(String proxyIp) {
        this.proxyIp = proxyIp == null ? Pac4jConstants.EMPTY_STRING : proxyIp;
    }

    /**
     * <p>Setter for the field <code>alternateIpHeaders</code>.</p>
     *
     * @param alternateIpHeaders Sets alternate headers to search for IP.
     *                           The first match will be returned as specified for {@code enhanced for} iteration over arrays.
     */
    public void setAlternateIpHeaders(final String... alternateIpHeaders) {
        CommonHelper.assertNotNull("alternateIpHeaders", alternateIpHeaders);
        this.alternateIpHeaders = Arrays.asList(alternateIpHeaders);
    }
}
