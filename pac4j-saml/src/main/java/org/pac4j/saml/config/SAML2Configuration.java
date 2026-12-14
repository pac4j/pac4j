package org.pac4j.saml.config;

import lombok.*;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import net.shibboleth.shared.net.URIComparator;
import net.shibboleth.shared.net.impl.BasicURLComparator;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.apache.hc.client5.http.classic.HttpClient;
import org.opensaml.core.xml.schema.XSAny;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.core.AuthnRequest;
import org.opensaml.saml.saml2.core.Issuer;
import org.opensaml.xmlsec.config.impl.DefaultSecurityConfigurationBootstrap;
import org.opensaml.xmlsec.signature.support.SignatureConstants;
import org.pac4j.core.client.config.BaseClientConfiguration;
import org.pac4j.core.config.properties.KeystoreProperties;
import org.pac4j.core.config.properties.ResourceProperties;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.keystore.generation.FileSystemKeystoreGenerator;
import org.pac4j.core.profile.converter.AttributeConverter;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.saml.crypto.CredentialProvider;
import org.pac4j.saml.crypto.KeyStoreCredentialProvider;
import org.pac4j.saml.exceptions.SAMLException;
import org.pac4j.saml.metadata.*;
import org.pac4j.saml.metadata.keystore.SAML2HttpUrlKeystoreGenerator;
import org.pac4j.saml.profile.api.SAML2ObjectBuilder;
import org.pac4j.saml.profile.converter.SimpleSAML2AttributeConverter;
import org.pac4j.saml.sso.impl.SAML2AuthnRequestBuilder;
import org.pac4j.saml.sso.impl.SAML2ScopingIdentityProvider;
import org.pac4j.saml.store.EmptyStoreFactory;
import org.pac4j.saml.store.SAMLMessageStoreFactory;
import org.pac4j.saml.util.SAML2HttpClientBuilder;
import org.pac4j.saml.util.SAML2UrlResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLSocketFactory;
import java.net.MalformedURLException;
import java.net.URL;
import java.time.Period;
import java.util.*;
import java.util.function.Supplier;

/**
 * The class is responsible for capturing client settings and passing them around.
 *
 * @author Misagh Moayyed
 * @author Jerome Leleu
 * @since 1.7
 */
@Slf4j
@Getter
@Setter
@Accessors(chain = true)
@ToString(of = {"serviceProviderEntityId", "serviceProviderMetadata", "identityProviderMetadata"})
@AllArgsConstructor
@NoArgsConstructor
public class SAML2Configuration extends BaseClientConfiguration {

    /**
     * Constant <code>DEFAULT_PROVIDER_NAME="pac4j-saml"</code>
     */
    protected static final String DEFAULT_PROVIDER_NAME = "pac4j-saml";

    private static final String DEFAULT_CERTIFICATE_PREFIX = "saml-signing-cert";

    private static final Period DEFAULT_CERTIFICATE_EXPIRATION_PERIOD = Period.ofYears(20);

    private final List<SAML2ScopingIdentityProvider> scopingIdentityProviders = new ArrayList<>();

    private final List<SAML2ServiceProviderRequestedAttribute> requestedServiceProviderAttributes = new ArrayList<>();

    private HostnameVerifier hostnameVerifier;

    private SSLSocketFactory sslSocketFactory;

    private SAML2MetadataSigner metadataSigner;

    private String singleSignOutServiceUrl;

    private String nameIdAttribute;

    private String callbackUrl;

    private String requestInitiatorUrl;

    private String assertionConsumerServiceUrl;

    private KeystoreProperties keystore = new KeystoreProperties().setCertificatePrefix(DEFAULT_CERTIFICATE_PREFIX)
        .setCertificateExpirationPeriod(DEFAULT_CERTIFICATE_EXPIRATION_PERIOD);

    private ResourceProperties identityProviderMetadata = new ResourceProperties();

    private String identityProviderEntityId;

    private String serviceProviderEntityId;

    private long maximumAuthenticationLifetime;

    private long clockSkewSeconds = 300;

    private boolean forceAuth = false;

    private boolean passive = false;

    private String comparisonType = null;

