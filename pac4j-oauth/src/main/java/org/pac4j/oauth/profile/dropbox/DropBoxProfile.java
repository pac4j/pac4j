package org.pac4j.oauth.profile.dropbox;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.val;
import org.pac4j.core.profile.converter.Converters;
import org.pac4j.core.profile.definition.CommonProfileDefinition;
import org.pac4j.oauth.profile.OAuth10Profile;

import java.io.Serial;
import java.net.URI;
import java.util.Locale;

/**
 * <p>This class is the user profile for DropBox with appropriate getters.</p>
 * <p>It is returned by the {@link org.pac4j.oauth.client.DropBoxClient}.</p>
 *
 * @author Jerome Leleu
 * @since 1.2.0
 */
@JsonIgnoreProperties(value = "emailVerified", allowGetters = true)
public class DropBoxProfile extends OAuth10Profile {

    @Serial
    private static final long serialVersionUID = 6671295443243112368L;

    /** {@inheritDoc} */
    @Override
    public Locale getLocale() {
        val locale = getAttribute(CommonProfileDefinition.LOCALE);
        return (Locale) Converters.LOCALE.convert(locale != null ? locale : getAttribute(DropBoxProfileDefinition.COUNTRY));
    }

    /** {@inheritDoc} */
    @Override
    public URI getPictureUrl() {
        return (URI) Converters.URL.convert(getAttribute(CommonProfileDefinition.PICTURE_URL));
    }

    /** {@inheritDoc} */
    @Override
    public URI getProfileUrl() {
        return (URI) Converters.URL.convert(getAttribute(DropBoxProfileDefinition.REFERRAL_LINK));
    }

    /**
     * <p>getEmailVerified.</p>
     *
     * @return a {@link Boolean} object
     */
    public Boolean getEmailVerified() {
        return (Boolean) getAttribute(DropBoxProfileDefinition.EMAIL_VERIFIED);
    }
}
