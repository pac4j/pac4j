package org.pac4j.openid4vp.config;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.openid4vp.dcql.DcqlQuery;
import org.pac4j.openid4vp.verifier.CredentialVerifier;
import org.pac4j.openid4vp.verifier.MdocVerifier;
import org.pac4j.openid4vp.verifier.SdJwtVcVerifier;
import org.pac4j.core.config.properties.JwksProperties;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.test.util.TestsHelper;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Tests the coherence checks of the configuration: what one field allows given another, refused at
 * initialization rather than discovered at the first request.
 *
 * @author Jerome LELEU
 * @since 6.6.0
 */
class ConfigurationCoherenceTests {

    @TempDir
    private Path directory;

    private OpenId4VpConfiguration valid() {
        val configuration = new OpenId4VpConfiguration();
        configuration.setClientId("did:example:123")
            .setClientIdPrefix(ClientIdPrefix.DECENTRALIZED_IDENTIFIER)
            .setDcqlQuery("{\"credentials\":[{\"id\":\"pid\",\"format\":\"dc+sd-jwt\",\"meta\":{\"vct_values\":[\"urn:eudi:pid:1\"]}}]}")
            .setJwks(new JwksProperties(directory.resolve("keys.jwks").toString()).setKid("key-1"));
        return configuration;
    }

    @Test
    void testADcApiResponseModeIsRefusedOnTheUrlBinding() {
        val configuration = valid().setResponseMode(ResponseMode.DC_API_JWT);

        TestsHelper.expectException(configuration::init, TechnicalException.class,
            "the dc_api.jwt response mode belongs to the digital credentials API: a wallet invoked by a URL posts its "
                + "answer, use direct_post.jwt");
    }

    @Test
    void testADirectPostResponseModeIsRefusedOnTheDcApiBinding() {
        val configuration = new OpenId4VpDcApiConfiguration();
        configuration.setClientId("did:example:123")
            .setClientIdPrefix(ClientIdPrefix.DECENTRALIZED_IDENTIFIER)
            .setDcqlQuery("{\"credentials\":[{\"id\":\"pid\",\"format\":\"dc+sd-jwt\",\"meta\":{\"vct_values\":[\"urn:eudi:pid:1\"]}}]}")
            .setJwks(new JwksProperties(directory.resolve("keys.jwks").toString()).setKid("key-1"))
            .setResponseMode(ResponseMode.DIRECT_POST_JWT);
        configuration.setExpectedOrigins(List.of("https://app.example.org"));

        TestsHelper.expectException(configuration::init, TechnicalException.class,
            "the response mode of a digital credentials API request must be dc_api or dc_api.jwt");
    }

    @Test
    void testSwitchingToUnsignedRequestsClearsTheSigningKey() {
        val configuration = valid();
        configuration.init();
        assertNotNull(configuration.getRequestObjectSigningKey());

        configuration.setClientIdPrefix(ClientIdPrefix.REDIRECT_URI);
        configuration.reinit();

        assertNull(configuration.getRequestObjectSigningKey());
    }

    @Test
    void testReplacingAVerifierAfterConfiguringAnImmutableMap() {
        val configuration = valid().setCredentialVerifiers(Map.of(CredentialFormat.SD_JWT_VC, new SdJwtVcVerifier()));
        val replacement = new SdJwtVcVerifier();
        configuration.addCredentialVerifier(replacement);
        configuration.init();

        assertSame(replacement, configuration.getCredentialVerifiers().get(CredentialFormat.SD_JWT_VC));
    }

    @Test
    void testAddingAVerifierDuringIterationOverAConcurrentMap() {
        val verifiers = new ConcurrentHashMap<CredentialFormat, CredentialVerifier>();
        val first = new SdJwtVcVerifier();
        verifiers.put(first.getFormat(), first);
        val configuration = valid().setCredentialVerifiers(verifiers);
        val iterator = configuration.getCredentialVerifiers().values().iterator();

        val second = new MdocVerifier();
        configuration.addCredentialVerifier(second);

        assertSame(first, iterator.next());
        assertSame(second, verifiers.get(second.getFormat()));
    }

