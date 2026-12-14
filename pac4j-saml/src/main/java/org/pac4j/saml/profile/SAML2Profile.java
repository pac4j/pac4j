package org.pac4j.saml.profile;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.deser.std.UntypedObjectDeserializer;
import lombok.ToString;
import lombok.val;
import org.pac4j.core.profile.CommonProfile;
import org.pac4j.saml.credentials.authenticator.SAML2Authenticator;

import java.io.IOException;
import java.io.Serial;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

/**
 * <p>This class is the user profile for sites using SAML2 protocol.</p>
 * <p>It is returned by the {@link org.pac4j.saml.client.SAML2Client}.</p>
 *
 * @author Michael Remond
 * @author Misagh Moayyed
 * @author Ruochao Zheng
 * @version 1.5.0
 */
@ToString(callSuper = true)
public class SAML2Profile extends CommonProfile {

    @Serial
    private static final long serialVersionUID = -7811733390277407623L;

    /**
     * <p>Constructor for SAML2Profile.</p>
     */
    public SAML2Profile() {
        //default constructor
    }

    /**
     * Create a profile with possibility to merge attributes with the same name and collection-type values.
     * In SAML2 it's very important to get full collection of roles which are received in separate single-element collections.
     * <p>
     * In order to use it you may initialize the client in the following way: <br>
     * <pre>
     * SAML2Client client = new SAML2Client();
     * SAML2ClientConfiguration config = new SAML2ClientConfiguration();
     * SAML2Authenticator authenticator = new SAML2Authenticator(config.getAttributeAsId());
     * boolean canMergeAttributes = true;
     * authenticator.setProfileDefinition(new CommonProfileDefinition&lt;&gt;(x &rarr; new SAML2Profile(canMergeAttributes)));
     * client.setAuthenticator(authenticator);
     * </pre>
     *
     * @param canMergeAttributes if true - merge attributes with the same name and collection-type values, if false - overwrite them.
     * @since 3.1.0
     */
    public SAML2Profile(final boolean canMergeAttributes) {
        super(canMergeAttributes);
    }

    @Override
    @JsonProperty("attributes")
    @JsonDeserialize(contentUsing = SamlAttributeDeserializer.class)
    public Map<String, Object> getAttributes() {
        return super.getAttributes();
    }

    @Override
    @JsonProperty("authenticationAttributes")
    @JsonDeserialize(contentUsing = SamlAttributeDeserializer.class)
    public Map<String, Object> getAuthenticationAttributes() {
        return super.getAuthenticationAttributes();
    }

    private static final class SamlAttributeDeserializer extends UntypedObjectDeserializer {
        @Serial
        private static final long serialVersionUID = 1L;

        private SamlAttributeDeserializer() {
            super((JavaType) null, null);
        }

        @Override
        public Object deserialize(final JsonParser parser, final DeserializationContext context) throws IOException {
            val name = parser.currentName();
            // An IdP attribute with the same name can contain a list of values instead of a condition.
            if (parser.currentToken().isScalarValue() && (SAML2Authenticator.SAML_CONDITION_NOT_BEFORE_ATTRIBUTE.equals(name)
                || SAML2Authenticator.SAML_CONDITION_NOT_ON_OR_AFTER_ATTRIBUTE.equals(name))) {
                return context.readValue(parser, Instant.class);
            }
            return context.readValue(parser, Object.class);
        }
    }

    private Instant getConditionInstant(final String name) {
        val value = getAuthenticationAttribute(name);
        return value instanceof ZonedDateTime date ? date.toInstant() : (Instant) value;
    }

    /**
     * <p>getNotBefore.</p>
     *
     * @return a {@link Instant} object
     */
    public Instant getNotBefore() {
        return getConditionInstant(SAML2Authenticator.SAML_CONDITION_NOT_BEFORE_ATTRIBUTE);
    }

    /**
     * <p>setNotBefore.</p>
     *
     * @param notBefore a {@link Instant} object
     */
    public void setNotBefore(Instant notBefore) {
        addAuthenticationAttribute(SAML2Authenticator.SAML_CONDITION_NOT_BEFORE_ATTRIBUTE, notBefore);
    }

    /**
     * <p>getNotOnOrAfter.</p>
     *
     * @return a {@link Instant} object
     */
    public Instant getNotOnOrAfter() {
        return getConditionInstant(SAML2Authenticator.SAML_CONDITION_NOT_ON_OR_AFTER_ATTRIBUTE);
    }

