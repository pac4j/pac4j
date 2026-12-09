package org.pac4j.oauth.redirect;

import com.github.scribejava.core.exceptions.OAuthException;
import com.github.scribejava.core.oauth.AuthorizationUrlBuilder;
import com.github.scribejava.core.oauth.OAuth20Service;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.pac4j.core.client.IndirectClient;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.exception.http.RedirectionAction;
import org.pac4j.core.redirect.RedirectionActionBuilder;
import org.pac4j.core.util.Announcement;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.core.util.HttpActionHelper;
import org.pac4j.oauth.config.OAuth20Configuration;
import org.pac4j.oauth.util.OAuthProtocolMessages;

import java.util.LinkedHashMap;
import java.util.Optional;

/**
 * OAuth 2.0 redirection action builder.
 *
 * @author Jerome Leleu
 * @since 2.0.0
 */
@Slf4j
public class OAuth20RedirectionActionBuilder implements RedirectionActionBuilder {
    private static final Announcement ANNOUNCE_WITH_STATE_DISABLED = new Announcement(
        "The 'withState' property is disabled by default: you should enable it to protect the client against login CSRF "
            + "(session swapping) attacks, unless your OAuth2 provider does not support the 'state' parameter.");

    protected OAuth20Configuration configuration;

    protected IndirectClient client;

    /**
     * <p>Constructor for OAuth20RedirectionActionBuilder.</p>
     *
     * @param configuration a {@link OAuth20Configuration} object
     * @param client a {@link IndirectClient} object
     */
    public OAuth20RedirectionActionBuilder(final OAuth20Configuration configuration, final IndirectClient client) {
        CommonHelper.assertNotNull("client", client);
        CommonHelper.assertNotNull("configuration", configuration);
        this.configuration = configuration;
        this.client = client;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<RedirectionAction> getRedirectionAction(final CallContext ctx) {
        val webContext = ctx.webContext();

        try {

            final String state;
            val withState = configuration.isWithState();
            if (withState) {
                state = this.configuration.getStateGenerator().generateValue(ctx);
            } else {
                ANNOUNCE_WITH_STATE_DISABLED.announce();
                state = null;
            }
            val service = (OAuth20Service) this.configuration.buildService(ctx, client);
            val params = configuration.getCustomParams();
            val authorizationUrl = new AuthorizationUrlBuilder(service)
                .state(state).additionalParams(params == null ? null : new LinkedHashMap<>(params)).build();
            val action = HttpActionHelper.buildRedirectUrlAction(webContext, authorizationUrl);
            if (withState) {
                LOGGER.trace("save sessionState: {}", state);
                ctx.sessionStore().set(webContext, client.getStateSessionAttributeName(), state);
            }
            OAuthProtocolMessages.sentToBrowser("authorization URL: " + authorizationUrl);
            return Optional.of(action);

        } catch (final OAuthException e) {
            throw new TechnicalException(e);
        }
    }
}
