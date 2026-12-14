package org.pac4j.http.client.direct;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import lombok.val;
import org.pac4j.core.client.DirectClient;
import org.pac4j.core.credentials.authenticator.Authenticator;
import org.pac4j.core.credentials.extractor.HeaderExtractor;
import org.pac4j.core.profile.creator.ProfileCreator;
import org.pac4j.core.util.Announcement;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.core.util.Pac4jConstants;

/**
 * <p>This class is the client to authenticate users directly based on a provided header.</p>
 *
 * @author Jerome Leleu
 * @since 1.8.0
 */
@Getter
@Setter
@ToString
@Accessors(chain = true)
public class HeaderClient extends DirectClient {

    private static final Announcement ANNOUNCE_TOKEN_VALIDATION = new Announcement(
        "HeaderClient uses Authenticator.ALWAYS_VALIDATE, which accepts every extracted token. "
            + "The ProfileCreator must validate the token before returning a profile.");

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @ToString.Exclude
    private HeaderExtractor defaultExtractor;

    private String headerName = Pac4jConstants.EMPTY_STRING;

    private String prefixHeader = Pac4jConstants.EMPTY_STRING;

    /**
     * <p>Constructor for HeaderClient.</p>
     */
    public HeaderClient() {}

    /**
     * <p>Constructor for HeaderClient.</p>
     *
     * @param headerName a {@link String} object
     * @param tokenAuthenticator a {@link Authenticator} object
     */
    public HeaderClient(final String headerName, final Authenticator tokenAuthenticator) {
        this.headerName = headerName;
        setAuthenticatorIfUndefined(tokenAuthenticator);
    }

    /**
     * <p>Constructor for HeaderClient.</p>
     *
     * @param headerName a {@link String} object
     * @param prefixHeader a {@link String} object
     * @param tokenAuthenticator a {@link Authenticator} object
     */
    public HeaderClient(final String headerName, final String prefixHeader,
                        final Authenticator tokenAuthenticator) {
        this.headerName = headerName;
        this.prefixHeader = prefixHeader;
        setAuthenticatorIfUndefined(tokenAuthenticator);
    }

    /**
     * <p>Constructor for HeaderClient.</p>
     *
     * @param headerName a {@link String} object
     * @param tokenAuthenticator a {@link Authenticator} object
     * @param profileCreator a {@link ProfileCreator} object
     */
    public HeaderClient(final String headerName, final Authenticator tokenAuthenticator,
                        final ProfileCreator profileCreator) {
        this.headerName = headerName;
        setAuthenticatorIfUndefined(tokenAuthenticator);
        setProfileCreatorIfUndefined(profileCreator);
    }

    /**
     * <p>Constructor for HeaderClient.</p>
     *
     * @param headerName a {@link String} object
     * @param profileCreator validates the token and creates the profile
     */
    public HeaderClient(final String headerName, final ProfileCreator profileCreator) {
        this.headerName = headerName;
        setAuthenticatorIfUndefined(Authenticator.ALWAYS_VALIDATE);
        setProfileCreatorIfUndefined(profileCreator);
    }

    /**
     * <p>Constructor for HeaderClient.</p>
     *
     * @param headerName a {@link String} object
     * @param prefixHeader a {@link String} object
     * @param tokenAuthenticator a {@link Authenticator} object
     * @param profileCreator a {@link ProfileCreator} object
     */
    public HeaderClient(final String headerName, final String prefixHeader,
                        final Authenticator tokenAuthenticator, final ProfileCreator profileCreator) {
        this.headerName = headerName;
        this.prefixHeader = prefixHeader;
        setAuthenticatorIfUndefined(tokenAuthenticator);
        setProfileCreatorIfUndefined(profileCreator);
    }

    /**
     * <p>Constructor for HeaderClient.</p>
     *
     * @param headerName a {@link String} object
     * @param prefixHeader a {@link String} object
     * @param profileCreator validates the token and creates the profile
     */
    public HeaderClient(final String headerName, final String prefixHeader, final ProfileCreator profileCreator) {
        this.headerName = headerName;
        this.prefixHeader = prefixHeader;
        setAuthenticatorIfUndefined(Authenticator.ALWAYS_VALIDATE);
        setProfileCreatorIfUndefined(profileCreator);
    }

    /** {@inheritDoc} */
    @Override
    protected void internalInit(final boolean forceReinit) {
        if (getCredentialsExtractor() == null || getCredentialsExtractor() == defaultExtractor) {
            CommonHelper.assertNotBlank("headerName", this.headerName);
            CommonHelper.assertNotNull("prefixHeader", this.prefixHeader);

            if (getCredentialsExtractor() == null) {
                defaultExtractor = new HeaderExtractor(headerName, prefixHeader);
                setCredentialsExtractorIfUndefined(defaultExtractor);
            } else {
                val trimValue = defaultExtractor.isTrimValue();
                defaultExtractor = new HeaderExtractor(headerName, prefixHeader);
                defaultExtractor.setTrimValue(trimValue);
                setCredentialsExtractor(defaultExtractor);
            }
        }
        if (getAuthenticator() == Authenticator.ALWAYS_VALIDATE) {
            ANNOUNCE_TOKEN_VALIDATION.announce();
        }
    }
}
