package org.pac4j.core.profile.factory;

import lombok.val;
import org.pac4j.core.config.Config;
import org.pac4j.core.context.FrameworkParameters;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.context.session.SessionStore;
import org.pac4j.core.profile.ProfileManager;

import java.util.function.BiFunction;

/**
 * A {@link ProfileManager} factory based on the {@link WebContext}.
 *
 * @author Jerome LELEU
 * @since 4.0.0
 */
@FunctionalInterface
public interface ProfileManagerFactory extends BiFunction<WebContext, SessionStore, ProfileManager> {

    /** Constant <code>DEFAULT</code> */
    ProfileManagerFactory DEFAULT = ProfileManager::new;

    /**
     * Build a profile manager using the configured web context and session store factories.
     *
     * @param config the framework configuration
     * @param parameters the parameters for the current request
     * @return the profile manager for this request
     * @since 7.0.0
     */
    default ProfileManager build(final Config config, final FrameworkParameters parameters) {
        val context = config.getWebContextFactory().newContext(parameters);
        val sessionStore = config.getSessionStoreFactory().newSessionStore(parameters);
        val manager = apply(context, sessionStore);
        manager.setConfig(config);
        return manager;
    }
}
