package org.pac4j.core.authorization.authorizer;

import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.context.session.SessionStore;
import org.pac4j.core.profile.UserProfile;

import java.util.Arrays;
import java.util.Collection;

/**
 * This is {@link RequireAnyAttributeAuthorizer} which checks profile
 * attributes for the specified element, and optionally
 * may pattern-check the configured value. In practice, you may
 * use this authorizer to see if the profile contains attribute X
 * and optionally, whether X has a value that matches pattern Y.
 *
 * @author Misagh Moayyed
 * @since 1.9.2
 */
public class RequireAnyAttributeAuthorizer extends AbstractRequireAnyAuthorizer<String> {
    private final String valueToMatch;

    /**
     * <p>Constructor for RequireAnyAttributeAuthorizer.</p>
     */
    public RequireAnyAttributeAuthorizer() {
        this(".+");
    }

    /**
     * <p>Constructor for RequireAnyAttributeAuthorizer.</p>
     *
     * @param valueToMatch a {@link String} object
     */
    public RequireAnyAttributeAuthorizer(final String valueToMatch) {
        this.valueToMatch = valueToMatch;
    }

    /** {@inheritDoc} */
    @Override
    protected boolean check(final WebContext context, final SessionStore sessionStore, final UserProfile profile, final String element) {
        if (element == null || !profile.containsAttribute(element)) {
            return false;
        }

        if (StringUtils.isBlank(this.valueToMatch)) {
            return true;
        }

        val attributeValues = profile.getAttribute(element);
        if (attributeValues instanceof Collection<?> values) {
            return values.stream().anyMatch(this::matchesValue);
        }
        if (attributeValues instanceof String[] values) {
            return Arrays.stream(values).anyMatch(this::matchesValue);
        }
        return matchesValue(attributeValues);
    }

    private boolean matchesValue(final Object value) {
        return value != null && value.toString().matches(valueToMatch);
    }

    /**
     * <p>requireAnyAttribute.</p>
     *
     * @param valueToMatch a {@link String} object
     * @return a {@link RequireAnyAttributeAuthorizer} object
     */
    public static RequireAnyAttributeAuthorizer requireAnyAttribute(String valueToMatch) {
        return new RequireAnyAttributeAuthorizer(valueToMatch);
    }
}
