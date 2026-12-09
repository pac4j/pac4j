package org.pac4j.oidc.config.method;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.config.properties.JwksProperties;
import org.pac4j.core.util.JwkHelper;
import org.pac4j.oidc.config.OidcConfiguration;
import org.springframework.core.io.ByteArrayResource;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests key selection for the private_key_jwt client authentication method.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class PrivateKeyJwtClientAuthnMethodConfigTests {

    @Test
    void loadsRpJwksConfiguredAfterConstruction() {
        val config = new OidcConfiguration();
        val method = new PrivateKeyJwtClientAuthnMethodConfig(config);
        val rpJwks = signingKeys("first");
        config.setRpJwks(rpJwks);

        assertEquals("first", method.getKeyID());
        assertSame(rpJwks, method.getJwks());
    }

    @Test
    void reloadsCurrentRpJwksOnReinit() {
        val config = new OidcConfiguration().setRpJwks(signingKeys("first"));
        val method = new PrivateKeyJwtClientAuthnMethodConfig(config);
        assertEquals("first", method.getKeyID());

        val replacement = signingKeys("second");
        config.setRpJwks(replacement);
        assertEquals("first", method.getKeyID());
        method.reinit();
        assertEquals("second", method.getKeyID());
        assertSame(replacement, method.getJwks());
    }

    @Test
    void keepsExplicitJwksWhenRpJwksAreReplaced() {
        val explicit = signingKeys("explicit");
        val config = new OidcConfiguration().setRpJwks(explicit);
        val method = new PrivateKeyJwtClientAuthnMethodConfig(explicit);
        config.setPrivateKeyJwtClientAuthnMethodConfig(method);
        assertEquals("explicit", method.getKeyID());

        config.setRpJwks(signingKeys("replacement"));
        method.reinit();
        assertSame(explicit, method.getJwks());
        assertEquals("explicit", method.getKeyID());
    }

    private static JwksProperties signingKeys(final String kid) {
        val key = JwkHelper.generateKey(JWSAlgorithm.ES256, kid);
        val resource = new ByteArrayResource(new JWKSet(key).toString(false).getBytes(StandardCharsets.UTF_8));
        return new JwksProperties().setResource(resource);
    }
}
