package org.pac4j.oidc.client.azuread;

import java.text.ParseException;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.proc.BadJOSEException;
import com.nimbusds.jwt.JWT;
import com.nimbusds.jwt.proc.BadJWTException;
import com.nimbusds.oauth2.sdk.id.Issuer;
import com.nimbusds.openid.connect.sdk.Nonce;
import com.nimbusds.openid.connect.sdk.claims.IDTokenClaimsSet;
import com.nimbusds.openid.connect.sdk.validators.IDTokenValidator;

/**
 * Specialized ID token validator capable of handling the {tenantid} placeholder.
 *
 * @author Emond Papegaaij
 * @since 1.8.3
 */
public class AzureAdIdTokenValidator extends IDTokenValidator {
    private final IDTokenValidator base;
    private final String originalIssuer;

    /**
     * <p>Constructor for AzureAdIdTokenValidator.</p>
     *
     * @param base a {@link IDTokenValidator} object
     */
    public AzureAdIdTokenValidator(final IDTokenValidator base) {
        super(base.getExpectedJWTType(), base.getExpectedIssuer(), base.getClientID(),
            base.getJWSKeySelector(), base.getJWEKeySelector());
        this.base = base;
        this.originalIssuer = base.getExpectedIssuer().getValue();
    }

    /** {@inheritDoc} */
    @Override
    public int getMaxClockSkew() {
        return base.getMaxClockSkew();
    }

    /** {@inheritDoc} */
    @Override
    public void setMaxClockSkew(final int maxClockSkew) {
        base.setMaxClockSkew(maxClockSkew);
    }

    /** {@inheritDoc} */
    @Override
    public IDTokenClaimsSet validate(final JWT idToken, final Nonce expectedNonce) throws BadJOSEException, JOSEException {
        // this validator is shared by all requests: never store the tenant-specific validator in a field
        var validator = base;
        try {
            if (originalIssuer.contains("%7Btenantid%7D")) {
                var tid = idToken.getJWTClaimsSet().getClaim("tid");
                if (tid == null) {
                    throw new BadJWTException("ID token does not contain the 'tid' claim");
                }
                var issuer = new Issuer(originalIssuer.replace("%7Btenantid%7D", tid.toString()));
                validator = new IDTokenValidator(base.getExpectedJWTType(), issuer,
                    base.getClientID(), base.getJWSKeySelector(), base.getJWEKeySelector());
                validator.setMaxClockSkew(getMaxClockSkew());
            }
        } catch (ParseException e) {
            throw new BadJWTException(e.getMessage(), e);
        }
        return validator.validate(idToken, expectedNonce);
    }
}
