package org.pac4j.oauth.credentials.extractor;

import com.github.scribejava.core.model.OAuth1RequestToken;
import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.client.IndirectClient;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.context.session.SessionStore;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.oauth.config.OAuth10Configuration;
import org.pac4j.oauth.credentials.OAuth10Credentials;

import java.util.Optional;

/**
 * OAuth 1.0 credentials extractor.
 *
 * @author Jerome Leleu
 * @since 2.0.0
 */
public class OAuth10CredentialsExtractor extends OAuthCredentialsExtractor {

    /**
     * <p>Constructor for OAuth10CredentialsExtractor.</p>
     *
     * @param configuration a {@link OAuth10Configuration} object
     * @param client a {@link IndirectClient} object
     */
    public OAuth10CredentialsExtractor(final OAuth10Configuration configuration, final IndirectClient client) {
        super(configuration, client);
    }

    /** {@inheritDoc} */
    @Override
    protected Optional<Credentials> getOAuthCredentials(final WebContext context, final SessionStore sessionStore) {
        val tokenParameter = context.getRequestParameter(OAuth10Configuration.OAUTH_TOKEN).filter(StringUtils::isNotEmpty);
        val verifierParameter = context.getRequestParameter(OAuth10Configuration.OAUTH_VERIFIER).filter(StringUtils::isNotEmpty);
        if (tokenParameter.isPresent() && verifierParameter.isPresent()) {
            // get request token from session
            val tokenSession = (OAuth1RequestToken) sessionStore
                    .get(context, ((OAuth10Configuration) configuration)
                    .getRequestTokenSessionAttributeName(client.getName())).orElse(null);
            return Optional.of(new OAuth10Credentials(tokenSession, tokenParameter.get(), verifierParameter.get()));
        } else {
            logger.debug("No credential found");
            return Optional.empty();
        }
    }
}
