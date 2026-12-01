package org.pac4j.oidc.federation.config;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.pac4j.core.config.properties.JwksProperties;

/**
 * A trust anchor.
 *
 * @author Jerome LELEU
 * @since 6.4.0
 */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Accessors(chain = true)
public class OidcTrustAnchorProperties {

    private String issuer;

    private JwksProperties jwks = new JwksProperties();
}
