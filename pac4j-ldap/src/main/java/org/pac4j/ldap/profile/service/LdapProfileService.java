package org.pac4j.ldap.profile.service;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import lombok.val;
import org.ldaptive.*;
import org.ldaptive.auth.AuthenticationRequest;
import org.ldaptive.auth.AuthenticationResponse;
import org.ldaptive.auth.AuthenticationResultCode;
import org.ldaptive.auth.Authenticator;
import org.ldaptive.handler.ResultPredicate;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.UsernamePasswordCredentials;
import org.pac4j.core.exception.AccountNotFoundException;
import org.pac4j.core.exception.BadCredentialsException;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.profile.definition.CommonProfileDefinition;
import org.pac4j.core.profile.service.AbstractProfileService;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.core.util.serializer.JsonSerializer;
import org.pac4j.ldap.profile.LdapProfile;

import javax.naming.ldap.Rdn;

import java.util.*;

import static org.pac4j.core.util.CommonHelper.*;

/**
 * The LDAP profile service (which supersedes the LDAP authenticator).
 *
 * Notice that binary attributes are not supported.
 *
 * @author Jerome Leleu
 * @since 2.0.0
 */
@Getter
@Setter
@ToString(callSuper = true)
@Accessors(chain = true)
public class LdapProfileService extends AbstractProfileService<LdapProfile> {

    private Authenticator ldapAuthenticator;

    private ConnectionFactory connectionFactory;

    private String usersDn;

    /**
     * <p>Constructor for LdapProfileService.</p>
     */
    public LdapProfileService() {
        super.setSerializer(new JsonSerializer(LdapProfile.class));
    }

    /**
     * <p>Constructor for LdapProfileService.</p>
     *
     * @param ldapAuthenticator a {@link Authenticator} object
     */
    public LdapProfileService(final Authenticator ldapAuthenticator) {
        this();
        this.ldapAuthenticator = ldapAuthenticator;
    }

    /**
     * <p>Constructor for LdapProfileService.</p>
     *
     * @param connectionFactory a {@link ConnectionFactory} object
     * @param ldapAuthenticator a {@link Authenticator} object
     * @param usersDn a {@link String} object
     */
    public LdapProfileService(final ConnectionFactory connectionFactory, final Authenticator ldapAuthenticator, final String usersDn) {
        this(ldapAuthenticator);
        this.connectionFactory = connectionFactory;
        this.usersDn = usersDn;
    }

    /** {@inheritDoc} */
    @Override
    protected void internalInit(final boolean forceReinit) {
        assertNotNull("ldapAuthenticator", ldapAuthenticator);
        assertNotNull("connectionFactory", connectionFactory);
        assertNull("passwordEncoder", getPasswordEncoder());
        assertNotBlank("usersDn", usersDn);

        setProfileDefinitionIfUndefined(new CommonProfileDefinition(x -> new LdapProfile()));

        super.internalInit(forceReinit);
    }

    /** {@inheritDoc} */
    @Override
    protected void insert(final Map<String, Object> attributes) {
        attributes.put("objectClass", "person");
        val ldapEntry = LdapEntry.builder()
            .dn(getEntryId(attributes))
            .attributes(getLdapAttributes(attributes))
            .build();

        try {
            val add = new AddOperation(connectionFactory);
            add.setThrowCondition(ResultPredicate.NOT_SUCCESS);
            add.execute(new AddRequest(ldapEntry.getDn(), ldapEntry.getAttributes()));
        } catch (final LdapException e) {
            throw new TechnicalException(e);
        }
    }

    /**
     * <p>getEntryId.</p>
     *
     * @param attributes a {@link Map} object
     * @return a {@link String} object
     */
    protected String getEntryId(final Map<String, Object> attributes) {
        val id = String.valueOf(attributes.get(getIdAttribute()));
        return getEntryId(id);
    }

    /**
     * <p>getEntryId.</p>
     *
     * @param id a {@link String} object
     * @return a {@link String} object
     */
    protected String getEntryId(final String id) {
        return getIdAttribute() + "=" + Rdn.escapeValue(id) + "," + usersDn;
    }

    /**
     * <p>getLdapAttributes.</p>
     *
     * @param attributes a {@link Map} object
     * @return a {@link List} object
     */
    protected List<LdapAttribute> getLdapAttributes(final Map<String, Object> attributes) {
        List<LdapAttribute> ldapAttributes = new ArrayList<>();
        for (val entry : attributes.entrySet()) {
            val value = entry.getValue();
            if (value != null) {
                val key = entry.getKey();
                final LdapAttribute ldapAttribute;
                if (value instanceof List<?> list) {
                    ldapAttribute = new LdapAttribute(key, list.toArray(String[]::new));
                } else {
                    ldapAttribute = new LdapAttribute(key, value.toString());
                }
                ldapAttributes.add(ldapAttribute);
            }
        }
        return ldapAttributes;
    }

