package org.pac4j.cas.config;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.util.Pac4jConstants;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests how {@link CasConfiguration} resolves login, prefix and REST URLs.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class CasConfigurationTests {

    @Test
    void acceptsAnExplicitRestUrlWithoutLoginOrPrefix() {
        val restUrl = "https://tickets.example/custom-endpoint";
        val configuration = new CasConfiguration().setRestUrl(restUrl);

        assertEquals(restUrl, configuration.computeFinalRestUrl(null));
    }

    @Test
    void preservesAnExplicitRestUrlWhenPrefixIsConfigured() {
        val restUrl = "https://tickets.example/custom-endpoint";
        val configuration = new CasConfiguration().setPrefixUrl("https://cas.example/cas").setRestUrl(restUrl);

        assertEquals("https://cas.example/cas/login", configuration.computeFinalLoginUrl(null));
        assertEquals(restUrl, configuration.computeFinalRestUrl(null));
    }

    @Test
    void restOnlyConfigurationReportsMissingLoginAndPrefixWhenRequested() {
        val configuration = new CasConfiguration().setRestUrl("https://tickets.example/custom-endpoint");

        assertAll(
            () -> assertThrows(TechnicalException.class, () -> configuration.computeFinalLoginUrl(null)),
            () -> assertThrows(TechnicalException.class, () -> configuration.computeFinalPrefixUrl(null))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {Pac4jConstants.EMPTY_STRING, "   "})
    void derivesUrlsFromLoginWhenPrefixIsBlank(final String blankPrefix) {
        val loginUrl = "https://cas.example/cas/login";
        val configuration = new CasConfiguration(loginUrl, blankPrefix);

        assertEquals("https://cas.example/cas/", configuration.computeFinalPrefixUrl(null));
        assertEquals("https://cas.example/cas/v1/tickets", configuration.computeFinalRestUrl(null));
        assertEquals(loginUrl, configuration.computeFinalLoginUrl(null));
    }

    @Test
    void derivedPrefixHasATrailingSlashForSiblingEndpoints() {
        val loginUrl = "https://cas.example/custom";
        val configuration = new CasConfiguration(loginUrl);

        assertEquals("https://cas.example/custom/", configuration.computeFinalPrefixUrl(null));
        assertEquals("https://cas.example/custom/v1/tickets", configuration.computeFinalRestUrl(null));
        assertEquals(loginUrl, configuration.computeFinalLoginUrl(null));
    }
}
