package org.pac4j.openid4vp.redirect;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWEAlgorithm;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jose.util.JSONArrayUtils;
import com.nimbusds.jose.util.JSONObjectUtils;
import lombok.RequiredArgsConstructor;
import lombok.val;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.http.FoundAction;
import org.pac4j.core.exception.http.RedirectionAction;
import org.pac4j.core.redirect.RedirectionActionBuilder;
import org.pac4j.core.util.CommonHelper;
import org.pac4j.core.util.ProtocolMessages;
import org.pac4j.openid4vp.client.OpenId4VpClient;
import org.pac4j.openid4vp.config.RequestUriMethod;
import org.pac4j.openid4vp.exceptions.OpenId4VpException;
import org.pac4j.openid4vp.transaction.VpTransaction;
import org.pac4j.openid4vp.util.OpenId4VpProtocolMessages;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.pac4j.openid4vp.util.OpenId4VpConstants.*;

/**
 * Opens a presentation request and invokes the wallet.
 *
 * <p>Whatever the invocation mode, a transaction is created first and its identifier saved in the session:
 * it is the only thing tying the browser to the presentation, as the wallet legs carry no session.</p>
 *
 * <p>The application can follow the wallet URL on the same device or display it as a QR code for another
 * device. It reads the URL from the redirection or from the {@code Location} header of its AJAX response.
 * {@link DcApiRedirectionActionBuilder} hands the signed request directly to the page as JSON.</p>
 *
 * @author Jerome LELEU
 * @since 6.6.0
 */
@RequiredArgsConstructor
public class OpenId4VpRedirectionActionBuilder implements RedirectionActionBuilder {

    protected final OpenId4VpClient client;

    /** {@inheritDoc} */
    @Override
    public Optional<RedirectionAction> getRedirectionAction(final CallContext ctx) {
        val transaction = createTransaction(ctx);
        val url = computeWalletUrl(ctx, transaction);
        saveTransaction(ctx, transaction);
        OpenId4VpProtocolMessages.sent(transaction.getId(), ProtocolMessages.BROWSER, "wallet URL: " + url);
        return Optional.of(new FoundAction(url));
    }

    void saveTransaction(final CallContext ctx, final VpTransaction transaction) {
        val store = client.getConfiguration().getTransactionStore();
        val id = transaction.getId();
        store.set(id, transaction);
        try {
            ctx.sessionStore().set(ctx.webContext(), SESSION_TRANSACTION_ID, id);
        } catch (final RuntimeException e) {
            try {
                store.remove(id);
            } catch (final RuntimeException cleanupFailure) {
                e.addSuppressed(cleanupFailure);
            }
            throw e;
        }
        VpTransaction.logTransition(id, VpTransaction.NONE, transaction.getStatus(), describe(transaction));
    }

    /**
     * <p>Describe a new transaction for the logs.</p>
     *
     * @param transaction the transaction
     * @return its description
     */
    protected String describe(final VpTransaction transaction) {
        return "client " + client.getName() + ", response mode " + client.getConfiguration().getResponseMode().getValue()
            + ", expires at " + transaction.getExpiresAt();
    }

    /**
     * <p>Open a transaction. The request object itself is only built when the wallet asks for it.</p>
     *
     * @param ctx the context
     * @return the transaction
     */
    protected VpTransaction createTransaction(final CallContext ctx) {
        val configuration = client.getConfiguration();
        val now = Instant.now();
        val transaction = new VpTransaction()
            .setId(configuration.getTransactionIdGenerator().generateValue(ctx))
            .setNonce(configuration.getNonceGenerator().generateValue(ctx))
            .setCreatedAt(now)
            .setExpiresAt(now.plus(configuration.getTransactionLifetimeSeconds(), ChronoUnit.SECONDS));
        transaction.setEncryptionKey(buildEncryptionKey());
        // "if at least one Presentation without Holder Binding is requested and unless the Digital Credentials API is
        // used": sent in every other case too, so that the binding never depends on what the DCQL query asks for
        // https://openid.net/specs/openid-4-verifiable-presentations-1_0.html#section-5.3
        if (!configuration.getResponseMode().isOverDcApi()) {
            transaction.setState(configuration.getStateGenerator().generateValue(ctx));
            if (configuration.isUseRedirectUri()) {
                transaction.setBrowserCallbackUrl(client.computeFinalCallbackUrl(ctx.webContext()));
            }
        }
        return transaction;
    }

