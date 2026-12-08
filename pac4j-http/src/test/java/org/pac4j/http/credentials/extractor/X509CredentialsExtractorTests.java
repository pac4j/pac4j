package org.pac4j.http.credentials.extractor;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.context.CallContext;
import org.pac4j.http.credentials.X509Credentials;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import java.security.cert.X509Certificate;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Tests certificate request attributes used by Java EE and Jakarta EE.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
final class X509CredentialsExtractorTests {

    private static final String JAVA_EE_ATTRIBUTE = "javax.servlet.request.X509Certificate";

    @Test
    void extractsTheJavaEeCertificateByDefault() {
        val context = MockWebContext.create();
        val certificate = mock(X509Certificate.class);
        context.setRequestAttribute(JAVA_EE_ATTRIBUTE, new X509Certificate[] {certificate});
        val ctx = new CallContext(context, new MockSessionStore());

        val credentials = (X509Credentials) new X509CredentialsExtractor().extract(ctx).orElseThrow();
        assertSame(certificate, credentials.getCertificate());
    }

    @Test
    void prefersTheJakartaEeAttributeWhenBothArePresent() {
        val context = MockWebContext.create();
        val jakarta = mock(X509Certificate.class);
        context.setRequestAttribute(X509CredentialsExtractor.CERTIFICATE_REQUEST_ATTRIBUTE, new X509Certificate[] {jakarta});
        context.setRequestAttribute(JAVA_EE_ATTRIBUTE, new X509Certificate[] {mock(X509Certificate.class)});
        val ctx = new CallContext(context, new MockSessionStore());

        val credentials = (X509Credentials) new X509CredentialsExtractor().extract(ctx).orElseThrow();
        assertSame(jakarta, credentials.getCertificate());
    }

    @Test
    void looksUpOnlyTheExplicitlyConfiguredAttribute() {
        val context = MockWebContext.create();
        context.setRequestAttribute(JAVA_EE_ATTRIBUTE, new X509Certificate[] {mock(X509Certificate.class)});
        val ctx = new CallContext(context, new MockSessionStore());

        assertTrue(new X509CredentialsExtractor("application.certificate").extract(ctx).isEmpty());
        assertTrue(new X509CredentialsExtractor(X509CredentialsExtractor.CERTIFICATE_REQUEST_ATTRIBUTE).extract(ctx).isEmpty());
    }
}
