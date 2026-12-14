package org.pac4j.openid4vp.dcql;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.test.util.TestsHelper;
import org.pac4j.openid4vp.config.CredentialFormat;
import org.pac4j.openid4vp.verifier.VerifiedCredential;

import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;
import static org.pac4j.openid4vp.profile.EudiPidProfileDefinition.*;

/**
 * Tests the DCQL query model: what it writes, what it reads back, and what it refuses.
 *
 * @author Jerome LELEU
 * @since 6.6.0
 */
class DcqlQueryTests {

    @Test
    void testAddingACredentialDuringIterationOverACopyOnWriteList() {
        val pid = EudiPidQuery.sdJwtVcCredential();
        val mdl = new CredentialQuery("mdl", CredentialFormat.MSO_MDOC).setDoctypeValue("org.iso.mDL");
        val credentials = new CopyOnWriteArrayList<>(List.of(pid));
        val query = new DcqlQuery().setCredentials(credentials);
        val snapshot = query.getCredentials().stream();

        query.addCredential(mdl);

        assertEquals(List.of(pid), snapshot.toList());
        assertEquals(List.of(pid, mdl), credentials);
    }

    @Test
    void testConcurrentCollectionsArePreservedAcrossDcqlBuilders() {
        val sets = new CopyOnWriteArrayList<CredentialSetQuery>();
        val options = new CopyOnWriteArrayList<List<String>>();
        val claims = new CopyOnWriteArrayList<ClaimsQuery>();
        val authorities = new CopyOnWriteArrayList<TrustedAuthority>();
        val meta = new ConcurrentHashMap<String, Object>();
        val pid = EudiPidQuery.sdJwtVcCredential();

        assertSame(sets, new DcqlQuery().setCredentialSets(sets).getCredentialSets());
        assertSame(options, new CredentialSetQuery().setOptions(options).getOptions());
        assertSame(claims, pid.setClaims(claims).getClaims());
        assertSame(authorities, pid.setTrustedAuthorities(authorities).getTrustedAuthorities());
        assertSame(meta, pid.setMeta(meta).getMeta());
    }

    @Test
    void testOnlyALeadingByteOrderMarkIsRemoved() {
        val query = new DcqlQuery().addCredential(EudiPidQuery.sdJwtVcCredential()
            .addClaim(new ClaimsQuery("name").withValues("a\uFEFFb")));
        val json = query.toJsonString();

        assertEquals(query.toJson(), DcqlQuery.parse("\uFEFF" + json).toJson());
        assertThrows(TechnicalException.class, () -> DcqlQuery.parse("\uFEFF\uFEFF" + json));
    }

    @Test
    void testCredentialsAndTheirAlternativesCanBeExtendedAfterConfiguration() {
        val pid = EudiPidQuery.sdJwtVcCredential();
        val mdl = new CredentialQuery("mdl", CredentialFormat.MSO_MDOC).setDoctypeValue("org.iso.mDL");
        val firstSet = new CredentialSetQuery().addOption("pid");
        val secondSet = new CredentialSetQuery().addOption("mdl");
        assertAll(
            () -> assertEquals(List.of(pid, mdl), new DcqlQuery().setCredentials(List.of(pid)).addCredential(mdl).getCredentials()),
            () -> assertEquals(List.of(firstSet, secondSet), new DcqlQuery().setCredentialSets(List.of(firstSet))
                .addCredentialSet(secondSet).getCredentialSets()),
            () -> assertEquals(List.of(List.of("pid"), List.of("mdl")), new CredentialSetQuery()
                .setOptions(List.of(List.of("pid"))).addOption("mdl").getOptions())
        );
    }

