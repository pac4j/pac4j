package org.pac4j.saml.util;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.pac4j.saml.config.SAML2Configuration;
import org.springframework.core.io.UrlResource;

import javax.net.ssl.HttpsURLConnection;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * This is {@link SAML2UrlResource}.
 *
 * @author Misagh Moayyed
 * @since 6.1.4
 */
@SuppressFBWarnings(value = "EQ_DOESNT_OVERRIDE_EQUALS",
    justification = "Inherit URL-based equality so comparison with a plain UrlResource is symmetric.")
public class SAML2UrlResource extends UrlResource {
    private final SAML2Configuration saml2Configuration;

    public SAML2UrlResource(final URL url, final SAML2Configuration saml2Configuration) {
        super(url);
        this.saml2Configuration = saml2Configuration;
    }

    @Override
    protected void customizeConnection(final HttpURLConnection connection) throws IOException {
        super.customizeConnection(connection);
        connection.setConnectTimeout(saml2Configuration.getIdentityProviderMetadataConnectTimeout());
        connection.setReadTimeout(saml2Configuration.getIdentityProviderMetadataReadTimeout());
        if (connection instanceof HttpsURLConnection httpsURLConnection) {
            if (saml2Configuration.getSslSocketFactory() != null) {
                httpsURLConnection.setSSLSocketFactory(saml2Configuration.getSslSocketFactory());
            }
            if (saml2Configuration.getHostnameVerifier() != null) {
                httpsURLConnection.setHostnameVerifier(saml2Configuration.getHostnameVerifier());
            }
        }
    }
}
