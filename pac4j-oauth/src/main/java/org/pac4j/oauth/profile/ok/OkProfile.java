package org.pac4j.oauth.profile.ok;

import lombok.val;
import org.pac4j.core.profile.Gender;
import org.pac4j.core.profile.converter.Converters;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.oauth.profile.OAuth20Profile;

import java.io.Serial;
import java.net.URI;

/**
 * Represents basic (OAuth20Profile) profile on Ok.ru (Odnoklassniki.ru)
 *
 * @author imayka (imayka[at]ymail[dot]com)
 * @since 1.8
 */
public class OkProfile extends OAuth20Profile {

    @Serial
    private static final long serialVersionUID = -810631113167677397L;

    /** Constant <code>BASE_PROFILE_URL="http://ok.ru/profile/"</code> */
    public static final String BASE_PROFILE_URL = "http://ok.ru/profile/";

    /** {@inheritDoc} */
    @Override
    public String getFirstName() {
        return (String) getAttribute(OkProfileDefinition.FIRST_NAME);
    }

    /** {@inheritDoc} */
    @Override
    public String getFamilyName() {
        return (String) getAttribute(OkProfileDefinition.LAST_NAME);
    }

    /** {@inheritDoc} */
    @Override
    public String getDisplayName() {
        return (String) getAttribute(OkProfileDefinition.NAME);
    }

    /** {@inheritDoc} */
    @Override
    public String getUsername() {
        return (String) getAttribute(OkProfileDefinition.UID);
    }

    /** {@inheritDoc} */
    @Override
    public Gender getGender() {
        val gender = getAttribute(OkProfileDefinition.GENDER);
        return gender instanceof String ? (Gender) Converters.GENDER.convert(gender) : super.getGender();
    }

    /** {@inheritDoc} */
    @Override
    public URI getPictureUrl() {
        return (URI) Converters.URL.convert(getAttribute(OkProfileDefinition.PIC_1));
    }

    /** {@inheritDoc} */
    @Override
    public URI getProfileUrl() {
        return CommonHelper.asURI(BASE_PROFILE_URL + getId());
    }

    /** {@inheritDoc} */
    @Override
    public String getLocation() {
        val city = getAttributeAsString(OkProfileDefinition.LOCATION_CITY);
        val country = getAttributeAsString(OkProfileDefinition.LOCATION_COUNTRY);
        if (city == null) {
            return country;
        }
        return country == null ? city : city + ", " + country;
    }
}
