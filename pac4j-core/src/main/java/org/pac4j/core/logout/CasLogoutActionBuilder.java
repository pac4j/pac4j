package org.pac4j.core.logout;

import lombok.ToString;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.http.RedirectionAction;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.util.HttpActionHelper;

import java.util.Optional;

import static org.pac4j.core.util.CommonHelper.addParameter;
import static org.pac4j.core.util.CommonHelper.assertNotBlank;

/**
 * CAS logout action builder.
 *
 * @author Jerome Leleu
 * @since 2.0.0
 */
@ToString
@Slf4j
public class CasLogoutActionBuilder implements LogoutActionBuilder {

    private final String serverLogoutUrl;

    private final String postLogoutUrlParameter;

    /**
     * <p>Constructor for CasLogoutActionBuilder.</p>
     *
     * @param serverLogoutUrl a {@link String} object
     * @param postLogoutUrlParameter a {@link String} object
     */
    public CasLogoutActionBuilder(final String serverLogoutUrl, final String postLogoutUrlParameter) {
        if (StringUtils.isNotBlank(serverLogoutUrl)) {
            assertNotBlank("postLogoutUrlParameter", postLogoutUrlParameter);
        }
        this.serverLogoutUrl = serverLogoutUrl;
        this.postLogoutUrlParameter = postLogoutUrlParameter;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<RedirectionAction> getLogoutAction(final CallContext ctx, final UserProfile currentProfile, final String targetUrl) {
        if (StringUtils.isBlank(serverLogoutUrl)) {
            return Optional.empty();
        }

        var redirectUrl = serverLogoutUrl;
        if (StringUtils.isNotBlank(targetUrl)) {
            val baseUrl = StringUtils.substringBefore(serverLogoutUrl, '#');
            val fragment = serverLogoutUrl.substring(baseUrl.length());
            redirectUrl = addParameter(baseUrl, postLogoutUrlParameter, targetUrl) + fragment;
        }
        LOGGER.debug("redirectUrl: {}", redirectUrl);
        return Optional.of(HttpActionHelper.buildRedirectUrlAction(ctx.webContext(), redirectUrl));
    }
}