    /** {@inheritDoc} */
    @Override
    protected void update(final Map<String, Object> attributes) {
        try {
            val modify = new ModifyOperation(connectionFactory);
            modify.setThrowCondition(ResultPredicate.NOT_SUCCESS);
            val modifications = new ArrayList<AttributeModification>();
            for (val attribute : getLdapAttributes(attributes)) {
                modifications.add(new AttributeModification(AttributeModification.Type.REPLACE, attribute));
            }
            val dn = getEntryId(attributes);
            val clearLinkedId = attributes.containsKey(LINKEDID) && attributes.get(LINKEDID) == null;
            if (clearLinkedId) {
                modifications.add(new AttributeModification(AttributeModification.Type.REPLACE, new LdapAttribute(LINKEDID)));
            }
            try {
                modify.execute(new ModifyRequest(dn, modifications.toArray(AttributeModification[]::new)));
            } catch (final LdapException e) {
                if (!clearLinkedId || modifications.size() == 1 || e.getResultCode() != ResultCode.UNDEFINED_ATTRIBUTE_TYPE) {
                    throw e;
                }
                // LDAP rejected the entire update. Retry without clearing the optional linkedid attribute.
                modifications.removeLast();
                modify.execute(new ModifyRequest(dn, modifications.toArray(AttributeModification[]::new)));
            }
        } catch (final LdapException e) {
            throw new TechnicalException(e);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void deleteById(final String id) {
        try {
            val delete = new DeleteOperation(connectionFactory);
            delete.setThrowCondition(ResultPredicate.NOT_SUCCESS);
            delete.execute(new DeleteRequest(getEntryId(id)));
        } catch (final LdapException e) {
            throw new TechnicalException(e);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected List<Map<String, Object>> read(final List<String> names, final String key, final String value) {
        List<Map<String, Object>> listAttributes = new ArrayList<>();
        try {
            val search = new SearchOperation(connectionFactory);
            search.setThrowCondition(ResultPredicate.NOT_SUCCESS);
            val filter = new FilterTemplate();
            filter.setFilter(key + "={0}");
            filter.setParameter(0, value);
            val request = new SearchRequest(usersDn, filter);
            request.setReturnAttributes(names.toArray(new String[names.size()]));
            val result = search.execute(request);
            for (val entry : result.getEntries()) {
                listAttributes.add(getAttributesFromEntry(entry));
            }
        } catch (final LdapException e) {
            throw new TechnicalException(e);
        }
        return listAttributes;
    }

    /**
     * <p>getAttributesFromEntry.</p>
     *
     * @param entry a {@link LdapEntry} object
     * @return a {@link Map} object
     */
    protected Map<String, Object> getAttributesFromEntry(final LdapEntry entry) {
        Map<String, Object> attributes = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (val attribute : entry.getAttributes()) {
            val name = attribute.getName();
            if (attribute.size() > 1) {
                attributes.put(name, attribute.getStringValues());
            } else {
                attributes.put(name, attribute.getStringValue());
            }
        }
        return attributes;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Credentials> validate(final CallContext ctx, final Credentials cred) {
        init();

        val credentials = (UsernamePasswordCredentials) cred;
        val username = credentials.getUsername();
        val password = credentials.getPassword();
        checkCredentialNotBlank(Pac4jConstants.USERNAME, username);
        checkCredentialNotBlank(Pac4jConstants.PASSWORD, password);
        final AuthenticationResponse response;
        try {
            logger.debug("Attempting LDAP authentication for: {}", credentials);
            val attributesToRead = defineAttributesToRead();
            val request = new AuthenticationRequest(username, new Credential(password),
                    attributesToRead.toArray(new String[attributesToRead.size()]));
            response = this.ldapAuthenticator.authenticate(request);
        } catch (final LdapException e) {
            throw new TechnicalException("Unexpected LDAP error", e);
        }
        logger.debug("LDAP response: {}", response);

        if (response.isSuccess()) {
            val entry = response.getLdapEntry();
            List<Map<String, Object>> listAttributes = new ArrayList<>();
            listAttributes.add(getAttributesFromEntry(entry));
            val profile = convertAttributesToProfile(listAttributes, username);
            credentials.setUserProfile(profile);
            return Optional.of(credentials);
        }

        if (AuthenticationResultCode.DN_RESOLUTION_FAILURE == response.getAuthenticationResultCode()) {
            throw new AccountNotFoundException(username + " not found");
        }
        throw new BadCredentialsException("Invalid credentials for: " + username);
    }
}
