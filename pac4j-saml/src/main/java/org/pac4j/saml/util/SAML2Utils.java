package org.pac4j.saml.util;

import lombok.extern.slf4j.Slf4j;
import lombok.val;
import net.shibboleth.shared.component.ComponentInitializationException;
import net.shibboleth.shared.resolver.ResolverException;
import org.apache.commons.lang3.CharUtils;
import org.apache.hc.core5.net.URIBuilder;
import org.opensaml.saml.metadata.resolver.ChainingMetadataResolver;
import org.opensaml.saml.metadata.resolver.MetadataResolver;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.saml.metadata.SAML2MetadataResolver;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * SAML2 utilities.
 *
 * @author jkacer
 * @since 1.8.0
 */
@Slf4j
public final class SAML2Utils implements HttpConstants {

    private static final Pattern PERCENT_ENCODED_BYTE = Pattern.compile("%([0-9a-fA-F]{2})");

    /**
     * Private constructor, to prevent instantiation of this utility class.
     */
    private SAML2Utils() {
        super();
    }

    /**
     * <p>generateID.</p>
     *
     * @return a {@link String} object
     */
    public static String generateID() {
        return "_".concat(CommonHelper.randomString(39));
    }

    /**
     * Compares URIs ignoring default HTTP(S) ports and percent-encoding of unreserved
     * characters in the path, query and fragment of hierarchical URIs.
     *
     * By default, {@link URI#equals(Object)} doesn't take into account default port numbers,
     * so http://server:80/resource is a different URI than http://server/resource.
     *
     * And URLs should not be used for comparison, as written here:
     * http://stackoverflow.com/questions/3771081/proper-way-to-check-for-url-equality
     *
     * @param uri1
     *            URI 1 to be compared.
     * @param uri2
     *            URI 2 to be compared.
     * @return True if both URIs are equal.
     */
    public static boolean urisEqualAfterPortNormalization(final URI uri1, final URI uri2) {
        if (uri1 == null && uri2 == null) {
            return true;
        }
        if (uri1 == null || uri2 == null) {
            return false;
        }

        try {
            return normalizeForComparison(uri1).equals(normalizeForComparison(uri2));
        } catch (final URISyntaxException use) {
            LOGGER.error("Cannot compare 2 URIs.", use);
            return false;
        }
    }

    private static URI normalizeForComparison(final URI uri) throws URISyntaxException {
        val port = uri.getPort();
        val scheme = uri.getScheme();
        val defaultPort = SCHEME_HTTP.equalsIgnoreCase(scheme) && port == DEFAULT_HTTP_PORT
            || SCHEME_HTTPS.equalsIgnoreCase(scheme) && port == DEFAULT_HTTPS_PORT;
        val normalized = defaultPort ? new URIBuilder(uri).setPort(-1).build() : uri;
        val raw = normalized.toString();
        if (normalized.isOpaque() || !raw.contains("%")) {
            return normalized;
        }

        val authority = normalized.getRawAuthority();
        val start = authority == null ? 0 : raw.indexOf("//") + 2 + authority.length();
        val suffix = PERCENT_ENCODED_BYTE.matcher(raw.substring(start)).replaceAll(match -> {
            val decoded = (char) Integer.parseInt(match.group(1), 16);
            return CharUtils.isAsciiAlphanumeric(decoded) || "-._~".indexOf(decoded) >= 0
                ? String.valueOf(decoded) : match.group();
        });
        return new URI(raw.substring(0, start) + suffix);
    }

    /**
     * <p>buildChainingMetadataResolver.</p>
     *
     * @param idpMetadataProvider a {@link SAML2MetadataResolver} object
     * @param spMetadataProvider a {@link SAML2MetadataResolver} object
     * @return a {@link ChainingMetadataResolver} object
     */
    public static ChainingMetadataResolver buildChainingMetadataResolver(final SAML2MetadataResolver idpMetadataProvider,
                                                                         final SAML2MetadataResolver spMetadataProvider) {
        val metadataManager = new ChainingMetadataResolver();
        metadataManager.setId(ChainingMetadataResolver.class.getCanonicalName());
        try {
            final List<MetadataResolver> list = new ArrayList<>();
            list.add(idpMetadataProvider.resolve());
            list.add(spMetadataProvider.resolve());
            metadataManager.setResolvers(list);
            metadataManager.initialize();
        } catch (final ResolverException e) {
            throw new TechnicalException("Error adding idp or sp metadatas to manager", e);
        } catch (final ComponentInitializationException e) {
            throw new TechnicalException("Error initializing manager", e);
        }
        return metadataManager;
    }
}
