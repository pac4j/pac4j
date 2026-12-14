package org.pac4j.test.context;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import lombok.val;
import org.pac4j.core.context.Cookie;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.util.Pac4jConstants;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.*;

import static org.pac4j.core.context.HttpConstants.*;

/**
 * This is a mocked web context to interact with request, response and session (for tests purpose).
 *
 * @author Jerome Leleu
 * @since 1.4.0
 */
@Accessors(chain = true)
public final class MockWebContext implements WebContext {

    protected final Map<String, String> parameters = new HashMap<>();

    protected final Map<String, String> headers = new HashMap<>();

    protected final Map<String, Object> attributes = new HashMap<>();

    protected String method = HTTP_METHOD.GET.name();

    @Getter
    @Setter
    @Accessors(chain = false)
    protected String serverName = "localhost";

    @Getter
    @Setter
    protected String scheme = SCHEME_HTTP;

    @Getter
    @Setter
    protected boolean secure = false;

    @Getter
    @Setter
    @Accessors(chain = false)
    protected int serverPort = DEFAULT_HTTP_PORT;

    @Setter
    protected String fullRequestURL = null;

    protected String ip = null;

    @Getter
    protected final Collection<Cookie> requestCookies = new LinkedHashSet<>();

    @Getter
    @Setter
    protected String path = Pac4jConstants.EMPTY_STRING;

    @Setter
    @Accessors(chain = false)
    protected String requestContent;

    @Getter
    protected String responseContent = Pac4jConstants.EMPTY_STRING;

    @Getter
    protected int responseStatus = -1;

    @Getter
    protected final Map<String, String> responseHeaders = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    @Getter
    protected final Collection<Cookie> responseCookies = new LinkedHashSet<>();

    @Setter
    protected String queryString = null;

    protected String encoding = null;

    protected MockWebContext() {
    }

    /**
     * Create a new instance.
     *
     * @return a new instance
     */
    public static MockWebContext create() {
        return new MockWebContext();
    }

    /**
     * Add request parameters for mock purpose.
     *
     * @param parameters parameters
     * @return this mock web context
     */
    public MockWebContext addRequestParameters(final Map<String, String> parameters) {
        this.parameters.putAll(parameters);
        return this;
    }

    /**
     * Add a request parameter for mock purpose.
     *
     * @param key parameter name
     * @param value parameter value
     * @return this mock web context
     */
    public MockWebContext addRequestParameter(final String key, final String value) {
        this.parameters.put(key, value);
        return this;
    }

    /**
     * Add a request header for mock purpose.
     *
     * @param key request name
     * @param value request value
     * @return this mock web context
     */
    public MockWebContext addRequestHeader(final String key, final String value) {
        this.headers.put(key, value);
        return this;
    }

    /**
     * Set the request method for mock purpose.
     *
     * @param method request method
     * @return this mock web context
     */
    public MockWebContext setRequestMethod(final String method) {
        this.method = method;
        return this;
    }

    @Override
    public Optional getRequestAttribute(final String name) {
        return Optional.ofNullable(this.attributes.get(name));
    }

    @Override
    public void setRequestAttribute(final String name, final Object value) { this.attributes.put(name, value); }

    @Override
    public Optional<String> getRequestParameter(final String name) {
        return Optional.ofNullable(this.parameters.get(name));
    }

    public MockWebContext setRemoteAddress(final String ip) {
        this.ip = ip;
        return this;
    }

    @Override
    public Optional<String> getRequestHeader(final String name) {
        return Optional.ofNullable(this.headers.get(name));
    }

    @Override
    public String getRequestMethod() {
        return this.method;
    }

    @Override
    public String getRemoteAddr() { return this.ip; }

    @Override
    public Map<String, String[]> getRequestParameters() {
        final Map<String, String[]> map = new HashMap<>();
        for (val entry : this.parameters.entrySet()) {
            val value = entry.getValue();
            val values = new String[] {value};
            map.put(entry.getKey(), values);
        }
        return map;
    }

    @Override
    public String getFullRequestURL() {
        if (fullRequestURL != null) {
            return fullRequestURL;
        }
        val requestPath = path != null && path.startsWith("/") ? path : "/" + Objects.toString(path, Pac4jConstants.EMPTY_STRING);
        try {
            val host = serverName != null && serverName.contains(":") && !serverName.startsWith("[")
                ? "[" + serverName + "]" : serverName;
            val authority = serverPort == -1 ? host : host + ":" + serverPort;
            val origin = new URI(scheme, authority, null, null, null);
            // A leading dot keeps a path starting with // from being parsed as an authority.
            val encodedPath = new URI(null, null, "." + requestPath, null).toASCIIString().substring(1);
            val url = origin + encodedPath;
            return queryString == null ? url : url + '?' + queryString;
        } catch (final URISyntaxException e) {
            throw new IllegalArgumentException("Invalid mock request URL", e);
        }
    }

    @Override
    public void setResponseHeader(final String name, final String value) {
        this.responseHeaders.put(name, value);
    }

    @Override
    public Optional<String> getResponseHeader(final String name) {
        return Optional.ofNullable(this.responseHeaders.get(name));
    }

    @Override
    public void setResponseContentType(final String content) {
        setResponseHeader(CONTENT_TYPE_HEADER, content);
    }

    @Override
    public void addResponseCookie(Cookie cookie) {
        this.responseCookies.add(cookie);
    }

    @Override
    public String getRequestContent() {
        if (requestContent == null) {
            return WebContext.super.getRequestContent();
        } else {
            return requestContent;
        }
    }

    @Override
    public Optional<String> getQueryString() {
        return queryString == null && fullRequestURL != null ? WebContext.super.getQueryString() : Optional.ofNullable(queryString);
    }

    @Override
    public Optional<String> getCharacterEncoding() {
        return Optional.ofNullable(this.encoding);
    }

    public MockWebContext setCharacterEncoding(final String encoding) {
        this.encoding = encoding;
        return this;
    }
}
