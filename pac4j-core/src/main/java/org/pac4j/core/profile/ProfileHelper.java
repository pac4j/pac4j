package org.pac4j.core.profile;

import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.core.util.Pac4jConstants;

import java.lang.reflect.InvocationTargetException;
import java.util.*;

/**
 * This class is an helper for profiles.
 *
 * @author Jerome Leleu
 * @since 1.1.0
 */
public final class ProfileHelper {

    private static List<String> profileClassPrefixes = List.of("org.pac4j.");

    private ProfileHelper() {}

    /**
     * Indicate if the user identifier matches this kind of profile.
     *
     * @param id user identifier
     * @param clazz profile class
     * @return if the user identifier matches this kind of profile
     */
    public static boolean isTypedIdOf(final String id, final Class<? extends UserProfile> clazz) {
        return clazz != null && clazz.getName().equals(getProfileClassNameFromId(id));
    }

    /**
     * Extract the profile class name from a typed or full identifier.
     *
     * @param id the identifier
     * @return the class name, or null if the identifier has no type separator
     */
    public static String getProfileClassNameFromId(final String id) {
        if (id == null || !id.contains(Pac4jConstants.TYPED_ID_SEPARATOR)) {
            return null;
        }
        val prefix = StringUtils.substringBefore(id, Pac4jConstants.TYPED_ID_SEPARATOR);
        return StringUtils.substringBefore(prefix, Pac4jConstants.FULL_ID_CLIENT_SEPARATOR);
    }

    /**
     * Build a profile by its class name.
     *
     * @param completeName the class name
     * @return the built user profile
     */
    public static UserProfile buildUserProfileByClassCompleteName(final String completeName) {
        try {
            val constructor = CommonHelper.getConstructor(completeName);
            return (UserProfile) constructor.newInstance();
        } catch (final ClassNotFoundException | NoSuchMethodException | IllegalAccessException | InvocationTargetException
                 | InstantiationException e) {
            throw new TechnicalException(e);
        }
    }

    /**
     * Copy a profile, so that its client name, roles and attributes can be changed without altering the original.
     *
     * @param profile the profile to copy
     * @return the copy, or the same profile if it does not inherit from {@link BasicUserProfile}
     */
    public static UserProfile copy(final UserProfile profile) {
        return profile instanceof BasicUserProfile basicProfile ? basicProfile.clone() : profile;
    }

    /**
     * Flat the list of profiles into a single optional profile (skip any anonymous profile unless it's the only one).
     *
     * @param profiles the list of profiles
     * @param <U> the kind of profile
     * @return the (optional) profile
     */
    public static <U extends UserProfile> Optional<U> flatIntoOneProfile(final Collection<U> profiles) {
        val profile = profiles.stream().filter(p -> p != null && !(p instanceof AnonymousProfile)).findFirst();
        if (profile.isPresent()) {
            return profile;
        } else {
            return profiles.stream().filter(Objects::nonNull).findFirst();
        }
    }

    /**
     * Flat the map of profiles into a list of profiles.
     *
     * @param profiles the map of profiles
     * @param <U> the kind of profile
     * @return the list of profiles
     */
    public static <U extends UserProfile> List<U> flatIntoAProfileList(final Map<String, U> profiles) {
        return new ArrayList<>(profiles.values());
    }

    /**
     * Sanitize into a string identifier.
     *
     * @param id the identifier object
     * @return the sanitized identifier
     */
    public static String sanitizeIdentifier(final Object id) {
        if (id != null) {
            var sId = id.toString();
            val profileClass = getProfileClassNameFromId(sId);
            if (profileClass != null) {
                for (val profileClassPrefix : getProfileClassPrefixes()) {
                    if (profileClass.startsWith(profileClassPrefix)) {
                        return StringUtils.substringAfter(sId, Pac4jConstants.TYPED_ID_SEPARATOR);
                    }
                }
            }
            return sId;
        }
        return null;
    }

    /**
     * <p>Getter for the field <code>profileClassPrefixes</code>.</p>
     *
     * @return a {@link List} object
     */
    public static List<String> getProfileClassPrefixes() {
        return profileClassPrefixes;
    }

    /**
     * <p>Setter for the field <code>profileClassPrefixes</code>.</p>
     *
     * @param profileClassPrefixes a {@link List} object
     */
    public static void setProfileClassPrefixes(final List<String> profileClassPrefixes) {
        CommonHelper.assertNotNull("profileClassPrefixes", profileClassPrefixes);
        ProfileHelper.profileClassPrefixes = profileClassPrefixes;
    }
}
