package org.pac4j.jee.adapter;

import lombok.val;
import org.pac4j.core.adapter.DefaultFrameworkAdapter;
import org.pac4j.core.config.Config;
import org.pac4j.jee.context.JEEContextFactory;
import org.pac4j.jee.context.session.JEESessionStoreFactory;
import org.pac4j.jee.http.adapter.JEEHttpActionAdapter;

import javax.annotation.Priority;

/**
 * You should upgrade to the new <code>pac4j-jakartaee</code> module.
 *
 * The JavaEE framework adapter.
 *
 * @author Jerome LELEU
 * @since 5.6.0
 */
@Deprecated
public class JEEFrameworkAdapter extends DefaultFrameworkAdapter {

    /** {@inheritDoc} */
    @Override
    public int compareManagers(final Object obj1, final Object obj2) {
        if (obj1 != null && obj2 != null) {
            val order = Integer.compare(priority(obj1), priority(obj2));
            if (order != 0) {
                return order;
            }
        }
        return super.compareManagers(obj1, obj2);
    }

    private static int priority(final Object manager) {
        val annotation = manager.getClass().getAnnotation(Priority.class);
        return annotation != null ? annotation.value() : 100;
    }

    /** {@inheritDoc} */
    @Override
    public void applyDefaultSettingsIfUndefined(final Config config) {
        super.applyDefaultSettingsIfUndefined(config);

        config.setWebContextFactoryIfUndefined(JEEContextFactory.INSTANCE);
        config.setSessionStoreFactoryIfUndefined(JEESessionStoreFactory.INSTANCE);
        config.setHttpActionAdapterIfUndefined(JEEHttpActionAdapter.INSTANCE);
    }

    /** {@inheritDoc} */
    @Override
    public String toString() {
        return "JavaEE";
    }
}