    @Test
    void testCredentialConstraintsCanBeExtendedAfterConfiguration() {
        val pid = EudiPidQuery.sdJwtVcCredential();
        val name = new ClaimsQuery("given_name");
        val birth = new ClaimsQuery("birth_date");
        val first = new TrustedAuthority(TrustedAuthority.AKI, "first");
        val second = new TrustedAuthority(TrustedAuthority.AKI, "second");
        assertAll(
            () -> assertEquals(List.of(name, birth), pid.setClaims(List.of(name)).addClaim(birth).getClaims()),
            () -> assertEquals(List.of(first, second), pid.setTrustedAuthorities(List.of(first)).addTrustedAuthority(second)
                .getTrustedAuthorities()),
            () -> assertEquals(List.of(PID_VCT), pid.setMeta(Map.of()).setVctValues(PID_VCT).getMeta().get(CredentialQuery.VCT_VALUES))
        );
    }

    @Test
    void testAJavaLongIndexSelectsTheSameItemAsTheJsonQuery() {
        val query = EudiPidQuery.sdJwtVcCredential();
        query.addClaim(new ClaimsQuery("nationalities", 1L).withValues("FR"));
        val saved = DcqlQuery.parse(new DcqlQuery().addCredential(query).toJsonString()).getCredentials().getFirst();
        val verified = new VerifiedCredential().setFormat(CredentialFormat.SD_JWT_VC).setType(PID_VCT)
            .setCryptographicHolderBinding(true).setClaims(Map.of("nationalities", List.of("BE", "FR")));
        for (val candidate : List.of(query, saved)) {
            candidate.check();
            new DcqlValidator().validateCredential(candidate, verified);
        }
    }

    @Test
    void testAnIntegerClaimValueSurvivesSavingAndReadingTheQuery() {
        val accountNumber = new BigInteger("123456789012345678901");
        val query = new DcqlQuery().addCredential(EudiPidQuery.sdJwtVcCredential()
            .addClaim(new ClaimsQuery("account_number").withValues(accountNumber)));
        query.check();
        val saved = DcqlQuery.parse(query.toJsonString());

        assertEquals(List.of(accountNumber), saved.getCredentials().getFirst().getClaims().getFirst().getValues());
        saved.check();
    }

    @Test
    void testAQueryBuiltProgrammaticallyWritesTheJsonOfTheSpecification() {
        val query = new DcqlQuery()
            .addCredential(new CredentialQuery("pid", CredentialFormat.SD_JWT_VC)
                .setVctValues("urn:eudi:pid:1")
                .addClaim("given_name")
                .addClaim(new ClaimsQuery("age_over_18").withValues(true))
                .addTrustedAuthority(new TrustedAuthority(TrustedAuthority.ETSI_TL, "https://lotl.example.com")))
            .addCredential(new CredentialQuery("mdl", CredentialFormat.MSO_MDOC)
                .setDoctypeValue("org.iso.18013.5.1.mDL")
                .addClaim("org.iso.18013.5.1", "family_name")
                .setMultiple(true))
            .addCredentialSet(new CredentialSetQuery().addOption("pid").addOption("mdl").setRequired(true).setPurpose("age check"));
        query.check();

        val json = query.toJson();
        val credentials = (List<Map<String, Object>>) json.get(DcqlQuery.CREDENTIALS);
        assertEquals(2, credentials.size());
        assertEquals(Map.of("id", "pid", "format", "dc+sd-jwt", "meta", Map.of("vct_values", List.of("urn:eudi:pid:1")),
            "trusted_authorities", List.of(Map.of("type", "etsi_tl", "values", List.of("https://lotl.example.com"))),
            "claims", List.of(Map.of("path", List.of("given_name")), Map.of("path", List.of("age_over_18"), "values", List.of(true)))),
            credentials.get(0));
        assertEquals(Map.of("id", "mdl", "format", "mso_mdoc", "multiple", true, "meta", Map.of("doctype_value", "org.iso.18013.5.1.mDL"),
            "claims", List.of(Map.of("path", List.of("org.iso.18013.5.1", "family_name")))), credentials.get(1));
        assertEquals(List.of(Map.of("options", List.of(List.of("pid"), List.of("mdl")), "required", true, "purpose", "age check")),
            json.get(DcqlQuery.CREDENTIAL_SETS));
    }

