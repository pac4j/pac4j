package org.pac4j.core.profile;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import lombok.val;
import org.pac4j.core.util.Pac4jConstants;

import java.io.Serializable;
import java.security.Principal;
import java.util.Collection;
import java.util.Map;
import java.util.Set;

/**
 * The contract that all user profiles must respect.
 *
 * @author Jerome Leleu
 * @since 4.0.0
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS, include = JsonTypeInfo.As.PROPERTY, property = "class")
public interface UserProfile extends Serializable {

    /**
     * <p>getId.</p>
     *
     * @return a {@link String} object
     */
    String getId();

    /**
     * <p>setId.</p>
     *
     * @param id a {@link String} object
     */
    void setId(String id);

    /**
     * Returns a typed identifier in the form {@code class#id}. The class name allows pac4j to
     * recreate the original profile type when profile restoration is enabled. Clients that use
     * the same profile class and user ID produce the same typed identifier.
     *
     * @return the typed profile identifier
     * @see #getFullId()
     */
    String getTypedId();

    /**
     * Returns a typed identifier in the form {@code class|clientName#id}, unique across
     * distinctly named clients when user IDs are unique within each client. The class name
     * allows pac4j to recreate the original profile type when profile restoration is enabled.
     * Renaming the client changes this identifier. Within the client name, {@code %} and
     * {@code #} are encoded as {@code %25} and {@code %23}. The user ID is included verbatim.
     *
     * @return the full profile identifier, or {@link #getTypedId()} if no client name has been set
     * @since 7.0.0
     */
    @JsonIgnore
    default String getFullId() {
        val clientName = getClientName();
        if (clientName == null) {
            return getTypedId();
        }
        val encodedClientName = clientName.replace("%", "%25").replace("#", "%23");
        return getClass().getName() + Pac4jConstants.FULL_ID_CLIENT_SEPARATOR + encodedClientName
            + Pac4jConstants.TYPED_ID_SEPARATOR + getId();
    }

    /**
     * <p>getUsername.</p>
     *
     * @return a {@link String} object
     */
    String getUsername();

    /**
     * <p>getAttribute.</p>
     *
     * @param name a {@link String} object
     * @return a {@link Object} object
     */
    Object getAttribute(String name);

    /**
     * <p>getAttributes.</p>
     *
     * @return a {@link Map} object
     */
    Map<String, Object> getAttributes();

    /**
     * <p>containsAttribute.</p>
     *
     * @param name a {@link String} object
     * @return a boolean
     */
    boolean containsAttribute(String name);

    /**
     * <p>addAttribute.</p>
     *
     * @param key a {@link String} object
     * @param value a {@link Object} object
     */
    void addAttribute(String key, Object value);

    /**
     * <p>removeAttribute.</p>
     *
     * @param key a {@link String} object
     */
    void removeAttribute(String key);

    /**
     * Returns the authentication attribute with the given name.
     *
     * @param name the authentication attribute name
     * @return the attribute value, or {@code null} if absent
     */
    Object getAuthenticationAttribute(String name);

    /**
     * Returns the authentication attributes of this profile.
     *
     * @return the authentication attributes keyed by name
     */
    Map<String, Object> getAuthenticationAttributes();

    /**
     * <p>addAuthenticationAttribute.</p>
     *
     * @param key a {@link String} object
     * @param value a {@link Object} object
     */
    void addAuthenticationAttribute(String key, Object value);

    /**
     * <p>removeAuthenticationAttribute.</p>
     *
     * @param key a {@link String} object
     */
    void removeAuthenticationAttribute(String key);

    /**
     * <p>addRole.</p>
     *
     * @param role a {@link String} object
     */
    void addRole(String role);

    /**
     * <p>addRoles.</p>
     *
     * @param roles a {@link Collection} object
     */
    void addRoles(Collection<String> roles);

    /**
     * <p>getRoles.</p>
     *
     * @return a {@link Set} object
     */
    Set<String> getRoles();

    /**
     * <p>isRemembered.</p>
     *
     * @return a boolean
     */
    boolean isRemembered();

    /**
     * <p>setRemembered.</p>
     *
     * @param rme a boolean
     * @return this profile
     */
    UserProfile setRemembered(boolean rme);

    /**
     * <p>getClientName.</p>
     *
     * @return a {@link String} object
     */
    String getClientName();

    /**
     * <p>setClientName.</p>
     *
     * @param clientName a {@link String} object
     * @return this profile
     */
    UserProfile setClientName(String clientName);

    /**
     * <p>getLinkedId.</p>
     *
     * @return a {@link String} object
     */
    String getLinkedId();

    /**
     * <p>setLinkedId.</p>
     *
     * @param linkedId a {@link String} object
     * @return this profile
     */
    UserProfile setLinkedId(String linkedId);

    /**
     * <p>isExpired.</p>
     *
     * @return a boolean
     */
    boolean isExpired();

    /**
     * <p>asPrincipal.</p>
     *
     * @return a {@link Principal} object
     */
    Principal asPrincipal();
}