    private boolean isPartialLogoutTreatedAsSuccess = true;

    private String authnRequestBindingType = SAMLConstants.SAML2_POST_BINDING_URI;

    private String authnRequestSubjectNameId;

    private String authnRequestSubjectNameIdFormat;

    private String responseBindingType = SAMLConstants.SAML2_POST_BINDING_URI;

    private String spLogoutRequestBindingType = SAMLConstants.SAML2_POST_BINDING_URI;

    private String spLogoutResponseBindingType = SAMLConstants.SAML2_POST_BINDING_URI;

    private List<String> authnContextClassRefs = new ArrayList<>();

    private String nameIdPolicyFormat = null;

    private boolean useNameQualifier = false;

    private boolean signMetadata;

    private ResourceProperties serviceProviderMetadata = new ResourceProperties();

    private boolean forceServiceProviderMetadataGeneration;

    private SAMLMessageStoreFactory samlMessageStoreFactory = new EmptyStoreFactory();

    @With
    private SAML2MetadataGenerator metadataGenerator;

    private CredentialProvider credentialProvider;

    @Getter(AccessLevel.NONE)
    private final Defaults defaults = new Defaults();

    private static class Defaults {
        private CredentialProvider credentialProvider;
        private volatile FileEntityId fileEntityId;
    }

    private record FileEntityId(Resource resource, String entityId) { }

    private SAML2ObjectBuilder<AuthnRequest> samlAuthnRequestBuilder = new SAML2AuthnRequestBuilder();

    private boolean authnRequestSigned;

    private boolean spLogoutRequestSigned;

    private Collection<String> blackListedSignatureSigningAlgorithms;

    private List<String> signatureAlgorithms;

    private List<String> signatureReferenceDigestMethods;

    private String signatureCanonicalizationAlgorithm;

    private boolean wantsAssertionsSigned = false;

    private boolean wantsResponsesSigned = false;

    private boolean allSignatureValidationDisabled = false;

    private boolean responseDestinationAttributeMandatory = true;

    /**
     * Whether responses that answer no AuthnRequest of the message store (IdP-initiated SSO) are accepted.
     * Accepting them exposes to login CSRF; rejecting them requires a message store.
     */
    private boolean allowUnsolicitedResponses = true;

    private int assertionConsumerServiceIndex = -1;

    private int attributeConsumingServiceIndex = -1;

    private String providerName;

    private Supplier<List<XSAny>> authnRequestExtensions;

    private String attributeAsId;

    private Map<String, String> mappedAttributes = new LinkedHashMap<>();

    private URIComparator uriComparator = new BasicURLComparator();

    private String postLogoutURL;

    private SAML2MetadataResolver defaultIdentityProviderMetadataResolverSupplier;

    private List<SAML2MetadataContactPerson> contactPersons = new ArrayList<>();

    private List<SAML2MetadataUIInfo> metadataUIInfos = new ArrayList<>();

    private String issuerFormat = Issuer.ENTITY;

    private HttpClient httpClient;

    private AttributeConverter samlAttributeConverter = new SimpleSAML2AttributeConverter();

    /**
     * If {@link #nameIdPolicyFormat} is defined, this setting
     * will control whether the allow-create flag is used and set.
     * A {@code null} value will skip setting the allow-create flag altogether.
     */
    private Boolean nameIdPolicyAllowCreate = Boolean.TRUE;

    private List<String> supportedProtocols = List.of(SAMLConstants.SAML20P_NS);

    private SAML2MetadataResolver identityProviderMetadataResolver;

    private int identityProviderMetadataConnectTimeout = 2500;

    private int identityProviderMetadataReadTimeout = 2500;

    /**
     * <p>Constructor for SAML2Configuration.</p>
     *
     * @param keystore                 the keystore properties
     * @param identityProviderMetadata the identity provider metadata properties
     */
    public SAML2Configuration(final KeystoreProperties keystore, final ResourceProperties identityProviderMetadata) {
        this(keystore, identityProviderMetadata, null, null, DEFAULT_PROVIDER_NAME, null, null);
    }

