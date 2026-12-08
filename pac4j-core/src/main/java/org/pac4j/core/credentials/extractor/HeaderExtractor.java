package org.pac4j.core.credentials.extractor;

import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.exception.CredentialsException;
import org.pac4j.core.util.CommonHelper;

import java.util.Locale;
import java.util.Optional;

/**
 * To extract header value.
 *
 * @author Jerome Leleu
 * @since 1.8.0
 */
public class HeaderExtractor implements CredentialsExtractor {

    private static final String[] AUTHENTICATION_PREFIXES = {HttpConstants.BASIC_HEADER_PREFIX,
        HttpConstants.BEARER_HEADER_PREFIX, HttpConstants.DIGEST_HEADER_PREFIX, HttpConstants.DPOP_HEADER_PREFIX,
        HttpConstants.NEGOTIATE_SCHEME + ' ', HttpConstants.KERBEROS_SCHEME + ' '};

    private String headerName;

    private String prefixHeader;

    private boolean trimValue;

    /**
     * <p>Getter for the field <code>headerName</code>.</p>
     *
     * @return a {@link String} object
     */
    public String getHeaderName() {
        return headerName;
    }

    /**
     * <p>Setter for the field <code>headerName</code>.</p>
     *
     * @param headerName a {@link String} object
     */
    public void setHeaderName(String headerName) {
        this.headerName = headerName;
    }

    /**
     * <p>Getter for the field <code>prefixHeader</code>.</p>
     *
     * @return a {@link String} object
     */
    public String getPrefixHeader() {
        return prefixHeader;
    }

    /**
     * <p>Setter for the field <code>prefixHeader</code>.</p>
     *
     * @param prefixHeader a {@link String} object
     */
    public void setPrefixHeader(String prefixHeader) {
        this.prefixHeader = prefixHeader;
    }

    /**
     * <p>isTrimValue.</p>
     *
     * @return a boolean
     */
    public boolean isTrimValue() {
        return trimValue;
    }

    /**
     * <p>Setter for the field <code>trimValue</code>.</p>
     *
     * @param trimValue a boolean
     */
    public void setTrimValue(boolean trimValue) {
        this.trimValue = trimValue;
    }

    /**
     * <p>Constructor for HeaderExtractor.</p>
     */
    public HeaderExtractor() {
        // empty constructor as needed to be instanciated by beanutils
    }

    /**
     * <p>Constructor for HeaderExtractor.</p>
     *
     * @param headerName a {@link String} object
     * @param prefixHeader a {@link String} object
     */
    public HeaderExtractor(final String headerName, final String prefixHeader) {
        this.headerName = headerName;
        this.prefixHeader = prefixHeader;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Credentials> extract(final CallContext ctx) {
        CommonHelper.assertNotBlank("headerName", this.headerName);
        CommonHelper.assertNotNull("prefixHeader", this.prefixHeader);

        return readHeader(ctx, headerName).map(value -> {
            val token = removePrefix(value);
            return new TokenCredentials(trimValue ? token.trim() : token);
        });
    }

    /**
     * Reads a request header, also checking its lowercase name for contexts with normalized keys.
     *
     * @param ctx the call context
     * @param headerName the header name
     * @return the header value, if present
     */
    public static Optional<String> readHeader(final CallContext ctx, final String headerName) {
        val webContext = ctx.webContext();
        return webContext.getRequestHeader(headerName)
            .or(() -> webContext.getRequestHeader(headerName.toLowerCase(Locale.ROOT)));
    }

    /**
     * Matches the authentication scheme and skips the spaces that separate it from the token.
     *
     * @param value the Authorization header value
     * @param schemes accepted scheme names, without a trailing space
     * @return the remaining text if a scheme matches, which may be an empty string
     */
    public static Optional<String> tokenAfterScheme(final String value, final String... schemes) {
        val separator = value.indexOf(' ');
        if (separator < 0) {
            return Optional.empty();
        }
        val actualScheme = value.substring(0, separator);
        if (StringUtils.isAsciiPrintable(actualScheme) && Strings.CI.equalsAny(actualScheme, schemes)) {
            return Optional.of(StringUtils.stripStart(value.substring(separator + 1), " "));
        }
        return Optional.empty();
    }

    private String removePrefix(final String value) {
        if (HttpConstants.AUTHORIZATION_HEADER.equalsIgnoreCase(headerName)
            && Strings.CI.equalsAny(prefixHeader, AUTHENTICATION_PREFIXES)) {
            val token = tokenAfterScheme(value, prefixHeader.trim());
            if (token.isPresent()) {
                return token.get();
            }
        }
        if (value.startsWith(prefixHeader)) {
            return value.substring(prefixHeader.length());
        }
        throw new CredentialsException("Wrong prefix for header: " + headerName);
    }
}