    /**
     * <p>Generate the key the wallet encrypts its response to, as a JWK holding its private part.</p>
     *
     * <p>A key is generated for each transaction rather than shared, so that a response can only ever be
     * read for the request it answers. Only the public part is published in the request object.</p>
     *
     * <p>This is what the high assurance profile requires: "Verifiers MUST supply ephemeral encryption public
     * keys specific to each Authorization Request passed via client metadata", with ECDH-ES on P-256.</p>
     *
     * @see <a href="https://openid.net/specs/openid4vc-high-assurance-interoperability-profile-1_0.html">HAIP</a>
     *
     * @return the key, or null when the response is not encrypted
     */
    protected String buildEncryptionKey() {
        // both encrypted modes, posted or returned through the digital credentials API, need the key
        if (!client.getConfiguration().getResponseMode().isEncrypted()) {
            return null;
        }
        try {
            return new ECKeyGenerator(Curve.P_256)
                .keyID(UUID.randomUUID().toString())
                .keyUse(KeyUse.ENCRYPTION)
                .algorithm(JWEAlgorithm.ECDH_ES)
                .generate()
                .toJSONString();
        } catch (final JOSEException e) {
            throw new OpenId4VpException("unable to generate the response encryption key", e);
        }
    }

    /**
     * <p>The custom scheme deep link a wallet answers to: it only carries the verifier identifier and the
     * request URI, the wallet fetching the request object itself.</p>
     *
     * @param ctx the context
     * @param transaction the transaction being opened
     * @return the wallet URL
     */
    protected String computeWalletUrl(final CallContext ctx, final VpTransaction transaction) {
        val configuration = client.getConfiguration();
        if (configuration.getClientIdPrefix().isSignedRequest()) {
            var url = CommonHelper.addParameter(configuration.getWalletScheme(), CLIENT_ID, configuration.computeClientId());
            url = CommonHelper.addParameter(url, REQUEST_URI, client.computeRequestUri(ctx.webContext(), transaction.getId()));
            if (configuration.getRequestUriMethod() == RequestUriMethod.POST) {
                // only next to a request_uri: "request_uri_method parameter MUST NOT be present if a request_uri
                // parameter is not present"
                // https://openid.net/specs/openid-4-verifiable-presentations-1_0.html#request_uri_method_post
                url = CommonHelper.addParameter(url, REQUEST_URI_METHOD, REQUEST_URI_METHOD_POST);
            }
            return url;
        }
        return computeUnsignedWalletUrl(ctx, transaction);
    }

    /**
     * <p>A URL parameter is only ever a string: a JSON object or array goes through as JSON.</p>
     *
     * @param value the parameter value
     * @return the string form
     */
    @SuppressWarnings("unchecked")
    protected String toUrlValue(final Object value) {
        if (value instanceof Map) {
            return JSONObjectUtils.toJSONString((Map<String, ?>) value);
        }
        if (value instanceof List) {
            return JSONArrayUtils.toJSONString((List<?>) value);
        }
        return String.valueOf(value);
    }

    /**
     * <p>The wallet URL of a request which cannot be signed: the parameters travel in it, since there is no
     * request object to fetch.</p>
     *
     * <p>The URL carries the full client metadata and either the scope alias or the full DCQL query,
     * depending on the configuration.</p>
     *
     * @param ctx the context
     * @param transaction the transaction being opened
     * @return the wallet URL
     */
    protected String computeUnsignedWalletUrl(final CallContext ctx, final VpTransaction transaction) {
        var url = client.getConfiguration().getWalletScheme();
        for (val parameter : client.getRequestObjectBuilder().buildParameters(ctx, transaction).entrySet()) {
            val value = parameter.getValue();
            url = CommonHelper.addParameter(url, parameter.getKey(), toUrlValue(value));
        }
        return url;
    }
}
