package org.pac4j.oidc.logout;

import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.oauth2.sdk.util.URLUtils;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.exception.http.ForbiddenAction;
import org.pac4j.core.exception.http.WithLocationAction;
import org.pac4j.core.profile.CommonProfile;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.oidc.config.OidcConfiguration;
import org.pac4j.oidc.exceptions.OidcException;
import org.pac4j.oidc.metadata.IOidcOpMetadataResolver;
import org.pac4j.oidc.profile.OidcProfile;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;

import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests the redirect and AJAX responses for RP-initiated OIDC logout.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
public final class OidcLogoutActionBuilderTests {

    private static final String LOGOUT_URL = "https://op.example.org/logout";
    private static final String RETURN_URL = "https://app.example.org/signed-out";
    private final MockWebContext webContext = MockWebContext.create();
    private final CallContext ctx = new CallContext(webContext, new MockSessionStore());
    private final IOidcOpMetadataResolver resolver = mock(IOidcOpMetadataResolver.class);
    private final OidcConfiguration config = new OidcConfiguration().setClientId("client").setOpMetadataResolver(resolver);
    private final OidcLogoutActionBuilder builder = new OidcLogoutActionBuilder(config);

    @Test
    public void shouldSkipDiscoveryForNonOidcProfile() {
        when(resolver.load()).thenThrow(new OidcException("Discovery unavailable"));
        assertTrue(builder.getLogoutAction(ctx, new CommonProfile(), RETURN_URL).isEmpty());
        verifyNoInteractions(resolver);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void shouldPreserveEncodedEndpointParameters(final boolean ajax) {
        config.setLogoutUrl(LOGOUT_URL + "?label=Research%26Design%2BEU&post_logout_redirect_uri=default");
        val profile = new OidcProfile();
        val idToken = new PlainJWT(new JWTClaimsSet.Builder().subject("user").build()).serialize();
        profile.setIdTokenString(idToken);

        final String location;
        if (ajax) {
            webContext.addRequestParameter(Pac4jConstants.IS_AJAX_REQUEST, "true");
            ctx.sessionStore().set(webContext, Pac4jConstants.REQUESTED_URL, RETURN_URL);
            assertThrows(ForbiddenAction.class, () -> builder.getLogoutAction(ctx, profile, RETURN_URL));
            assertTrue(ctx.sessionStore().get(webContext, Pac4jConstants.REQUESTED_URL).isEmpty());
            location = webContext.getResponseHeader(HttpConstants.LOCATION_HEADER).orElseThrow();
        } else {
            val action = builder.getLogoutAction(ctx, profile, RETURN_URL).orElseThrow();
            location = assertInstanceOf(WithLocationAction.class, action).getLocation();
        }
        val params = URLUtils.parseParameters(URI.create(location).getRawQuery());
        assertEquals(List.of("Research&Design+EU"), params.get("label"));
        assertEquals(List.of(RETURN_URL), params.get("post_logout_redirect_uri"));
        assertEquals(List.of(idToken), params.get("id_token_hint"));
        assertFalse(params.containsKey("client_id"));
    }

    @Test
    public void shouldIdentifyClientForReturnUrlAfterLoginDataRemoval() {
        config.setLogoutUrl(LOGOUT_URL);
        val profile = new OidcProfile();
        profile.setIdTokenString(new PlainJWT(new JWTClaimsSet.Builder().subject("user").build()).serialize());
        profile.removeLoginData();

        val action = builder.getLogoutAction(ctx, profile, RETURN_URL).orElseThrow();
        val location = assertInstanceOf(WithLocationAction.class, action).getLocation();
        val params = URLUtils.parseParameters(URI.create(location).getRawQuery());
        assertEquals(List.of("client"), params.get("client_id"));
        assertEquals(List.of(RETURN_URL), params.get("post_logout_redirect_uri"));
        assertFalse(params.containsKey("id_token_hint"));
    }
}
