package org.pac4j.oauth.profile.foursquare;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.io.Serial;
import java.io.Serializable;

/**
 * This class represents a Foursquare user photo.
 *
 * @author Alexey Ogarkov
 * @since 1.5.0
 */
@JsonIgnoreProperties(value = "photoUrl", allowGetters = true)
public class FoursquareUserPhoto implements Serializable {

    @Serial
    private static final long serialVersionUID = -6808386671187616407L;

    private String prefix;
    private String suffix;

    /**
     * <p>getPhotoUrl.</p>
     *
     * @return a {@link String} object
     */
    public String getPhotoUrl() {
        return buildPhotoUrl(prefix, suffix);
    }

    static String buildPhotoUrl(final String prefix, final String suffix) {
        return prefix != null && suffix != null ? prefix + "original" + suffix : null;
    }

    /**
     * <p>Getter for the field <code>prefix</code>.</p>
     *
     * @return a {@link String} object
     */
    public String getPrefix() {
        return prefix;
    }

    /**
     * <p>Setter for the field <code>prefix</code>.</p>
     *
     * @param prefix a {@link String} object
     */
    public void setPrefix(String prefix) {
        this.prefix = prefix;
    }

    /**
     * <p>Getter for the field <code>suffix</code>.</p>
     *
     * @return a {@link String} object
     */
    public String getSuffix() {
        return suffix;
    }

    /**
     * <p>Setter for the field <code>suffix</code>.</p>
     *
     * @param suffix a {@link String} object
     */
    public void setSuffix(String suffix) {
        this.suffix = suffix;
    }
}
