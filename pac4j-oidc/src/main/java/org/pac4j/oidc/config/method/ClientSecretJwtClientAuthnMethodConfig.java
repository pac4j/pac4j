package org.pac4j.oidc.config.method;

import com.nimbusds.jose.JWSAlgorithm;
import lombok.*;
import lombok.experimental.Accessors;

import java.net.URI;

/**
 * The configuration for the client authentication method: client_secret_jwt.
 *
 * @author Jerome LELEU
 * @since 6.4.0
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
@Accessors(chain = true)
public class ClientSecretJwtClientAuthnMethodConfig {

    /** The audience of the JWT. By default: the token endpoint of the provider, or its issuer with OpenID Federation. */
    private URI audience;

    private JWSAlgorithm jwsAlgorithm = JWSAlgorithm.HS256;
}
