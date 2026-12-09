package org.pac4j.oauth.profile.foursquare;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.val;
import org.pac4j.core.profile.Gender;
import org.pac4j.core.profile.converter.Converters;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.oauth.profile.JsonHelper;
import org.pac4j.oauth.profile.OAuth20Profile;

import java.io.Serial;
import java.net.URI;
import java.util.Map;

/**
 * <p>This class is the user profile for Foursquare with appropriate getters.</p>
 * <p>It is returned by the {@link org.pac4j.oauth.client.FoursquareClient}.</p>
 *
 * @author Alexey Ogarkov
 * @since 1.5.0
 */
@JsonIgnoreProperties(value = {"bio", "contact", "friends", "photo"}, allowGetters = true)
public class FoursquareProfile extends OAuth20Profile {

    @Serial
    private static final long serialVersionUID = 8919122885219420820L;

    /**
     * <p>getBio.</p>
     *
     * @return a {@link String} object
     */
    public String getBio() {
        return (String) getAttribute(FoursquareProfileDefinition.BIO);
    }

    /**
     * <p>getContact.</p>
     *
     * @return a {@link FoursquareUserContact} object
     */
    public FoursquareUserContact getContact() {
        return getStructuredAttribute(FoursquareProfileDefinition.CONTACT, FoursquareUserContact.class);
    }

    /**
     * <p>getFriends.</p>
     *
     * @return a {@link FoursquareUserFriends} object
     */
    public FoursquareUserFriends getFriends() {
        return getStructuredAttribute(FoursquareProfileDefinition.FIRENDS, FoursquareUserFriends.class);
    }

    /**
     * <p>getPhoto.</p>
     *
     * @return a {@link FoursquareUserPhoto} object
     */
    public FoursquareUserPhoto getPhoto() {
        return getStructuredAttribute(FoursquareProfileDefinition.PHOTO, FoursquareUserPhoto.class);
    }

    private <T> T getStructuredAttribute(final String name, final Class<T> type) {
        val value = getAttribute(name);
        return value instanceof Map ? JsonHelper.getMapper().convertValue(value, type) : type.cast(value);
    }

    /** {@inheritDoc} */
    @Override
    public Gender getGender() {
        val gender = getAttribute(FoursquareProfileDefinition.GENDER);
        return gender instanceof String ? (Gender) Converters.GENDER.convert(gender) : super.getGender();
    }

    /** {@inheritDoc} */
    @Override
    public String getFirstName() {
        return (String) getAttribute(FoursquareProfileDefinition.FIRST_NAME);
    }

    /** {@inheritDoc} */
    @Override
    public String getLocation() {
        return (String) getAttribute(FoursquareProfileDefinition.HOME_CITY);
    }

    /** {@inheritDoc} */
    @Override
    public String getFamilyName() {
        return (String) getAttribute(FoursquareProfileDefinition.LAST_NAME);
    }

    /** {@inheritDoc} */
    @Override
    public URI getProfileUrl() {
        return CommonHelper.asURI("https://foursquare.com/user/" + getId());
    }

    /** {@inheritDoc} */
    @Override
    public URI getPictureUrl() {
        val photo = getPhoto();
        return photo == null ? null : (URI) Converters.URL.convert(photo.getPhotoUrl());
    }

    /** {@inheritDoc} */
    @Override
    public String getEmail() {
        val contact = getContact();
        return contact == null ? null : contact.getEmail();
    }
}
