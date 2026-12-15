package org.pac4j.http.credentials.authenticator;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.credentials.authenticator.LocalCachingAuthenticator;
import org.pac4j.core.store.ConcurrentMapStore;
import org.pac4j.http.credentials.X509Credentials;

import javax.security.auth.x500.X500Principal;
import java.security.cert.CertificateEncodingException;
import java.security.cert.X509Certificate;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Tests how certificate subjects and alternative names populate the X509 profile.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
final class X509AuthenticatorTests {

    @Test
    void readsTheFullCommonNameWhenItContainsAComma() throws Exception {
        val credentials = new X509Credentials(certificate("CN=Martin\\, Alice,OU=People"));
        new X509Authenticator().validate(null, credentials);
        assertEquals("Martin, Alice", credentials.getUserProfile().getId());
    }

    @Test
    void usesTheConfiguredExpressionOnTheFormattedSubject() throws Exception {
        val credentials = new X509Credentials(certificate("CN=Martin\\, Alice,OU=People"));
        val authenticator = new X509Authenticator();
        authenticator.setRegexpPattern("OU=(.*)");
        authenticator.validate(null, credentials);
        assertEquals("People", credentials.getUserProfile().getId());
    }

    @Test
    void readsDirectoryNamesFromSubjectAlternativeNames() throws Exception {
        val cert = certificate("CN=Alice");
        when(cert.getSubjectAlternativeNames()).thenReturn(List.of(List.of(4, "CN=Alice,OU=People")));
        val credentials = new X509Credentials(cert);
        new X509Authenticator().validate(null, credentials);
        assertEquals(List.of("CN=Alice,OU=People"), credentials.getUserProfile().getAttribute("x509-sanDirectory"));
    }

    @Test
    void findsAValidatedCertificateInTheCache() throws Exception {
        val cert = certificate("CN=Alice");
        val authenticator = new LocalCachingAuthenticator(new X509Authenticator(), new ConcurrentMapStore<>(1, TimeUnit.MINUTES));
        authenticator.validate(null, new X509Credentials(cert));
        assertTrue(authenticator.isCached(new X509Credentials(cert)));
    }

    private X509Certificate certificate(final String subject) throws CertificateEncodingException {
        val cert = mock(X509Certificate.class);
        when(cert.getSubjectX500Principal()).thenReturn(new X500Principal(subject));
        when(cert.getEncoded()).thenReturn(new byte[] {1, 2, 3});
        return cert;
    }
}