    @Test
    void testAQueryReadsBackWhatItWrote() {
        val query = new DcqlQuery()
            .addCredential(new CredentialQuery("pid", CredentialFormat.SD_JWT_VC)
                .setVctValues("urn:eudi:pid:1")
                .setRequireCryptographicHolderBinding(false)
                .addClaim(new ClaimsQuery("address", "street").setId("street"))
                .addClaim(new ClaimsQuery("nationalities", null).setId("nationalities").withValues("FR", "DE"))
                .setClaimSets(List.of(List.of("street"), List.of("street", "nationalities"))))
            .addCredentialSet(new CredentialSetQuery().addOption("pid").setRequired(false));
        query.check();

        val parsed = DcqlQuery.parse(query.toJsonString());
        parsed.check();
        assertEquals(query.toJson(), parsed.toJson());
        val pid = parsed.findCredential("pid").get();
        assertEquals(CredentialFormat.SD_JWT_VC, pid.getFormat());
        assertEquals(List.of("urn:eudi:pid:1"), pid.getMeta().get(CredentialQuery.VCT_VALUES));
        assertEquals(Boolean.FALSE, pid.getRequireCryptographicHolderBinding());
        // a null path segment stands for every element of an array
        assertEquals(java.util.Arrays.asList("nationalities", null), pid.getClaims().get(1).getPath());
        assertEquals(List.of("FR", "DE"), pid.getClaims().get(1).getValues());
        assertTrue(parsed.findCredential("unknown").isEmpty());
    }

    @Test
    void testTheRulesOfTheSpecificationAreEnforced() {
        // "the same id MUST NOT be present more than once"
        val duplicate = new DcqlQuery()
            .addCredential(new CredentialQuery("pid", CredentialFormat.SD_JWT_VC).setVctValues(PID_VCT))
            .addCredential(new CredentialQuery("pid", CredentialFormat.MSO_MDOC).setDoctypeValue(PID_DOCTYPE));
        TestsHelper.expectException(duplicate::check, TechnicalException.class, "duplicate credential query identifier: pid");

        // "alphanumeric, underscore (_), or hyphen (-) characters"
        val badId = new DcqlQuery().addCredential(new CredentialQuery("my pid", CredentialFormat.SD_JWT_VC));
        TestsHelper.expectException(badId::check, TechnicalException.class,
            "a credential query identifier must be a non-empty string of alphanumeric, underscore or hyphen characters: my pid");

        // "identifiers which reference elements in credentials"
        val unknownOption = new DcqlQuery()
            .addCredential(new CredentialQuery("pid", CredentialFormat.SD_JWT_VC).setVctValues(PID_VCT))
            .addCredentialSet(new CredentialSetQuery().addOption("mdl"));
        TestsHelper.expectException(unknownOption::check, TechnicalException.class,
            "unknown credential query identifier in a credential set: mdl");

        // "id: REQUIRED if claim_sets is present in the Credential Query"
        val claimSetsWithoutIds = new DcqlQuery()
            .addCredential(new CredentialQuery("pid", CredentialFormat.SD_JWT_VC)
                .setVctValues(PID_VCT)
                .addClaim("given_name")
                .setClaimSets(List.of(List.of("given_name"))));
        TestsHelper.expectException(claimSetsWithoutIds::check, TechnicalException.class,
            "a claim identifier is required when the credential query has claim sets: [given_name]");

        // a path is never empty
        val emptyPath = new DcqlQuery().addCredential(new CredentialQuery("pid", CredentialFormat.SD_JWT_VC)
            .setVctValues(PID_VCT).addClaim(new ClaimsQuery()));
        TestsHelper.expectException(emptyPath::check, TechnicalException.class, "a claim query path cannot be empty");
    }

