package org.pac4j.oauth.profile.paypal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.val;
import org.pac4j.core.profile.Gender;
import org.pac4j.core.profile.converter.Converters;
import org.pac4j.oauth.profile.JsonHelper;
import org.pac4j.oauth.profile.OAuth20Profile;

import java.io.Serial;
import java.net.URI;
import java.util.Locale;
import java.util.Map;

/**
 * <p>This class is the user profile for PayPal with appropriate getters.</p>
 * <p>It is returned by the {@link org.pac4j.oauth.client.PayPalClient}.</p>
 *
 * @author Jerome Leleu
 * @since 1.4.2
 */
@JsonIgnoreProperties(value = {"language", "address"}, allowGetters = true)
public class PayPalProfile extends OAuth20Profile {

    @Serial
    private static final long serialVersionUID = -9019988559486637233L;

    /** {@inheritDoc} */
    @Override
    public String getFirstName() {
        return (String) getAttribute(PayPalProfileDefinition.GIVEN_NAME);
    }

    /** {@inheritDoc} */
    @Override
    public String getDisplayName() {
        return (String) getAttribute(PayPalProfileDefinition.NAME);
    }

    /** {@inheritDoc} */
    @Override
    public String getLocation() {
        return (String) getAttribute(PayPalProfileDefinition.ZONEINFO);
    }

    /** {@inheritDoc} */
    @Override
    public Gender getGender() {
        val gender = getAttribute(PayPalProfileDefinition.GENDER);
        return gender instanceof String ? (Gender) Converters.GENDER.convert(gender) : super.getGender();
    }

    /** {@inheritDoc} */
    @Override
    public URI getPictureUrl() {
        return (URI) Converters.URL.convert(getAttribute(PayPalProfileDefinition.PICTURE_URL));
    }

    /**
     * <p>getLanguage.</p>
     *
     * @return a {@link Locale} object
     */
    public Locale getLanguage() {
        return getAttributeAsLocale(PayPalProfileDefinition.LANGUAGE);
    }

    /**
     * <p>getAddress.</p>
     *
     * @return a {@link PayPalAddress} object
     */
    public PayPalAddress getAddress() {
        val address = getAttribute(PayPalProfileDefinition.ADDRESS);
        return address instanceof Map ? JsonHelper.getMapper().convertValue(address, PayPalAddress.class) : (PayPalAddress) address;
    }
}
