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
@ToString
@Accessors(chain = true)
public class ClientSecretJwtClientAuthnMethodConfig {

    /** @deprecated The JWT audience is always the provider issuer. */
    @Deprecated
    private URI audience;

    private JWSAlgorithm jwsAlgorithm = JWSAlgorithm.HS256;

    /**
     * @deprecated Use the no-argument constructor and {@code setJwsAlgorithm(...)}.
     * The provider issuer supplies the JWT audience.
     */
    @Deprecated
    public ClientSecretJwtClientAuthnMethodConfig(final URI audience, final JWSAlgorithm jwsAlgorithm) {
        this.audience = audience;
        this.jwsAlgorithm = jwsAlgorithm;
    }
}
