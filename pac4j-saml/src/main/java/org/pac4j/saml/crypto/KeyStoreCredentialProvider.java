package org.pac4j.saml.crypto;

import lombok.val;
import net.shibboleth.shared.resolver.CriteriaSet;
import net.shibboleth.shared.resolver.Criterion;
import net.shibboleth.shared.resolver.ResolverException;
import org.opensaml.core.criterion.EntityIdCriterion;
import org.opensaml.security.SecurityException;
import org.opensaml.security.credential.Credential;
import org.opensaml.security.credential.CredentialResolver;
import org.opensaml.security.credential.impl.KeyStoreCredentialResolver;
import org.opensaml.xmlsec.config.impl.DefaultSecurityConfigurationBootstrap;
import org.opensaml.xmlsec.keyinfo.KeyInfoCredentialResolver;
import org.opensaml.xmlsec.keyinfo.KeyInfoGenerator;
import org.opensaml.xmlsec.signature.KeyInfo;
import org.pac4j.saml.config.SAML2Configuration;
import org.pac4j.saml.exceptions.SAMLException;

import java.util.HashMap;
import java.util.Objects;

import static org.pac4j.core.keystore.loading.KeyStoreUtils.retrieveKeyStoreAndAlias;

/**
 * Class responsible for loading a private key from a JKS keystore and returning
 * the corresponding {@link Credential} opensaml object.
 *
 * @author Misagh Moayyed
 * @since 1.8.0
 */
public class KeyStoreCredentialProvider implements CredentialProvider {

    private final CredentialResolver credentialResolver;

    private final String privateKeyAlias;

    public KeyStoreCredentialProvider(final SAML2Configuration configuration) {
        try {
            val keyStoreAndAlias = retrieveKeyStoreAndAlias(configuration.getKeystore());

            val keyStore = keyStoreAndAlias.getLeft();
            this.privateKeyAlias = keyStoreAndAlias.getRight();

            val passwords = new HashMap<String, String>();
            passwords.put(this.privateKeyAlias, configuration.getKeystore().getPrivateKeyPassword());
            this.credentialResolver = new KeyStoreCredentialResolver(keyStore, passwords);
        } catch (final Exception e) {
            throw new SAMLException("Error loading keystore", e);
        }
    }

    @Override
    public KeyInfo getKeyInfo() {
        val serverCredential = getCredential();
        return generateKeyInfoForCredential(serverCredential);
    }

    @Override
    public final CredentialResolver getCredentialResolver() {
        return credentialResolver;
    }

    @Override
    public KeyInfoCredentialResolver getKeyInfoCredentialResolver() {
        return DefaultSecurityConfigurationBootstrap.buildBasicInlineKeyInfoCredentialResolver();
    }

    @Override
    public final KeyInfoGenerator getKeyInfoGenerator() {
        return getKeyInfoGenerator(getCredential());
    }

    private KeyInfoGenerator getKeyInfoGenerator(final Credential credential) {
        val manager = DefaultSecurityConfigurationBootstrap.buildBasicKeyInfoGeneratorManager();
        return Objects.requireNonNull(manager.getDefaultManager().getFactory(credential)).newInstance();
    }

    @Override
    public final Credential getCredential() {
        try {
            val cs = new CriteriaSet();
            Criterion criteria = new EntityIdCriterion(this.privateKeyAlias);
            cs.add(criteria);
            return this.credentialResolver.resolveSingle(cs);
        } catch (final ResolverException e) {
            throw new SAMLException("Can't obtain SP private key", e);
        }
    }

    protected final KeyInfo generateKeyInfoForCredential(final Credential credential) {
        if (credential == null) {
            return null;
        }
        try {
            return getKeyInfoGenerator(credential).generate(credential);
        } catch (final SecurityException e) {
            throw new SAMLException("Unable to generate keyInfo from given credential", e);
        }
    }
}
