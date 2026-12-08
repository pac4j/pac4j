package org.pac4j.http.credentials.authenticator;

import lombok.val;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.authenticator.Authenticator;
import org.pac4j.core.exception.CredentialsException;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.profile.definition.CommonProfileDefinition;
import org.pac4j.http.credentials.X509Credentials;
import org.pac4j.http.profile.X509Profile;

import javax.naming.NamingException;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import javax.security.auth.x500.X500Principal;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Authenticates {@link X509Credentials}. Like the SubjectDnX509PrincipalExtractor in Spring Security.
 *
 * @author Jerome Leleu
 * @since 3.3.0
 */
public class X509Authenticator extends AbstractRegexpAuthenticator implements Authenticator {

    private static final String DEFAULT_REGEXP = "CN=(.*?)(?:,|$)";

    // Keep the installed instance so an explicit setRegexpPattern uses the configured expression verbatim.
    private Pattern defaultPattern;

    public X509Authenticator() {
        this(DEFAULT_REGEXP);
        if (pattern != null && DEFAULT_REGEXP.equals(pattern.pattern())) {
            defaultPattern = pattern;
        }
    }

    public X509Authenticator(final String regexpPattern) {
        setRegexpPattern(regexpPattern);
    }

    @Override
    protected void internalInit(final boolean forceReinit) {
        setProfileDefinitionIfUndefined(new CommonProfileDefinition(x -> new X509Profile()));
    }

    @Override
    public Optional<Credentials> validate(final CallContext ctx, final Credentials credentials) {
        init();

        val certificate = ((X509Credentials) credentials).getCertificate();
        if (certificate == null) {
            throw new CredentialsException("No X509 certificate");
        }

        val principal = certificate.getSubjectX500Principal();
        if (principal == null) {
            throw new CredentialsException("No X509 principal");
        }

        val subjectDN = principal.getName(X500Principal.RFC2253);
        logger.debug("subjectDN: {}", subjectDN);

        val matches = findSubjectIdentifiers(subjectDN);

        if (matches.isEmpty()) {
            throw new CredentialsException("No matching for pattern: " +  regexpPattern + " in subjectDN: " + subjectDN);
        }

        if (matches.size() != 1) {
            throw new CredentialsException("Too many matches for pattern: " +  regexpPattern + " in subjectDN: " + subjectDN);
        }

        val id = matches.get(0);
        val profile = getProfileDefinition().newProfile();
        profile.setId(id);
        try {
            profile.addAttribute("x509-certificate", Base64.getEncoder().encodeToString(certificate.getEncoded()));
        } catch (final Exception e) {
            throw new CredentialsException("Unable to encode the certificate", e);
        }
        profile.addAttribute("x509-subjectDN", subjectDN);
        profile.addAttribute("x509-notAfter", certificate.getNotAfter());
        profile.addAttribute("x509-notBefore", certificate.getNotBefore());
        profile.addAttribute("x509-sigAlgName", certificate.getSigAlgName());
        profile.addAttribute("x509-sigAlgOid", certificate.getSigAlgOID());

        extractExtensionFromCertificate(profile, certificate, "x509-sanEmail", 1);
        extractExtensionFromCertificate(profile, certificate, "x509-sanDNS", 2);
        extractExtensionFromCertificate(profile, certificate, "x509-sanURI", 6);
        extractExtensionFromCertificate(profile, certificate, "x509-sanIP", 7);
        extractExtensionFromCertificate(profile, certificate, "x509-sanRegisteredID", 8);
        extractExtensionFromCertificate(profile, certificate, "x509-sanDirectory", 4);

        val issuerDN = certificate.getIssuerDN();
        if (issuerDN != null) {
            profile.addAttribute("x509-issuer", issuerDN.getName());
        }
        val issuerX500Principal = certificate.getIssuerX500Principal();
        if (issuerX500Principal != null) {
            profile.addAttribute("x509-issuerX500", issuerX500Principal.getName());
        }

        logger.debug("profile: {}", profile);

        credentials.setUserProfile(profile);

        return Optional.of(credentials);
    }

    private List<String> findSubjectIdentifiers(final String subjectDN) {
        val matches = new ArrayList<String>();
        if (pattern == defaultPattern) {
            try {
                for (val rdn : new LdapName(subjectDN).getRdns()) {
                    val commonNames = rdn.toAttributes().get("CN");
                    if (commonNames != null) {
                        for (var i = 0; i < commonNames.size(); i++) {
                            val name = commonNames.get(i);
                            matches.add(name instanceof String text ? text : Rdn.escapeValue(name));
                        }
                    }
                }
            } catch (final NamingException e) {
                throw new CredentialsException("Unable to read X509 subjectDN", e);
            }
        } else {
            val matcher = pattern.matcher(subjectDN);
            while (matcher.find()) {
                matches.add(matcher.group(1));
            }
        }
        return matches;
    }

    protected void extractExtensionFromCertificate(UserProfile profile, final X509Certificate certificate,
                                                   final String attribute, final int oid) {
        try {
            val subjectAlternativeNames = certificate.getSubjectAlternativeNames();
            if (subjectAlternativeNames != null) {
                val values = subjectAlternativeNames
                    .stream()
                    .filter(entry -> entry.size() == 2)
                    .filter(entry -> entry.get(0).equals(oid))
                    .map(entry -> entry.get(1).toString())
                    .toList();
                if (!values.isEmpty()) {
                    profile.addAttribute(attribute, values);
                }
            }
        } catch (Exception e) {
            logger.debug("Unable to extract extension", e);
        }
    }
}
