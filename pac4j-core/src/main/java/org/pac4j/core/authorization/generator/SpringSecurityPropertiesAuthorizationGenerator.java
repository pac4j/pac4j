package org.pac4j.core.authorization.generator;

import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.profile.UserProfile;

import java.util.*;

/**
 * Authorization generator based on a properties file in Spring security format:
 * username=password,grantedAuthority[,grantedAuthority][,enabled|disabled]
 *
 * @author Jerome Leleu
 * @since 1.8.1
 */
public class SpringSecurityPropertiesAuthorizationGenerator implements AuthorizationGenerator {

    /** Constant <code>DISABLED="disabled"</code> */
    public final static String DISABLED = "disabled";
    /** Constant <code>ENABLED="enabled"</code> */
    public final static String ENABLED = "enabled";

    private Map<String, List<String>> rolesByUsers = new HashMap<>();

    /**
     * <p>Constructor for SpringSecurityPropertiesAuthorizationGenerator.</p>
     *
     * @param properties a {@link Properties} object
     */
    public SpringSecurityPropertiesAuthorizationGenerator(final Properties properties) {
        val keys = properties.stringPropertyNames();
        for (val key : keys) {
            val value = properties.getProperty(key);
            if (StringUtils.isNotBlank(value)) {
                val parts = value.split(",");
                val nb = parts.length;
                if (nb > 1) {
                    val latest = parts[nb - 1].trim();
                    if (!DISABLED.equalsIgnoreCase(latest)) {
                        val end = ENABLED.equalsIgnoreCase(latest) ? nb - 1 : nb;
                        final List<String> roles = new ArrayList<>();
                        for (var i = 1; i < end; i++) {
                            roles.add(parts[i].trim());
                        }
                        rolesByUsers.put(key, roles);
                    }
                }
            }
        }
    }

    /** {@inheritDoc} */
    @Override
    public Optional<UserProfile> generate(final CallContext ctx, final UserProfile profile) {
        val id = profile.getId();
        val roles = rolesByUsers.get(id);
        if (roles != null && !roles.isEmpty()) {
            profile.addRoles(roles);
        }
        return Optional.of(profile);
    }
}
