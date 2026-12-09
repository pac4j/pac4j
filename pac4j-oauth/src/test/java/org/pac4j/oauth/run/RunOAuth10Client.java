package org.pac4j.oauth.run;

import com.github.scribejava.apis.TwitterApi;
import lombok.val;
import org.pac4j.core.client.IndirectClient;
import org.pac4j.oauth.client.OAuth10Client;
import org.pac4j.oauth.config.OAuth10Configuration;
import org.pac4j.oauth.profile.twitter.TwitterProfileDefinition;

/**
 * Run a manual test for the {@link OAuth10Client}.
 *
 * @author Jerome Leleu
 * @since 2.0.0
 */
public final class RunOAuth10Client extends RunTwitterClient {

    public static void main(String[] args) {
        new RunOAuth10Client().run();
    }

    @Override
    protected IndirectClient getClient() {
        val config = new OAuth10Configuration();
        config.setKey(System.getenv("TWITTER_API_KEY"));
        config.setSecret(System.getenv("TWITTER_API_SECRET"));
        config.setApi(TwitterApi.Authenticate.instance());
        config.setProfileDefinition(new TwitterProfileDefinition());
        config.setHasBeenCancelledFactory(ctx -> ctx.getRequestParameter("denied").isPresent());
        val client = new OAuth10Client();
        client.setCallbackUrl(PAC4J_BASE_URL);
        client.setConfiguration(config);
        return client;
    }
}