    /**
     * <p>setNotOnOrAfter.</p>
     *
     * @param notOnOrAfter a {@link Instant} object
     */
    public void setNotOnOrAfter(Instant notOnOrAfter) {
        addAuthenticationAttribute(SAML2Authenticator.SAML_CONDITION_NOT_ON_OR_AFTER_ATTRIBUTE, notOnOrAfter);
    }

    /**
     * <p>getSessionIndex.</p>
     *
     * @return a {@link String} object
     */
    public String getSessionIndex() {
        return (String) getAuthenticationAttribute(SAML2Authenticator.SESSION_INDEX);
    }

    /**
     * <p>setSessionIndex.</p>
     *
     * @param sessionIndex a {@link String} object
     */
    public void setSessionIndex(String sessionIndex) {
        addAuthenticationAttribute(SAML2Authenticator.SESSION_INDEX, sessionIndex);
    }

    /**
     * <p>getIssuerEntityID.</p>
     *
     * @return a {@link String} object
     */
    public String getIssuerEntityID() {
        return (String) getAuthenticationAttribute(SAML2Authenticator.ISSUER_ID);
    }

    /**
     * <p>setIssuerEntityID.</p>
     *
     * @param issuerEntityID a {@link String} object
     */
    public void setIssuerEntityID(String issuerEntityID) {
        addAuthenticationAttribute(SAML2Authenticator.ISSUER_ID, issuerEntityID);
    }

    /**
     * <p>getAuthnContexts.</p>
     *
     * @return a {@link List} object
     */
    public List<String> getAuthnContexts() {
        return (List<String>) getAuthenticationAttribute(SAML2Authenticator.AUTHN_CONTEXT);
    }

    /**
     * <p>setAuthnContexts.</p>
     *
     * @param authnContexts a {@link List} object
     */
    public void setAuthnContexts(List<String> authnContexts) {
        addAuthenticationAttribute(SAML2Authenticator.AUTHN_CONTEXT, authnContexts);
    }

    /**
     * <p>getSamlNameIdFormat.</p>
     *
     * @return a {@link String} object
     */
    public String getSamlNameIdFormat() {
        return (String) getAuthenticationAttribute(SAML2Authenticator.SAML_NAME_ID_FORMAT);
    }

    /**
     * <p>setSamlNameIdFormat.</p>
     *
     * @param samlNameIdFormat a {@link String} object
     */
    public void setSamlNameIdFormat(String samlNameIdFormat) {
        addAuthenticationAttribute(SAML2Authenticator.SAML_NAME_ID_FORMAT, samlNameIdFormat);
    }

    /**
     * <p>getSamlNameIdNameQualifier.</p>
     *
     * @return a {@link String} object
     */
    public String getSamlNameIdNameQualifier() {
        return (String) getAuthenticationAttribute(SAML2Authenticator.SAML_NAME_ID_NAME_QUALIFIER);
    }

    /**
     * <p>setSamlNameIdNameQualifier.</p>
     *
     * @param samlNameIdNameQualifier a {@link String} object
     */
    public void setSamlNameIdNameQualifier(String samlNameIdNameQualifier) {
        addAuthenticationAttribute(SAML2Authenticator.SAML_NAME_ID_NAME_QUALIFIER, samlNameIdNameQualifier);
    }

    /**
     * <p>getSamlNameIdSpNameQualifier.</p>
     *
     * @return a {@link String} object
     */
    public String getSamlNameIdSpNameQualifier() {
        return (String) getAuthenticationAttribute(SAML2Authenticator.SAML_NAME_ID_SP_NAME_QUALIFIER);
    }

    /**
     * <p>setSamlNameIdSpNameQualifier.</p>
     *
     * @param samlNameIdSpNameQualifier a {@link String} object
     */
    public void setSamlNameIdSpNameQualifier(String samlNameIdSpNameQualifier) {
        addAuthenticationAttribute(SAML2Authenticator.SAML_NAME_ID_SP_NAME_QUALIFIER, samlNameIdSpNameQualifier);
    }

    /**
     * <p>getSamlNameIdSpProviderId.</p>
     *
     * @return a {@link String} object
     */
    public String getSamlNameIdSpProviderId() {
        return (String) getAuthenticationAttribute(SAML2Authenticator.SAML_NAME_ID_SP_PROVIDED_ID);
    }

    /**
     * <p>setSamlNameIdSpProviderId.</p>
     *
     * @param samlNameIdSpProviderId a {@link String} object
     */
    public void setSamlNameIdSpProviderId(String samlNameIdSpProviderId) {
        addAuthenticationAttribute(SAML2Authenticator.SAML_NAME_ID_SP_PROVIDED_ID, samlNameIdSpProviderId);
    }
}
