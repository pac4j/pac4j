package org.pac4j.cas.client.direct;

import lombok.val;
import org.apereo.cas.client.validation.AssertionImpl;
import org.junit.jupiter.api.Test;
import org.pac4j.cas.authorization.DefaultCasAuthorizationGenerator;
import org.pac4j.cas.config.CasConfiguration;
import org.pac4j.cas.profile.CasProfile;
import org.pac4j.core.authorization.generator.DefaultRolesAuthorizationGenerator;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.exception.http.FoundAction;
import org.pac4j.core.exception.http.HttpAction;
import org.pac4j.test.util.TestsHelper;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;
import org.pac4j.test.util.TestsConstants;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.pac4j.core.util.CommonHelper.addParameter;

/**
 * Tests the {@link DirectCasClient}.
 *
 * @author Jerome Leleu
 * @since 1.9.2
 */
public final class DirectCasClientTests implements TestsConstants {

    private static final String SERVICE_URL = CALLBACK_URL + "?lang=fr";
    private static final String REQUEST_URL = "https://other.example.org/resource";

    @Test
    public void testInitOk() {
        val configuration = new CasConfiguration();
        configuration.setLoginUrl(LOGIN_URL);
        val client = new DirectCasClient(configuration);
        client.setServiceUrl(SERVICE_URL);
        client.init();
        assertEquals(List.of(DefaultCasAuthorizationGenerator.INSTANCE), client.getAuthorizationGenerators());
    }

    @Test
    public void testReinitPreservesAuthorizationGenerators() {
        val client = new DirectCasClient(new CasConfiguration(LOGIN_URL), SERVICE_URL);
        val custom = new DefaultCasAuthorizationGenerator("customRememberMe");
        val roles = new DefaultRolesAuthorizationGenerator();
        client.setAuthorizationGenerators(custom, roles);
        client.init();

        client.reinit();

        assertEquals(List.of(custom, roles), client.getAuthorizationGenerators());
    }

    @Test
    public void testInitMissingConfiguration() {
        val client = new DirectCasClient();
        TestsHelper.expectException(client::init, TechnicalException.class, "configuration cannot be null");
    }

    @Test
    public void testInitMissingServiceUrl() {
        val client = new DirectCasClient(new CasConfiguration());
        TestsHelper.expectException(client::init, TechnicalException.class, "serviceUrl cannot be blank");
    }

    @Test
    public void testInitGatewayForbidden() {
        val configuration = new CasConfiguration();
        configuration.setLoginUrl(LOGIN_URL);
        configuration.setGateway(true);
        val client = new DirectCasClient(configuration, SERVICE_URL);
        TestsHelper.expectException(client::init, TechnicalException.class,
            "the DirectCasClient can not support gateway to avoid infinite loops");
    }

    @Test
    public void testNoTokenRedirectionExpected() {
        val configuration = new CasConfiguration();
        configuration.setLoginUrl(LOGIN_URL);
        val client = new DirectCasClient(configuration, SERVICE_URL);
        val context = MockWebContext.create();
        context.setFullRequestURL(REQUEST_URL);
        val action = (HttpAction) TestsHelper.expectException(()
            -> client.getCredentials(new CallContext(context, new MockSessionStore())));
        assertEquals(302, action.getCode());
        assertEquals(addParameter(LOGIN_URL, CasConfiguration.SERVICE_PARAMETER, SERVICE_URL),
            ((FoundAction) action).getLocation());
    }

    @Test
    public void testTicketExistsValidationOccurs() {
        val configuration = new CasConfiguration();
        configuration.setLoginUrl(LOGIN_URL);
        configuration.setDefaultTicketValidator((ticket, service) -> {
            if (TICKET.equals(ticket) && SERVICE_URL.equals(service)) {
                return new AssertionImpl(TICKET);
            }
            throw new TechnicalException("Bad ticket or service");
        });
        val client = new DirectCasClient(configuration, SERVICE_URL);
        val context = MockWebContext.create();
        context.setFullRequestURL(REQUEST_URL + "?" + CasConfiguration.TICKET_PARAMETER + "=" + TICKET);
        context.addRequestParameter(CasConfiguration.TICKET_PARAMETER, TICKET);
        val ctx = new CallContext(context, new MockSessionStore());
        val credentials = client.getCredentials(ctx).get();
        assertEquals(TICKET, ((TokenCredentials) credentials).getToken());
        val newCredentials = client.validateCredentials(ctx, credentials).get();
        val profile = newCredentials.getUserProfile();
        assertTrue(profile instanceof CasProfile);
        assertEquals(TICKET, profile.getId());
    }

    @Test
    public void testOverriddenServiceUrlForRedirectAndValidation() {
        val context = MockWebContext.create();
        context.setFullRequestURL(REQUEST_URL);
        val ctx = new CallContext(context, new MockSessionStore());
        val tenantServiceUrl = "https://tenant.example.org/protected";
        val configuration = new CasConfiguration();
        configuration.setLoginUrl(LOGIN_URL);
        configuration.setDefaultTicketValidator((ticket, service) -> {
            assertEquals(tenantServiceUrl, service);
            return new AssertionImpl(ticket);
        });
        val client = new DirectCasClient(configuration, SERVICE_URL) {
            @Override
            protected String retrieveServiceUrl(final CallContext currentContext) {
                assertSame(ctx, currentContext);
                return tenantServiceUrl;
            }
        };
        client.setName("TenantCasClient");

        val redirect = assertThrows(FoundAction.class, () -> client.getCredentials(ctx));
        assertEquals(addParameter(LOGIN_URL, CasConfiguration.SERVICE_PARAMETER, tenantServiceUrl), redirect.getLocation());

        context.addRequestParameter(CasConfiguration.TICKET_PARAMETER, TICKET);
        val credentials = client.getCredentials(ctx).orElseThrow();
        val validated = client.validateCredentials(ctx, credentials).orElseThrow();
        assertEquals(TICKET, validated.getUserProfile().getId());
    }
}