    protected SAML2Configuration(final KeystoreProperties keystore, final ResourceProperties identityProviderMetadata,
                                 final String identityProviderEntityId, final String serviceProviderEntityId,
                                 final String providerName, final Supplier<List<XSAny>> authnRequestExtensions,
                                 final String attributeAsId) {
        CommonHelper.assertNotNull("keystore", keystore);
        CommonHelper.assertNotNull("identityProviderMetadata", identityProviderMetadata);
        applyKeystoreDefaults(keystore);
        this.keystore = keystore;
        this.identityProviderMetadata = identityProviderMetadata;
        if (identityProviderMetadata.getResource() instanceof UrlResource urlResource) {
            configureIdentityProviderUrl(urlResource);
        }
        this.identityProviderEntityId = identityProviderEntityId;
        this.serviceProviderEntityId = serviceProviderEntityId;
        this.providerName = providerName;
        this.authnRequestExtensions = authnRequestExtensions;
        this.attributeAsId = attributeAsId;
    }

    private static void applyKeystoreDefaults(final KeystoreProperties keystore) {
        if (keystore.getCertificatePrefix() == null) {
            keystore.setCertificatePrefix(DEFAULT_CERTIFICATE_PREFIX);
        }
        if (keystore.getCertificateExpirationPeriod() == null) {
            keystore.setCertificateExpirationPeriod(DEFAULT_CERTIFICATE_EXPIRATION_PERIOD);
        }
    }

    private static boolean isHttpUrl(final UrlResource resource) {
        return Strings.CI.equalsAny(resource.getURL().getProtocol(), HttpConstants.SCHEME_HTTP, HttpConstants.SCHEME_HTTPS);
    }

    private void configureIdentityProviderUrl(final UrlResource resource) {
        if (isHttpUrl(resource)) {
            identityProviderMetadata.setResource(new SAML2UrlResource(resource.getURL(), this));
        }
    }

    /**
     * <p>Setter for the field <code>callbackUrl</code>.</p>
     *
     * @param callbackUrl a {@link String} object
     */
    public SAML2Configuration setCallbackUrl(final String callbackUrl) {
        this.callbackUrl = callbackUrl;
        val entityId = getServiceProviderEntityId();
        if (callbackUrl == null && StringUtils.isBlank(entityId)) {
            throw new SAMLException("Cannot derive the service provider entity ID without a callback URL");
        }
        LOGGER.info("Using service provider entity ID {}", entityId);
        return this;
    }

