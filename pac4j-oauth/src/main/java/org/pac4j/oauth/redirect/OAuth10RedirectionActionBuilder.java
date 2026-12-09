package org.pac4j.oauth.redirect;

import com.github.scribejava.core.exceptions.OAuthException;
import com.github.scribejava.core.model.OAuth1RequestToken;
import com.github.scribejava.core.oauth.OAuth10aService;
import lombok.val;
import org.pac4j.core.client.IndirectClient;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.HttpCommunicationException;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.exception.http.RedirectionAction;
import org.pac4j.core.redirect.RedirectionActionBuilder;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.core.util.HttpActionHelper;
import org.pac4j.oauth.config.OAuth10Configuration;
import org.pac4j.oauth.util.OAuthProtocolMessages;

import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

/**
 * OAuth 1.0 redirection action builder.
 *
 * @author Jerome Leleu
 * @since 2.0.0
 */
public class OAuth10RedirectionActionBuilder implements RedirectionActionBuilder {

    protected OAuth10Configuration configuration;

    protected IndirectClient client;

    /**
     * <p>Constructor for OAuth10RedirectionActionBuilder.</p>
     *
     * @param configuration a {@link OAuth10Configuration} object
     * @param client a {@link IndirectClient} object
     */
    public OAuth10RedirectionActionBuilder(final OAuth10Configuration configuration, final IndirectClient client) {
        CommonHelper.assertNotNull("client", client);
        CommonHelper.assertNotNull("configuration", configuration);
        this.configuration = configuration;
        this.client = client;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<RedirectionAction> getRedirectionAction(final CallContext ctx) {
        try {

            val webContext = ctx.webContext();

            val service = (OAuth10aService) this.configuration.buildService(ctx, client);
            final OAuth1RequestToken requestToken;
            try {
                requestToken = service.getRequestToken();
            } catch (final IOException | InterruptedException | ExecutionException e) {
                throw CommonHelper.withCauseAndRestoreInterrupt(
                    new HttpCommunicationException("Error getting token: " + e.getMessage()), e);
            }
            val authorizationUrl = service.getAuthorizationUrl(requestToken);
            val action = HttpActionHelper.buildRedirectUrlAction(webContext, authorizationUrl);
            ctx.sessionStore().set(webContext, configuration.getRequestTokenSessionAttributeName(client.getName()), requestToken);
            OAuthProtocolMessages.sentToBrowser("authorization URL: " + authorizationUrl);
            return Optional.of(action);

        } catch (final OAuthException e) {
            throw new TechnicalException(e);
        }
    }
}