    @Test
    void testCredentialTypesAreRequiredForBothFormats() {
        for (val format : CredentialFormat.values()) {
            val message = format == CredentialFormat.SD_JWT_VC
                ? "vct_values is required for an SD-JWT VC credential query"
                : "doctype_value is required for an mdoc credential query";
            val credential = new CredentialQuery("pid", format);
            TestsHelper.expectException(credential::check, TechnicalException.class, message);
            for (val meta : List.of("", ",\"meta\":{}", ",\"meta\":null")) {
                val parsed = DcqlQuery.parse("{\"credentials\":[{\"id\":\"pid\",\"format\":\"" + format.getValue() + "\"" + meta + "}]}");
                TestsHelper.expectException(parsed::check, TechnicalException.class, message);
            }
        }
    }

    @Test
    void testInvalidSdJwtCredentialTypesAreRejected() {
        val message = "vct_values must be a non-empty array of non-empty strings";
        for (val value : List.of("\"urn:pid\"", "[]", "[\"\"]", "[\" \" ]", "[42]", "[null]", "null")) {
            val query = DcqlQuery.parse("{\"credentials\":[{\"id\":\"pid\",\"format\":\"dc+sd-jwt\","
                + "\"meta\":{\"vct_values\":" + value + "}}]}");
            TestsHelper.expectException(query::check, TechnicalException.class, message);
        }
        val valid = new CredentialQuery("pid", CredentialFormat.SD_JWT_VC).setVctValues("urn:pid:1", "urn:pid:2");
        assertDoesNotThrow(valid::check);
    }

    @Test
    void testInvalidMdocDocumentTypesAreRejected() {
        for (val value : List.of("\"\"", "\" \"", "[]", "42", "null")) {
            val query = DcqlQuery.parse("{\"credentials\":[{\"id\":\"mdl\",\"format\":\"mso_mdoc\","
                + "\"meta\":{\"doctype_value\":" + value + "}}]}");
            TestsHelper.expectException(query::check, TechnicalException.class, "doctype_value must be a non-empty string");
        }
        val valid = new CredentialQuery("mdl", CredentialFormat.MSO_MDOC).setDoctypeValue(PID_DOCTYPE);
        assertDoesNotThrow(valid::check);
    }

    @Test
    void testAMalformedJsonIsRefusedWithItsMember() {
        assertThrows(TechnicalException.class, () -> DcqlQuery.parse("null"));
        TestsHelper.expectException(() -> DcqlQuery.parse("{\"credentials\":{}}"), TechnicalException.class,
            "a JSON array was expected for the DCQL member credentials, got: {}");
        TestsHelper.expectException(() -> DcqlQuery.parse("{\"credentials\":[{\"id\":\"pid\",\"format\":\"unknown\"}]}"),
            TechnicalException.class, "unsupported credential format in the DCQL query: unknown");
        val e = TestsHelper.expectException(() -> DcqlQuery.parse("not json"));
        assertTrue(e.getMessage().startsWith("dcqlQuery is not a JSON object: "), e.getMessage());
    }

    @Test
    void testTheEudiPidQueries() {
        val sdJwt = EudiPidQuery.sdJwtVc(GIVEN_NAME, AGE_OVER_18);
        sdJwt.check();
        assertEquals("{\"credentials\":[{\"id\":\"pid\",\"format\":\"dc+sd-jwt\",\"meta\":{\"vct_values\":[\"urn:eudi:pid:1\"]},"
            + "\"claims\":[{\"path\":[\"given_name\"]},{\"path\":[\"age_over_18\"]}]}]}", sdJwt.toJsonString());

        val mdoc = EudiPidQuery.mdoc(GIVEN_NAME);
        mdoc.check();
        // the namespace of the PID is its document type
        assertEquals("{\"credentials\":[{\"id\":\"pid\",\"format\":\"mso_mdoc\",\"meta\":{\"doctype_value\":\"eu.europa.ec.eudi.pid.1\"},"
            + "\"claims\":[{\"path\":[\"eu.europa.ec.eudi.pid.1\",\"given_name\"]}]}]}", mdoc.toJsonString());
    }
}
