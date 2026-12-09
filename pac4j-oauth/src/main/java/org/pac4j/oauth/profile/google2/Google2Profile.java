package org.pac4j.oauth.profile.google2;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.val;
import org.pac4j.core.profile.Gender;
import org.pac4j.core.profile.converter.Converters;
import org.pac4j.oauth.profile.JsonHelper;
import org.pac4j.oauth.profile.OAuth20Profile;

import java.io.Serial;
import java.net.URI;
import java.util.Locale;

/**
 * <p>This class is the user profile for Google (using OAuth protocol version 2) with appropriate getters.</p>
 * <p>It is returned by the {@link org.pac4j.oauth.client.Google2Client}.</p>
 *
 * @author Jerome Leleu
 * @since 1.2.0
 */
@JsonIgnoreProperties(value = "emailVerified", allowGetters = true)
public class Google2Profile extends OAuth20Profile {

    @Serial
    private static final long serialVersionUID = -7486869356444327783L;

    /**
     * <p>getEmailVerified.</p>
     *
     * @return a {@link Boolean} object
     */
    public Boolean getEmailVerified() {
        return (Boolean) getAttribute(Google2ProfileDefinition.EMAIL_VERIFIED);
    }

    /** {@inheritDoc} */
    @Override
    public String getFirstName() {
        return (String) getAttribute(Google2ProfileDefinition.GIVEN_NAME);
    }

    /** {@inheritDoc} */
    @Override
    public String getDisplayName() {
        return (String) getAttribute(Google2ProfileDefinition.NAME);
    }

    /** {@inheritDoc} */
    @Override
    public Gender getGender() {
        val gender = getAttribute(Google2ProfileDefinition.GENDER);
        return gender instanceof String ? (Gender) Converters.GENDER.convert(gender) : super.getGender();
    }

    /** {@inheritDoc} */
    @Override
    public Locale getLocale() {
        val value = getAttribute(Google2ProfileDefinition.LOCALE);
        if (value instanceof String text) {
            // Jackson writes Java's locale representation, including scripts and variants.
            val locale = JsonHelper.getMapper().convertValue(text, Locale.class);
            if (locale != null && locale.equals(Locale.forLanguageTag(locale.toLanguageTag()))) {
                return locale;
            }
        }
        return (Locale) Converters.LOCALE.convert(value);
    }

    /** {@inheritDoc} */
    @Override
    public URI getPictureUrl() {
        return (URI) Converters.URL.convert(getAttribute(Google2ProfileDefinition.PICTURE));
    }

    /** {@inheritDoc} */
    @Override
    public URI getProfileUrl() {
        return (URI) Converters.URL.convert(getAttribute(Google2ProfileDefinition.PROFILE));
    }
}
