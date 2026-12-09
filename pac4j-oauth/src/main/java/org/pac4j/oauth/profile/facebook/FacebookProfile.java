package org.pac4j.oauth.profile.facebook;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.val;
import org.pac4j.core.profile.Gender;
import org.pac4j.core.profile.converter.Converters;
import org.pac4j.core.profile.definition.CommonProfileDefinition;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.oauth.profile.OAuth20Profile;

import java.io.Serial;
import java.net.URI;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * <p>This class is the user profile for Facebook with appropriate getters.</p>
 * <p>It is returned by the {@link org.pac4j.oauth.client.FacebookClient}.</p>
 *
 * @author Jerome Leleu
 * @since 1.1.0
 */
@SuppressWarnings("unchecked")
@JsonIgnoreProperties(value = {"middleName", "languages", "thirdPartyId", "timezone", "updateTime", "verified", "about", "birthday",
    "education", "hometown", "interestedIn", "locationObject", "political", "favoriteAthletes", "favoriteTeams", "quotes",
    "relationshipStatus", "religion", "significantOther", "website", "work", "friends", "movies", "music", "books", "likes",
    "albums", "events", "groups", "musicListens", "picture"}, allowGetters = true)
public class FacebookProfile extends OAuth20Profile {

    @Serial
    private static final long serialVersionUID = 6339376303764855109L;

    private static final FacebookProfileDefinition DEFINITION = new FacebookProfileDefinition();

    // JSON persistence restores nested profile attributes as maps and lists of maps.
    private <T> T getStructuredAttribute(final String name) {
        return (T) DEFINITION.getConverters().get(name).convert(getAttribute(name));
    }

    /** {@inheritDoc} */
    @Override
    public Gender getGender() {
        val gender = getAttribute(CommonProfileDefinition.GENDER);
        return gender instanceof String ? (Gender) Converters.GENDER.convert(gender) : super.getGender();
    }

    /** {@inheritDoc} */
    @Override
    public Locale getLocale() {
        return (Locale) Converters.LOCALE.convert(getAttribute(CommonProfileDefinition.LOCALE));
    }

    /** {@inheritDoc} */
    @Override
    public String getFamilyName() {
        return (String) getAttribute(FacebookProfileDefinition.LAST_NAME);
    }

    /** {@inheritDoc} */
    @Override
    public String getDisplayName() {
        return (String) getAttribute(FacebookProfileDefinition.NAME);
    }

    /** {@inheritDoc} */
    @Override
    public URI getPictureUrl() {
        val picture = getPicture();
        if (picture != null && picture.getUrl() != null) {
            return CommonHelper.asURI(picture.getUrl());
        }
        return null;
    }

    /** {@inheritDoc} */
    @Override
    public URI getProfileUrl() {
        return (URI) Converters.URL.convert(getAttribute(FacebookProfileDefinition.LINK));
    }

    /** {@inheritDoc} */
    @Override
    public String getLocation() {
        val location = getLocationObject();
        if (location != null) {
            return location.getName();
        }
        return null;
    }

    /**
     * <p>getMiddleName.</p>
     *
     * @return a {@link String} object
     */
    public String getMiddleName() {
        return (String) getAttribute(FacebookProfileDefinition.MIDDLE_NAME);
    }

    /**
     * <p>getLanguages.</p>
     *
     * @return a {@link List} object
     */
    public List<FacebookObject> getLanguages() {
        return getStructuredAttribute(FacebookProfileDefinition.LANGUAGES);
    }

    /**
     * <p>getThirdPartyId.</p>
     *
     * @return a {@link String} object
     */
    public String getThirdPartyId() {
        return (String) getAttribute(FacebookProfileDefinition.THIRD_PARTY_ID);
    }

    /**
     * <p>getTimezone.</p>
     *
     * @return a {@link Integer} object
     */
    public Integer getTimezone() {
        return (Integer) getAttribute(FacebookProfileDefinition.TIMEZONE);
    }

    /**
     * <p>getUpdateTime.</p>
     *
     * @return a {@link Date} object
     */
    public Date getUpdateTime() {
        return getAttributeAsDate(FacebookProfileDefinition.UPDATED_TIME);
    }

    /**
     * <p>getVerified.</p>
     *
     * @return a {@link Boolean} object
     */
    public Boolean getVerified() {
        return (Boolean) getAttribute(FacebookProfileDefinition.VERIFIED);
    }

    /**
     * <p>getAbout.</p>
     *
     * @return a {@link String} object
     */
    public String getAbout() {
        return (String) getAttribute(FacebookProfileDefinition.ABOUT);
    }

    /**
     * <p>getBirthday.</p>
     *
     * @return a {@link Date} object
     */
    public Date getBirthday() {
        return getAttributeAsDate(FacebookProfileDefinition.BIRTHDAY);
    }

    /**
     * <p>getEducation.</p>
     *
     * @return a {@link List} object
     */
    public List<FacebookEducation> getEducation() {
        return getStructuredAttribute(FacebookProfileDefinition.EDUCATION);
    }

