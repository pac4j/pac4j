package org.pac4j.http.client.direct;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.pac4j.core.client.DirectClient;
import org.pac4j.core.credentials.authenticator.Authenticator;
import org.pac4j.core.credentials.extractor.ParameterExtractor;
import org.pac4j.core.profile.creator.ProfileCreator;
import org.pac4j.core.util.Announcement;
import org.pac4j.core.util.Pac4jConstants;

import static org.pac4j.core.util.CommonHelper.assertNotBlank;

/**
 * <p>This class is the client to authenticate users directly based on a provided parameter (in a GET and/or POST request).</p>
 *
 * @author Jerome Leleu
 * @since 1.8.0
 */
@Getter
@Setter
@ToString
@Accessors(chain = true)
public class ParameterClient extends DirectClient {

    private static final Announcement ANNOUNCE_TOKEN_VALIDATION = new Announcement(
        "ParameterClient uses Authenticator.ALWAYS_VALIDATE, which accepts every extracted token. "
            + "The ProfileCreator must validate the token before returning a profile.");

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @ToString.Exclude
    private ParameterExtractor defaultExtractor;

    private String parameterName = Pac4jConstants.EMPTY_STRING;

    private boolean supportGetRequest = false;

    private boolean supportPostRequest = true;

    /**
     * <p>Constructor for ParameterClient.</p>
     */
    public ParameterClient() {}

    /**
     * <p>Constructor for ParameterClient.</p>
     *
     * @param parameterName a {@link String} object
     * @param tokenAuthenticator a {@link Authenticator} object
     */
    public ParameterClient(final String parameterName, final Authenticator tokenAuthenticator) {
        this.parameterName = parameterName;
        setAuthenticatorIfUndefined(tokenAuthenticator);
    }

    /**
     * <p>Constructor for ParameterClient.</p>
     *
     * @param parameterName a {@link String} object
     * @param profileCreator validates the token and creates the profile
     */
    public ParameterClient(final String parameterName,
                           final ProfileCreator profileCreator) {
        this.parameterName = parameterName;
        setAuthenticatorIfUndefined(Authenticator.ALWAYS_VALIDATE);
        setProfileCreatorIfUndefined(profileCreator);
    }

    /**
     * <p>Constructor for ParameterClient.</p>
     *
     * @param parameterName a {@link String} object
     * @param tokenAuthenticator a {@link Authenticator} object
     * @param profileCreator a {@link ProfileCreator} object
     */
    public ParameterClient(final String parameterName,
                           final Authenticator tokenAuthenticator,
                           final ProfileCreator profileCreator) {
        this.parameterName = parameterName;
        setAuthenticatorIfUndefined(tokenAuthenticator);
        setProfileCreatorIfUndefined(profileCreator);
    }


    /** {@inheritDoc} */
    @Override
    protected void internalInit(final boolean forceReinit) {
        assertNotBlank("parameterName", this.parameterName);

        if (getAuthenticator() == Authenticator.ALWAYS_VALIDATE) {
            ANNOUNCE_TOKEN_VALIDATION.announce();
        }
        if (getCredentialsExtractor() == null) {
            defaultExtractor = new ParameterExtractor(parameterName, supportGetRequest, supportPostRequest);
            setCredentialsExtractorIfUndefined(defaultExtractor);
        } else if (getCredentialsExtractor() == defaultExtractor) {
            defaultExtractor = new ParameterExtractor(parameterName, supportGetRequest, supportPostRequest);
            setCredentialsExtractor(defaultExtractor);
        }
    }
}
