package org.pac4j.core.adapter;

import org.pac4j.core.config.Config;
import org.pac4j.core.engine.DefaultCallbackLogic;
import org.pac4j.core.engine.DefaultLogoutLogic;
import org.pac4j.core.engine.DefaultSecurityLogic;
import org.pac4j.core.profile.factory.ProfileManagerFactory;
import org.pac4j.core.util.CommonHelper;

/**
 * Default framework adapter.
 *
 * @author Jerome LELEU
 * @since 5.6.0
 */
public class DefaultFrameworkAdapter extends FrameworkAdapter {

    /** Orders managers by descending simple class name, with nulls last. */
    @Override
    public int compareManagers(final Object obj1, final Object obj2) {
        if (obj1 == null) {
            return obj2 == null ? 0 : 1;
        }
        if (obj2 == null) {
            return -1;
        }
        return obj2.getClass().getSimpleName().compareTo(obj1.getClass().getSimpleName());
    }

    /** {@inheritDoc} */
    @Override
    public void applyDefaultSettingsIfUndefined(final Config config) {
        CommonHelper.assertNotNull("config", config);

        config.setSecurityLogicIfUndefined(DefaultSecurityLogic.INSTANCE);
        config.setCallbackLogicIfUndefined(DefaultCallbackLogic.INSTANCE);
        config.setLogoutLogicIfUndefined(DefaultLogoutLogic.INSTANCE);
        config.setProfileManagerFactoryIfUndefined(ProfileManagerFactory.DEFAULT);
    }

    /** {@inheritDoc} */
    @Override
    public String toString() {
        return "default";
    }
}
