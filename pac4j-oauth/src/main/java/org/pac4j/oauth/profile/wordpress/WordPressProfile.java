package org.pac4j.oauth.profile.wordpress;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.pac4j.core.profile.converter.Converters;
import org.pac4j.oauth.profile.OAuth20Profile;

import java.io.Serial;
import java.net.URI;

/**
 * <p>This class is the user profile for WordPress with appropriate getters.</p>
 * <p>It is returned by the {@link org.pac4j.oauth.client.WordPressClient}.</p>
 *
 * @author Jerome Leleu
 * @since 1.1.0
 */
@JsonIgnoreProperties(value = {"primaryBlog", "links"}, allowGetters = true)
public class WordPressProfile extends OAuth20Profile {

    @Serial
    private static final long serialVersionUID = 6790248892408246089L;

    /** {@inheritDoc} */
    @Override
    public URI getPictureUrl() {
        return (URI) Converters.URL.convert(getAttribute(WordPressProfileDefinition.AVATAR_URL));
    }

    /** {@inheritDoc} */
    @Override
    public URI getProfileUrl() {
        return (URI) Converters.URL.convert(getAttribute(WordPressProfileDefinition.PROFILE_URL));
    }

    /**
     * <p>getPrimaryBlog.</p>
     *
     * @return a {@link Integer} object
     */
    public Integer getPrimaryBlog() {
        return (Integer) getAttribute(WordPressProfileDefinition.PRIMARY_BLOG);
    }

    /**
     * <p>getLinks.</p>
     *
     * @return a {@link WordPressLinks} object
     */
    public WordPressLinks getLinks() {
        return (WordPressLinks) WordPressProfileDefinition.LINKS_CONVERTER.convert(getAttribute(WordPressProfileDefinition.LINKS));
    }
}