    @Test
    void testEveryQueriedFormatNeedsAVerifier() {
        val configuration = valid();
        configuration.getCredentialVerifiers().remove(CredentialFormat.MSO_MDOC);
        // a mobile document is asked for, but its verifier was removed
        configuration.setDcqlQuery("{\"credentials\":[{\"id\":\"mdl\",\"format\":\"mso_mdoc\","
            + "\"meta\":{\"doctype_value\":\"org.iso.18013.5.1.mDL\"}}]}");

        TestsHelper.expectException(configuration::init, TechnicalException.class,
            "credentialVerifier for the format mso_mdoc of the credential query mdl cannot be null");
    }

    @Test
    void testAMalformedDcqlQueryIsRefusedWhenSet() {
        val e = TestsHelper.expectException(() -> valid().setDcqlQuery("{\"credentials\": ["));
        org.junit.jupiter.api.Assertions.assertTrue(e.getMessage().startsWith("dcqlQuery is not a JSON object: "), e.getMessage());
    }

    @Test
    void testAnEmptyDcqlQueryIsRefusedAtInitialization() {
        val configuration = valid().setDcqlQuery("{\"credentials\":[]}");

        TestsHelper.expectException(configuration::init, TechnicalException.class, "credentials cannot be empty");
    }

    @Test
    void testMissingCredentialTypesAreRejectedAtInitializationWithOrWithoutScope() {
        for (val format : CredentialFormat.values()) {
            for (val scope : List.of("", "com.example.pid_presentation")) {
                val configuration = valid().setScope(scope)
                    .setDcqlQuery("{\"credentials\":[{\"id\":\"pid\",\"format\":\"" + format.getValue() + "\"}]}");
                val message = format == CredentialFormat.SD_JWT_VC
                    ? "vct_values is required for an SD-JWT VC credential query"
                    : "doctype_value is required for an mdoc credential query";
                TestsHelper.expectException(configuration::init, TechnicalException.class, message);
            }
        }
    }

    @Test
    void testDcqlQueryIsRequiredWithOrWithoutScope() {
        val both = valid().setScope("com.example.pid_presentation");
        both.init();

        val neither = valid().setDcqlQuery((DcqlQuery) null);
        TestsHelper.expectException(neither::init, TechnicalException.class, "dcqlQuery cannot be null");

        val scopeOnly = valid().setDcqlQuery((DcqlQuery) null).setScope("com.example.pid_presentation");
        TestsHelper.expectException(scopeOnly::init, TechnicalException.class, "dcqlQuery cannot be null");
    }

    @Test
    void testAVerifierAttestationNeedsAFormatAndData() {
        val noFormat = valid();
        noFormat.getVerifierInfo().add(new VerifierAttestation(null, "eyJ..."));
        TestsHelper.expectException(noFormat::init, TechnicalException.class, "format cannot be blank");

        val noData = valid();
        noData.getVerifierInfo().add(new VerifierAttestation("jwt", null));
        TestsHelper.expectException(noData::init, TechnicalException.class, "data cannot be null");

        val wrongData = valid();
        wrongData.getVerifierInfo().add(new VerifierAttestation("jwt", 42));
        TestsHelper.expectException(wrongData::init, TechnicalException.class, "data must be a string or a JSON object");
    }

    @Test
    void testTheRequestUriMethodIsMandatory() {
        val configuration = valid().setRequestUriMethod(null);

        TestsHelper.expectException(configuration::init, TechnicalException.class, "requestUriMethod cannot be null");
    }

    @Test
    void testTheTransactionLifetimeMustBePositive() {
        val configuration = valid().setTransactionLifetimeSeconds(0);

        TestsHelper.expectException(configuration::init, TechnicalException.class,
            "transactionLifetimeSeconds must be greater than zero");
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://app.example.org/login", "https://alice@app.example.org"})
    void testAnExpectedOriginMustContainOnlySchemeHostAndPort(final String origin) {
        val configuration = new OpenId4VpDcApiConfiguration();
        configuration.setClientId("did:example:123")
            .setClientIdPrefix(ClientIdPrefix.DECENTRALIZED_IDENTIFIER)
            .setDcqlQuery("{\"credentials\":[{\"id\":\"pid\",\"format\":\"dc+sd-jwt\",\"meta\":{\"vct_values\":[\"urn:eudi:pid:1\"]}}]}")
            .setJwks(new JwksProperties(directory.resolve("keys.jwks").toString()).setKid("key-1"));
        configuration.setExpectedOrigins(List.of(origin));

        TestsHelper.expectException(configuration::init, TechnicalException.class,
            "an expected origin must be a scheme, a host and an optional port, nothing more: " + origin);
    }
}