    public String getServiceProviderEntityId() {
        if (StringUtils.isNotBlank(serviceProviderEntityId) || callbackUrl == null) {
            return serviceProviderEntityId;
        }
        // Merging a new callback into existing metadata requires the entity ID used to generate that file.
        val saved = defaults.fileEntityId;
        if (saved != null && !forceServiceProviderMetadataGeneration && serviceProviderMetadata != null
            && (metadataGenerator == null || metadataGenerator instanceof SAML2FileSystemMetadataGenerator)
            && saved.resource().equals(serviceProviderMetadata.getResource()) && saved.resource().exists()) {
            return saved.entityId();
        }
        try {
            val url = new URL(callbackUrl);
            return url.getQuery() == null ? url.toString()
                : Strings.CS.replaceOnce(url.toString(), '?' + url.getQuery(), Pac4jConstants.EMPTY_STRING);
        } catch (final MalformedURLException e) {
            throw new SAMLException(e);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void internalInit(final boolean forceReinit) {
        validateRequiredSettings();
        val idpResource = identityProviderMetadata == null ? null : identityProviderMetadata.getResource();
        // A setter may have supplied a plain URL since construction. Keep custom resources and their connection handling.
        if (idpResource instanceof UrlResource urlResource && urlResource.getClass() == UrlResource.class) {
            configureIdentityProviderUrl(urlResource);
        }
        this.defaultIdentityProviderMetadataResolverSupplier = idpResource != null ? new SAML2IdentityProviderMetadataResolver(this) : null;

        applyKeystoreDefaults(keystore);
        var keystoreGenerator = keystore.getKeystoreGenerator();
        if (keystoreGenerator == null) {
            if (keystore.getResource() instanceof UrlResource urlResource && isHttpUrl(urlResource)) {
                keystoreGenerator = new SAML2HttpUrlKeystoreGenerator(this);
            } else {
                keystoreGenerator = new FileSystemKeystoreGenerator(keystore, "SAML2FileSystemKeystoreGenerator");
            }
            this.keystore.setKeystoreGenerator(keystoreGenerator);
        }
        if (keystoreGenerator.shouldGenerate()) {
            LOGGER.info("Generating keystore one for/via: {}", keystore.getResource());
            keystoreGenerator.generate();
        }

        initSignatureSigningConfiguration();
        synchronized (defaults) {
            defaults.credentialProvider = null;
        }
    }

    private void validateRequiredSettings() {
        val missingSettings = new ArrayList<String>();
        if (keystore.getResource() == null) {
            missingSettings.add("keystore resource/path");
        }
        if (StringUtils.isBlank(keystore.getKeystorePassword())) {
            missingSettings.add("keystore password");
        }
        if (StringUtils.isBlank(keystore.getPrivateKeyPassword())) {
            missingSettings.add("private key password");
        }
        if (identityProviderMetadataResolver == null && (identityProviderMetadata == null || !identityProviderMetadata.isDefined())) {
            missingSettings.add("identity provider metadata resource/path");
        }
        if (!missingSettings.isEmpty()) {
            throw new SAMLException("SAML2Configuration is missing required settings: "
                + String.join(", ", missingSettings) + '.');
        }
    }

    private void initSignatureSigningConfiguration() {
        // Bootstrap signature signing configuration if not manually set
        val config = DefaultSecurityConfigurationBootstrap
            .buildDefaultSignatureSigningConfiguration();
        if (this.blackListedSignatureSigningAlgorithms == null) {
            this.blackListedSignatureSigningAlgorithms = new ArrayList<>(
                config.getExcludedAlgorithms());
            LOGGER.info("Bootstrapped Blacklisted Algorithms");
        }
        if (this.signatureAlgorithms == null) {
            this.signatureAlgorithms = new ArrayList<>(
                config.getSignatureAlgorithms());
            LOGGER.info("Bootstrapped Signature Algorithms");
        }
        if (this.signatureReferenceDigestMethods == null) {
            this.signatureReferenceDigestMethods = new ArrayList<>(
                config.getSignatureReferenceDigestMethods());
            this.signatureReferenceDigestMethods
                .remove(SignatureConstants.ALGO_ID_DIGEST_SHA512);
            LOGGER.info("Bootstrapped Signature Reference Digest Methods");
        }
        if (this.signatureCanonicalizationAlgorithm == null) {
            this.signatureCanonicalizationAlgorithm = config
                .getSignatureCanonicalizationAlgorithm();
            LOGGER.info("Bootstrapped Canonicalization Algorithm");
        }
    }

    /**
     * <p>Getter for the field <code>httpClient</code>.</p>
     *
     * @return a {@link HttpClient} object
     */
    public HttpClient getHttpClient() {
        if (httpClient == null) {
            httpClient = new SAML2HttpClientBuilder().build();
        }
        return httpClient;
    }

    /**
     * <p>getCredentialProvider.</p>
     *
     * @return a {@link CredentialProvider} object
     */
    @Synchronized("defaults")
    public CredentialProvider getCredentialProvider() {
        if (credentialProvider != null) {
            return credentialProvider;
        }
        if (defaults.credentialProvider == null) {
            val generator = keystore.getKeystoreGenerator();
            if (generator == null || generator instanceof FileSystemKeystoreGenerator) {
                keystore.makeReadableMultipleTimes();
            }
            defaults.credentialProvider = new KeyStoreCredentialProvider(this);
        }
        return defaults.credentialProvider;
    }

    @Synchronized("defaults")
    public SAML2Configuration setCredentialProvider(final CredentialProvider credentialProvider) {
        this.credentialProvider = credentialProvider;
        defaults.credentialProvider = null;
        return this;
    }

    /**
     * <p>toMetadataGenerator.</p>
     *
     * @return a {@link SAML2MetadataGenerator} object
     */
    public SAML2MetadataGenerator toMetadataGenerator() {
        try {
            val instance = getMetadataGenerator();
            if (instance instanceof BaseSAML2MetadataGenerator generator) {
                generator.setWantAssertionSigned(isWantsAssertionsSigned());
                generator.setAuthnRequestSigned(isAuthnRequestSigned());
                generator.setSignMetadata(isSignMetadata());
                generator.setNameIdPolicyFormat(getNameIdPolicyFormat());
                generator.setRequestedAttributes(getRequestedServiceProviderAttributes());
                generator.setCredentialProvider(getCredentialProvider());
                generator.setMetadataSigner(getMetadataSigner());
                val entityId = getServiceProviderEntityId();
                generator.setEntityId(entityId);
                val resource = serviceProviderMetadata == null ? null : serviceProviderMetadata.getResource();
                if (generator instanceof SAML2FileSystemMetadataGenerator && resource != null && resource.isFile()
                    && entityId != null && StringUtils.isBlank(serviceProviderEntityId)) {
                    defaults.fileEntityId = new FileEntityId(resource, entityId);
                } else {
                    defaults.fileEntityId = null;
                }

                generator.setRequestInitiatorLocation(resolveRequestInitiatorLocation());
                generator.setAssertionConsumerServiceUrl(resolveAssertionConsumerServiceUrl());

                generator.setResponseBindingType(getResponseBindingType());

                determineSingleSignOutServiceUrl(generator);

                if (getBlackListedSignatureSigningAlgorithms() != null) {
                    generator.setBlackListedSignatureSigningAlgorithms(
                        new ArrayList<>(getBlackListedSignatureSigningAlgorithms()));
                }
                generator.setSignatureAlgorithms(getSignatureAlgorithms());
                generator.setSignatureReferenceDigestMethods(getSignatureReferenceDigestMethods());

                generator.setSupportedProtocols(getSupportedProtocols());
                generator.setContactPersons(getContactPersons());
                generator.setMetadataUIInfos(getMetadataUIInfos());
            }
            return instance;
        } catch (final Exception e) {
            throw new TechnicalException(e);
        }
    }

    public String resolveAssertionConsumerServiceUrl() {
        return StringUtils.defaultString(this.assertionConsumerServiceUrl, this.callbackUrl);
    }

    public String resolveRequestInitiatorLocation() {
        return StringUtils.defaultString(this.requestInitiatorUrl, this.callbackUrl);
    }

    /**
     * <p>determineSingleSignOutServiceUrl.</p>
     *
     * @param generator a {@link BaseSAML2MetadataGenerator} object
     */
    protected void determineSingleSignOutServiceUrl(final BaseSAML2MetadataGenerator generator) {
        val logoutUrl = StringUtils.defaultIfBlank(this.singleSignOutServiceUrl, callbackUrl);
        generator.setSingleLogoutServiceUrl(logoutUrl);
    }

    /**
     * <p>Getter for the field <code>metadataGenerator</code>.</p>
     *
     * @return a {@link SAML2MetadataGenerator} object
     */
    public SAML2MetadataGenerator getMetadataGenerator() {
        return Objects.requireNonNullElseGet(this.metadataGenerator,
            () -> ServiceLoader.load(SAML2MetadataGenerator.class).stream().findFirst()
                .map(ServiceLoader.Provider::get)
                .orElseGet(() -> {
                    try {
                        val resource = serviceProviderMetadata.getResource();
                        return resource instanceof UrlResource urlResource && isHttpUrl(urlResource)
                            ? new SAML2HttpUrlMetadataGenerator(urlResource.getURL(), getHttpClient())
                            : SAML2FileSystemMetadataGenerator.fromProperties(serviceProviderMetadata);
                    } catch (final Exception e) {
                        throw new TechnicalException(e);
                    }
                }));
    }

    /**
     * <p>Getter for the field <code>identityProviderMetadataResolver</code>.</p>
     *
     * @return a {@link SAML2MetadataResolver} object
     */
    public SAML2MetadataResolver getIdentityProviderMetadataResolver() {
        return Objects.requireNonNullElse(identityProviderMetadataResolver, defaultIdentityProviderMetadataResolverSupplier);
    }
}
