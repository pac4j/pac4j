package org.pac4j.core.profile.service;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.UsernamePasswordCredentials;
import org.pac4j.core.credentials.authenticator.Authenticator;
import org.pac4j.core.credentials.password.PasswordEncoder;
import org.pac4j.core.exception.AccountNotFoundException;
import org.pac4j.core.exception.BadCredentialsException;
import org.pac4j.core.exception.MultipleAccountsFoundException;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.profile.CommonProfile;
import org.pac4j.core.profile.ProfileHelper;
import org.pac4j.core.profile.definition.ProfileDefinitionAware;
import org.pac4j.core.util.serializer.JsonSerializer;
import org.pac4j.core.util.serializer.Serializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

import static org.pac4j.core.util.CommonHelper.assertNotBlank;
import static org.pac4j.core.util.CommonHelper.assertNotNull;
import static org.pac4j.core.util.Pac4jConstants.PASSWORD;
import static org.pac4j.core.util.Pac4jConstants.USERNAME;

/**
 * Abstract implementation of the {@link ProfileService} for the storage: LDAP, SQL and MongoDB.
 *
 * @author Jerome Leleu
 * @since 2.0.0
 */
@SuppressWarnings("PMD.TooManyStaticImports")
@Accessors(chain = true)
public abstract class AbstractProfileService<U extends CommonProfile> extends ProfileDefinitionAware
        implements ProfileService<U>, Authenticator {

    /** Constant <code>ID="id"</code> */
    public static final String ID = "id";

    /** Constant <code>LINKEDID="linkedid"</code> */
    public static final String LINKEDID = "linkedid";

    /** Constant <code>SERIALIZED_PROFILE="serializedprofile"</code> */
    public static final String SERIALIZED_PROFILE = "serializedprofile";

    protected final Logger logger = LoggerFactory.getLogger(getClass());

    @Setter
    @Getter
    private String usernameAttribute = USERNAME;
    @Setter
    @Getter
    private String passwordAttribute = PASSWORD;
    @Setter
    @Getter
    private String idAttribute = ID;

    @Setter
    @Getter
    private PasswordEncoder passwordEncoder;

    @Setter
    @Getter
    private Serializer serializer = new JsonSerializer();

    /** {@inheritDoc} */
    @Override
    protected void internalInit(final boolean forceReinit) {
        assertNotNull("profileDefinition", getProfileDefinition());
        assertNotBlank("usernameAttribute", this.usernameAttribute);
        assertNotBlank("passwordAttribute", this.passwordAttribute);
        assertNotBlank("idAttribute", this.idAttribute);
        assertNotNull("serializer", serializer);
    }

    /** {@inheritDoc} */
    @Override
    public void create(final U profile, final String password) {
        init();

        assertNotNull("profile", profile);
        assertNotBlank(PASSWORD, password);
        assertNotBlank(ID, profile.getId());
        assertNotBlank(USERNAME, profile.getUsername());

        val attributes = convertProfileAndPasswordToAttributes(profile, password);
        insert(attributes);
    }

    /** {@inheritDoc} */
    @Override
    public void update(final U profile, final String password) {
        init();

        assertNotNull("profile", profile);
        assertNotBlank(ID, profile.getId());
        assertNotBlank(USERNAME, profile.getUsername());

        val attributes = convertProfileAndPasswordToAttributes(profile, password);
        update(attributes);
    }

    /** {@inheritDoc} */
    @Override
    public void remove(final U profile) {
        init();

        assertNotNull("profile", profile);

        removeById(profile.getId());
    }

    /** {@inheritDoc} */
    @Override
    public void removeById(final String id) {
        init();

        assertNotBlank(ID, id);

        deleteById(id);
    }

    /**
     * Convert a profile and a password into a map of attributes for the storage.
     *
     * @param profile the profile
     * @param password the password
     * @return the attributes
     */
    protected Map<String, Object> convertProfileAndPasswordToAttributes(final U profile, final String password) {
        Map<String, Object> storageAttributes = new HashMap<>();
        storageAttributes.put(getIdAttribute(), profile.getId());
        storageAttributes.put(LINKEDID, profile.getLinkedId());
        storageAttributes.put(getUsernameAttribute(), profile.getUsername());
        // if a password has been provided, encode it
        if (StringUtils.isNotBlank(password)) {
            final String encodedPassword;
            // encode password if we have a passwordEncoder (MongoDB, SQL but not for LDAP)
            if (passwordEncoder != null) {
                encodedPassword = passwordEncoder.encode(password);
            } else {
                encodedPassword = password;
            }
            storageAttributes.put(getPasswordAttribute(), encodedPassword);
        }
        val serializedProfile = serializer.serializeToString(profile);
        if (serializedProfile == null) {
            throw new TechnicalException("Could not serialize profile.");
        }
        storageAttributes.put(SERIALIZED_PROFILE, serializedProfile);
        return storageAttributes;
    }

    /**
     * Insert the attributes in the storage.
     *
     * @param attributes the attributes
     */
    protected abstract void insert(final Map<String, Object> attributes);

    /**
     * Update the attributes in the storage.
     *
     * @param attributes the attributes
     */
    protected abstract void update(final Map<String, Object> attributes);

    /**
     * Delete a profile by its identifier in the storage.
     *
     * @param id the identifier
     */
    protected abstract void deleteById(final String id);

    /** {@inheritDoc} */
    @Override
    public U findById(final String id) {
        init();

        assertNotBlank(getIdAttribute(), id);

        val listAttributes = read(defineAttributesToRead(), getIdAttribute(), id);
        return convertAttributesToProfile(listAttributes, null);
    }

    /** {@inheritDoc} */
    @Override
    public U findByLinkedId(final String linkedId) {
        init();

        assertNotBlank(LINKEDID, linkedId);

        val listAttributes = read(defineAttributesToRead(), LINKEDID, linkedId);
        return convertAttributesToProfile(listAttributes, null);
    }

    /**
     * Define the attributes to read in the storage.
     *
     * @return the attributes
     */
    protected List<String> defineAttributesToRead() {
        List<String> names = new ArrayList<>();
        names.add(getIdAttribute());
        names.add(LINKEDID);
        names.add(SERIALIZED_PROFILE);
        return names;
    }

    /**
     * Convert the list of map of attributes from the storage into a profile.
     *
     * @param listStorageAttributes the list of map of attributes
     * @param username the username used for login
     * @return the profile
     */
    protected U convertAttributesToProfile(final List<Map<String, Object>> listStorageAttributes, final String username) {
        if (listStorageAttributes == null || listStorageAttributes.size() == 0) {
            return null;
        }
        val storageAttributes = listStorageAttributes.get(0);

        val linkedId = (String) storageAttributes.get(LINKEDID);
        val serializedProfile = (String) storageAttributes.get(SERIALIZED_PROFILE);
        if (serializedProfile == null) {
            throw new TechnicalException("Missing serializedprofile. Migrate legacy profiles before upgrading to v7.");
        }
        val profile = (U) serializer.deserializeFromString(serializedProfile);
        if (profile == null) {
            throw new TechnicalException("Could not deserialize serializedprofile.");
        }
        val id = storageAttributes.get(getIdAttribute());
        if (StringUtils.isBlank(profile.getId()) && id != null) {
            profile.setId(ProfileHelper.sanitizeIdentifier(id));
        }
        if (StringUtils.isBlank(profile.getLinkedId()) && StringUtils.isNotBlank(linkedId)) {
            profile.setLinkedId(linkedId);
        }
        return profile;
    }

    /**
     * Read the list of defined attributes in the storage for key=value query.
     *
     * @param names the attribute names to read
     * @param key the key for the query
     * @param value the value for the query
     * @return the list of map of attributes
     */
    protected abstract List<Map<String, Object>> read(final List<String> names, final String key, final String value);

    /** {@inheritDoc} */
    @Override
    public Optional<Credentials> validate(final CallContext ctx, Credentials cred) {
        init();

        assertNotNull("credentials", cred);
        val credentials = (UsernamePasswordCredentials) cred;
        val username = credentials.getUsername();
        val password = credentials.getPassword();
        checkCredentialNotBlank(USERNAME, username);
        checkCredentialNotBlank(PASSWORD, password);

        val attributesToRead = defineAttributesToRead();
        // + password to check
        attributesToRead.add(getPasswordAttribute());

        try {
            val listAttributes = read(attributesToRead, getUsernameAttribute(), username);
            if (listAttributes == null || listAttributes.isEmpty()) {
                throw new AccountNotFoundException("No account found for: " + username);
            } else if (listAttributes.size() > 1) {
                throw new MultipleAccountsFoundException("Too many accounts found for: " + username);
            } else {
                val retrievedPassword = (String) listAttributes.get(0).get(getPasswordAttribute());
                // check password
                if (!passwordEncoder.matches(password, retrievedPassword)) {
                    throw new BadCredentialsException("Bad credentials for: " + username);
                } else {
                    val profile = convertAttributesToProfile(listAttributes, null);
                    credentials.setUserProfile(profile);
                }
            }

        } catch (final TechnicalException e) {
            logger.debug("Authentication error", e);
            throw e;
        }

        return Optional.of(cred);
    }

    /**
     * Check a value provided by the user: a blank one is an authentication failure, not a technical error.
     *
     * @param name the name of the value
     * @param value the value to check
     */
    protected static void checkCredentialNotBlank(final String name, final String value) {
        if (StringUtils.isBlank(value)) {
            throw new BadCredentialsException(name + " cannot be blank");
        }
    }
}
