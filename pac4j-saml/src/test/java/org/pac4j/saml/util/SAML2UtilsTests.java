package org.pac4j.saml.util;

import lombok.val;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.URISyntaxException;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit test for class {@link SAML2Utils}.
 *
 * @author jkacer
 * @since 1.8.0
 */
public final class SAML2UtilsTests {

    @Test
    public void preservesOpaqueUris() {
        val uri = URI.create("urn:example:staff");
        assertTrue(SAML2Utils.urisEqualAfterPortNormalization(uri, uri));
        assertFalse(SAML2Utils.urisEqualAfterPortNormalization(uri, URI.create("urn:example:%73taff")));
    }

    @Test
    @SuppressWarnings("PMD.AvoidUsingHardCodedIP")
    public void normalizesDefaultPortsRegardlessOfSchemeCase() {
        assertTrue(SAML2Utils.urisEqualAfterPortNormalization(URI.create("HTTPS://[::1]:443/saml"), URI.create("https://[::1]/saml")));
    }

    @Test
    public void treatsEncodedUnreservedCharactersAsEquivalent() {
        val plain = URI.create("https://example.org/catalog/~team");
        assertTrue(SAML2Utils.urisEqualAfterPortNormalization(plain, URI.create("https://example.org/catalog/%7Eteam")));
        assertTrue(SAML2Utils.urisEqualAfterPortNormalization(URI.create("https://example.org:443/catalog/%7eteam"), plain));
        assertTrue(SAML2Utils.urisEqualAfterPortNormalization(
            URI.create("https://example.org/%41%2D%7a?label=%30%5f#part%2Eone"),
            URI.create("https://example.org/A-z?label=0_#part.one")));
    }

    @Test
    public void preservesEncodingInTheAuthority() {
        assertFalse(SAML2Utils.urisEqualAfterPortNormalization(
            URI.create("https://%65xample.org/catalog"), URI.create("https://example.org/catalog")));
    }

    @Test
    public void preservesEncodedSeparatorsAndPercentSigns() {
        val encoded = URI.create("https://example.org/%7Eteam?label=one%26two");
        assertFalse(SAML2Utils.urisEqualAfterPortNormalization(encoded, URI.create("https://example.org/~team?label=one&two")));
        assertFalse(SAML2Utils.urisEqualAfterPortNormalization(encoded, URI.create("https://example.org/%257Eteam?label=one%26two")));
    }

    @Test
    public void preservesEncodedComponentsWhenRemovingDefaultPort() {
        val explicit = URI.create("https://example.org:443/files/a%2Fb?label=one%26two#part%2Fone");
        assertTrue(SAML2Utils.urisEqualAfterPortNormalization(explicit,
            URI.create("https://example.org/files/a%2Fb?label=one%26two#part%2Fone")));
        assertFalse(SAML2Utils.urisEqualAfterPortNormalization(explicit,
            URI.create("https://example.org/files/a/b?label=one%26two#part%2Fone")));
    }

    @Test
    public void twoNullUrisMustEqual() {
        assertTrue(SAML2Utils.urisEqualAfterPortNormalization(null, null));
    }

    @Test
    public void nullUriAndNonNullUriMustNotEqual() throws URISyntaxException {
        val uri = new URI("http://somewhere/something");
        assertFalse(SAML2Utils.urisEqualAfterPortNormalization(uri, null));
        assertFalse(SAML2Utils.urisEqualAfterPortNormalization(null, uri));
    }

    @Test
    public void uriMustEqualItself() throws URISyntaxException {
        val uri = new URI("http://somewhere/something");
        assertTrue(SAML2Utils.urisEqualAfterPortNormalization(uri, uri));
    }

    @Test
    public void twoSameUrisMustEqual() throws URISyntaxException {
        val uri1 = new URI("http://somewhere/something");
        val uri2 = new URI("http://somewhere/something");
        assertTrue(SAML2Utils.urisEqualAfterPortNormalization(uri1, uri2));
        assertTrue(SAML2Utils.urisEqualAfterPortNormalization(uri2, uri1));
    }

    @Test
    public void twoDifferntUrisMustNotEqual() throws URISyntaxException {
        val uri1 = new URI("http://somewhere/something1");
        val uri2 = new URI("http://somewhere/something2");
        assertFalse(SAML2Utils.urisEqualAfterPortNormalization(uri1, uri2));
        assertFalse(SAML2Utils.urisEqualAfterPortNormalization(uri2, uri1));
    }

    @Test
    public void sameUrisWithImplicitAndExplicitHttpPortMustEqual() throws URISyntaxException {
        val uri1 = new URI("http://somewhere:80/something");
        val uri2 = new URI("http://somewhere/something");
        assertTrue(SAML2Utils.urisEqualAfterPortNormalization(uri1, uri2));
        assertTrue(SAML2Utils.urisEqualAfterPortNormalization(uri2, uri1));
    }

    @Test
    public void sameUrisWithImplicitAndExplicitHttpsPortMustEqual() throws URISyntaxException {
        val uri1 = new URI("https://somewhere:443/something");
        val uri2 = new URI("https://somewhere/something");
        assertTrue(SAML2Utils.urisEqualAfterPortNormalization(uri1, uri2));
        assertTrue(SAML2Utils.urisEqualAfterPortNormalization(uri2, uri1));
    }

    @Test
    public void differentUrisWithImplicitAndExplicitHttpPortMustNotEqual() throws URISyntaxException {
        val uri1 = new URI("http://somewhere:80/something1");
        val uri2 = new URI("http://somewhere/something2");
        assertFalse(SAML2Utils.urisEqualAfterPortNormalization(uri1, uri2));
        assertFalse(SAML2Utils.urisEqualAfterPortNormalization(uri2, uri1));
    }

    @Test
    public void differentUrisWithImplicitAndExplicitHttpsPortMustNotEqual() throws URISyntaxException {
        val uri1 = new URI("https://somewhere:443/something1");
        val uri2 = new URI("https://somewhere/something2");
        assertFalse(SAML2Utils.urisEqualAfterPortNormalization(uri1, uri2));
        assertFalse(SAML2Utils.urisEqualAfterPortNormalization(uri2, uri1));
    }
}
