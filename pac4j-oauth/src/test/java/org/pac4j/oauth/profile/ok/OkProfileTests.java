package org.pac4j.oauth.profile.ok;

import com.github.scribejava.core.model.OAuth2AccessToken;
import com.github.scribejava.core.model.OAuthRequest;
import com.github.scribejava.core.model.Parameter;
import com.github.scribejava.core.model.Verb;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.Gender;
import org.pac4j.core.util.serializer.JsonSerializer;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the OK profile response and the signed profile request.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class OkProfileTests {

    @Test
    void readsTypedAttributesAfterJsonPersistence() {
        val profile = new OkProfileDefinition().extractUserProfile("""
            {"uid":"42","pic_1":"https://example.org/photo","gender":"female"}
            """);
        val serializer = new JsonSerializer(OkProfile.class);
        val restored = (OkProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertAll(() -> assertEquals(URI.create("https://example.org/photo"), restored.getPictureUrl()),
            () -> assertEquals(Gender.FEMALE, restored.getGender()));
    }

    @Test
    void keepsAgeAndEmailAvailabilityAsText() {
        val definition = new OkProfileDefinition();
        val nativeValues = definition.extractUserProfile("""
            {"uid":"42","age":32,"has_email":false}
            """);
        val textValues = definition.extractUserProfile("""
            {"uid":"42","age":"032","has_email":"FALSE"}
            """);
        assertAll(() -> assertEquals("32", nativeValues.getAttribute(OkProfileDefinition.AGE)),
            () -> assertEquals("false", nativeValues.getAttribute(OkProfileDefinition.HAS_EMAIL)),
            () -> assertEquals("032", textValues.getAttribute(OkProfileDefinition.AGE)),
            () -> assertEquals("FALSE", textValues.getAttribute(OkProfileDefinition.HAS_EMAIL)));
    }

    @Test
    void formatsOnlyTheLocationFieldsSupplied() {
        val definition = new OkProfileDefinition();
        assertAll(
            () -> assertNull(definition.extractUserProfile("{\"uid\":\"42\"}").getLocation()),
            () -> assertEquals("Paris", definition.extractUserProfile("""
                {"uid":"42","location":{"city":"Paris"}}
                """).getLocation()),
            () -> assertEquals("FRANCE", definition.extractUserProfile("""
                {"uid":"42","location":{"country":"FRANCE"}}
                """).getLocation()),
            () -> assertEquals("Paris, FRANCE", definition.extractUserProfile("""
                {"uid":"42","location":{"city":"Paris","country":"FRANCE"}}
                """).getLocation()),
            () -> assertEquals(", FRANCE", definition.extractUserProfile("""
                {"uid":"42","location":{"city":"","country":"FRANCE"}}
                """).getLocation()));
    }

    @Test
    void sendsTheTokenUsedToCalculateTheSignature() {
        val configuration = new OkConfiguration("public");
        configuration.setSecret("sample-secret");
        val token = new OAuth2AccessToken("sample+token/=");
        val url = new OkProfileDefinition().getProfileUrl(token, configuration);
        val params = new OAuthRequest(Verb.GET, url).getQueryStringParams();
        assertTrue(params.contains(new Parameter("access_token", token.getAccessToken())));
        assertTrue(params.contains(new Parameter("sig", "e8c41f3fa1eb7de20d1dc2878a0d7e99")));
    }
}