    /**
     * <p>getHometown.</p>
     *
     * @return a {@link FacebookObject} object
     */
    public FacebookObject getHometown() {
        return getStructuredAttribute(FacebookProfileDefinition.HOMETOWN);
    }

    /**
     * <p>getInterestedIn.</p>
     *
     * @return a {@link List} object
     */
    public List<String> getInterestedIn() {
        return (List<String>) getAttribute(FacebookProfileDefinition.INTERESTED_IN);
    }

    /**
     * <p>getLocationObject.</p>
     *
     * @return a {@link FacebookObject} object
     */
    public FacebookObject getLocationObject() {
        return getStructuredAttribute(FacebookProfileDefinition.LOCATION);
    }

    /**
     * <p>getPolitical.</p>
     *
     * @return a {@link String} object
     */
    public String getPolitical() {
        return (String) getAttribute(FacebookProfileDefinition.POLITICAL);
    }

    /**
     * <p>getFavoriteAthletes.</p>
     *
     * @return a {@link List} object
     */
    public List<FacebookObject> getFavoriteAthletes() {
        return getStructuredAttribute(FacebookProfileDefinition.FAVORITE_ATHLETES);
    }

    /**
     * <p>getFavoriteTeams.</p>
     *
     * @return a {@link List} object
     */
    public List<FacebookObject> getFavoriteTeams() {
        return getStructuredAttribute(FacebookProfileDefinition.FAVORITE_TEAMS);
    }

    /**
     * <p>getQuotes.</p>
     *
     * @return a {@link String} object
     */
    public String getQuotes() {
        return (String) getAttribute(FacebookProfileDefinition.QUOTES);
    }

    /**
     * <p>getRelationshipStatus.</p>
     *
     * @return a {@link FacebookRelationshipStatus} object
     */
    public FacebookRelationshipStatus getRelationshipStatus() {
        val status = getAttribute(FacebookProfileDefinition.RELATIONSHIP_STATUS);
        return status instanceof String name ? FacebookRelationshipStatus.valueOf(name) : (FacebookRelationshipStatus) status;
    }

    /**
     * <p>getReligion.</p>
     *
     * @return a {@link String} object
     */
    public String getReligion() {
        return (String) getAttribute(FacebookProfileDefinition.RELIGION);
    }

    /**
     * <p>getSignificantOther.</p>
     *
     * @return a {@link FacebookObject} object
     */
    public FacebookObject getSignificantOther() {
        return getStructuredAttribute(FacebookProfileDefinition.SIGNIFICANT_OTHER);
    }

    /**
     * <p>getWebsite.</p>
     *
     * @return a {@link String} object
     */
    public String getWebsite() {
        return (String) getAttribute(FacebookProfileDefinition.WEBSITE);
    }

    /**
     * <p>getWork.</p>
     *
     * @return a {@link List} object
     */
    public List<FacebookWork> getWork() {
        return getStructuredAttribute(FacebookProfileDefinition.WORK);
    }

    /**
     * <p>getFriends.</p>
     *
     * @return a {@link List} object
     */
    public List<FacebookObject> getFriends() {
        return getStructuredAttribute(FacebookProfileDefinition.FRIENDS);
    }

    /**
     * <p>getMovies.</p>
     *
     * @return a {@link List} object
     */
    public List<FacebookInfo> getMovies() {
        return getStructuredAttribute(FacebookProfileDefinition.MOVIES);
    }

    /**
     * <p>getMusic.</p>
     *
     * @return a {@link List} object
     */
    public List<FacebookInfo> getMusic() {
        return getStructuredAttribute(FacebookProfileDefinition.MUSIC);
    }

    /**
     * <p>getBooks.</p>
     *
     * @return a {@link List} object
     */
    public List<FacebookInfo> getBooks() {
        return getStructuredAttribute(FacebookProfileDefinition.BOOKS);
    }

    /**
     * <p>getLikes.</p>
     *
     * @return a {@link List} object
     */
    public List<FacebookInfo> getLikes() {
        return getStructuredAttribute(FacebookProfileDefinition.LIKES);
    }

    /**
     * <p>getAlbums.</p>
     *
     * @return a {@link List} object
     */
    public List<FacebookPhoto> getAlbums() {
        return getStructuredAttribute(FacebookProfileDefinition.ALBUMS);
    }

    /**
     * <p>getEvents.</p>
     *
     * @return a {@link List} object
     */
    public List<FacebookEvent> getEvents() {
        return getStructuredAttribute(FacebookProfileDefinition.EVENTS);
    }

    /**
     * <p>getGroups.</p>
     *
     * @return a {@link List} object
     */
    public List<FacebookGroup> getGroups() {
        return getStructuredAttribute(FacebookProfileDefinition.GROUPS);
    }

    /**
     * <p>getMusicListens.</p>
     *
     * @return a {@link List} object
     */
    public List<FacebookMusicListen> getMusicListens() {
        return getStructuredAttribute(FacebookProfileDefinition.MUSIC_LISTENS);
    }

    /**
     * <p>getPicture.</p>
     *
     * @return a {@link FacebookPicture} object
     */
    public FacebookPicture getPicture() {
        return getStructuredAttribute(FacebookProfileDefinition.PICTURE);
    }
}
