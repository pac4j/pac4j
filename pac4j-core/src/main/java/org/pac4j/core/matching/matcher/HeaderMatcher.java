package org.pac4j.core.matching.matcher;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import lombok.val;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.util.CommonHelper;

import java.util.regex.Pattern;

/**
 * Matching on a HTTP header.
 *
 * @author Jerome Leleu
 * @since 1.9.3
 */
@Getter
@Setter
@ToString
@Accessors(chain = true)
public class HeaderMatcher implements Matcher {

    private String headerName;

    private volatile String expectedValue;

    protected volatile Pattern pattern;

    /**
     * <p>Constructor for HeaderMatcher.</p>
     */
    public HeaderMatcher() {}

    /**
     * <p>Constructor for HeaderMatcher.</p>
     *
     * @param headerName a {@link String} object
     * @param expectedValue a {@link String} object
     */
    public HeaderMatcher(final String headerName, final String expectedValue) {
        setHeaderName(headerName);
        setExpectedValue(expectedValue);
    }

    /** {@inheritDoc} */
    @Override
    public boolean matches(final CallContext ctx) {
        CommonHelper.assertNotBlank("headerName", headerName);

        val headerValue = ctx.webContext().getRequestHeader(this.headerName);
        if (headerValue.isEmpty()) {
            return expectedValue == null;
        }
        val currentPattern = pattern;
        return currentPattern != null && currentPattern.matcher(headerValue.get()).matches();
    }

    /**
     * <p>Setter for the field <code>expectedValue</code>.</p>
     *
     * @param expectedValue a {@link String} object
     */
    public void setExpectedValue(final String expectedValue) {
        this.expectedValue = expectedValue;
        pattern = expectedValue == null ? null : Pattern.compile(expectedValue);
    }
}
