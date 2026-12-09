package org.pac4j.oauth.profile.paypal;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.profile.Gender;
import org.pac4j.core.util.serializer.JsonSerializer;

import java.net.URI;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests persistence of PayPal profiles extracted from user information.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class PayPalProfileTests {

    private static final String USER_INFO = """
        {"user_id":"https://www.paypal.com/webapps/auth/identity/user/sample-42","language":"fr-CA",
         "gender":"female","picture":"https://example.org/photo",
         "address":{"street_address":"12 rue du Port","locality":"Québec","postal_code":"G1K 1A1","country":"CA"}}
        """;

    @Test
    void readsLanguageAndAddressAfterJsonPersistence() {
        val profile = new PayPalProfileDefinition().extractUserProfile(USER_INFO);
        val serializer = new JsonSerializer(PayPalProfile.class);
        val restored = (PayPalProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
        assertAll(() -> assertEquals(Locale.CANADA_FRENCH, restored.getLanguage()), () -> {
            val address = restored.getAddress();
            assertEquals("12 rue du Port", address.getStreetAddress());
            assertEquals("Québec", address.getLocality());
            assertEquals("G1K 1A1", address.getPostalCode());
            assertEquals("CA", address.getCountry());
        });
    }

    @Test
    void exposesThePictureAndGenderBeforeAndAfterPersistence() {
        val profile = new PayPalProfileDefinition().extractUserProfile(USER_INFO);
        val serializer = new JsonSerializer(PayPalProfile.class);
        val restored = (PayPalProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
        val picture = URI.create("https://example.org/photo");
        assertAll(() -> assertEquals(picture, profile.getPictureUrl()), () -> assertEquals(picture, restored.getPictureUrl()),
            () -> assertEquals(Gender.FEMALE, profile.getGender()), () -> assertEquals(Gender.FEMALE, restored.getGender()));
    }

    @Test
    void acceptsOpaqueUserIdsAndFallsBackToTheSubject() {
        val definition = new PayPalProfileDefinition();
        assertAll(() -> assertEquals("sample-42", definition.extractUserProfile("""
            {"user_id":"https://www.paypal.com/webapps/auth/identity/user/sample-42","sub":"another-id"}
            """).getId()),
            () -> assertEquals("account-42", definition.extractUserProfile("""
                {"user_id":"account-42","sub":"another-id"}
                """).getId()),
            () -> assertEquals("issuer/user/account-42", definition.extractUserProfile("""
                {"sub":"issuer/user/account-42"}
                """).getId()),
            () -> assertThrows(TechnicalException.class, () -> definition.extractUserProfile("""
                {"email":"sam@example.org"}
                """)));
    }

    @Test
    void roundTripsTheDerivedPropertiesWithJackson() throws Exception {
        val profile = new PayPalProfileDefinition().extractUserProfile(USER_INFO);
        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(profile);
        val node = mapper.readTree(json);
        assertEquals("fr_CA", node.get("language").textValue());
        assertEquals("12 rue du Port", node.at("/address/street_address").textValue());

        val restored = mapper.readValue(json, PayPalProfile.class);
        assertEquals("sample-42", restored.getId());
        assertEquals(Locale.CANADA_FRENCH, restored.getLanguage());
        assertEquals("G1K 1A1", restored.getAddress().getPostalCode());
    }
}
