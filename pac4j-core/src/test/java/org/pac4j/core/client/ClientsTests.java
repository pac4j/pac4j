package org.pac4j.core.client;

import lombok.val;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.pac4j.core.authorization.generator.AuthorizationGenerator;
import org.pac4j.core.authorization.generator.DefaultRolesAuthorizationGenerator;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.exception.http.FoundAction;
import org.pac4j.core.http.ajax.AjaxRequestResolver;
import org.pac4j.core.http.ajax.DefaultAjaxRequestResolver;
import org.pac4j.core.http.callback.CallbackUrlResolver;
import org.pac4j.core.http.callback.NoParameterCallbackUrlResolver;
import org.pac4j.core.http.callback.QueryParameterCallbackUrlResolver;
import org.pac4j.core.http.url.DefaultUrlResolver;
import org.pac4j.core.http.url.UrlResolver;
import org.pac4j.core.profile.CommonProfile;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.test.util.TestsConstants;
import org.pac4j.test.util.TestsHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This class tests the {@link Clients} class.
 *
 * @author Jerome Leleu
 * @since 1.3.0
 */
@SuppressWarnings("rawtypes")
public final class ClientsTests implements TestsConstants {

    private MockIndirectClient newFacebookClient() {
        return new MockIndirectClient("FacebookClient", new FoundAction(LOGIN_URL), Optional.empty(), new CommonProfile());
    }

    private MockIndirectClient newYahooClient() {
        return new MockIndirectClient("YahooClient", new FoundAction(LOGIN_URL), Optional.empty(), new CommonProfile());
    }

    @Test
    public void testMissingClient() {
        val clients = new Clients();
        clients.setCallbackUrl(CALLBACK_URL);
        TestsHelper.expectException(() -> clients.setClients((List<Client>) null), TechnicalException.class, "clients cannot be null");
    }

    @Test
    public void testNoValuesSet() {
        var facebookClient = newFacebookClient();
        val clients = new Clients(facebookClient);
        clients.findAllClients();
        assertNull(facebookClient.getCallbackUrl());
        assertNull(facebookClient.getUrlResolver());
        assertNull(facebookClient.getCallbackUrlResolver());
        assertNull(facebookClient.getAjaxRequestResolver());
        assertEquals(0, facebookClient.getAuthorizationGenerators().size());
    }

    @Test
    public void testValuesSet() {
        var facebookClient = newFacebookClient();
        val clients = new Clients(facebookClient);
        final AjaxRequestResolver ajaxRequestResolver = new DefaultAjaxRequestResolver();
        final UrlResolver urlResolver = new DefaultUrlResolver();
        final CallbackUrlResolver callbackUrlResolver = new QueryParameterCallbackUrlResolver();
        final AuthorizationGenerator authorizationGenerator = (ctx, profile) -> Optional.of(profile);
        clients.setCallbackUrl(CALLBACK_URL);
        clients.setAjaxRequestResolver(ajaxRequestResolver);
        clients.setUrlResolver(urlResolver);
        clients.setCallbackUrlResolver(callbackUrlResolver);
        clients.addAuthorizationGenerator(authorizationGenerator);
        clients.findAllClients();
        assertEquals(CALLBACK_URL, facebookClient.getCallbackUrl());
        assertEquals(urlResolver, facebookClient.getUrlResolver());
        assertEquals(callbackUrlResolver, facebookClient.getCallbackUrlResolver());
        assertEquals(ajaxRequestResolver, facebookClient.getAjaxRequestResolver());
        assertEquals(authorizationGenerator, facebookClient.getAuthorizationGenerators().get(0));
    }

    @Test
    public void testAppendGeneratorsAfterSettingImmutableLists() {
        val client = newFacebookClient();
        val clients = new Clients(client);
        val local = new DefaultRolesAuthorizationGenerator();
        val shared = new DefaultRolesAuthorizationGenerator();
        val extra = new DefaultRolesAuthorizationGenerator();
        client.setAuthorizationGenerators(List.of(local));
        clients.setAuthorizationGenerators(List.of(shared));

        clients.addAuthorizationGenerator(extra);
        clients.findAllClients();

        assertEquals(List.of(local, shared, extra), client.getAuthorizationGenerators());
    }

    @Test
    public void addsEachSharedGeneratorOnceByIdentity() {
        record GrantRole(String role) implements AuthorizationGenerator {
            @Override
            public Optional<UserProfile> generate(final CallContext ctx, final UserProfile profile) {
                profile.addRole(role);
                return Optional.of(profile);
            }
        }
        val local = new GrantRole("reader");
        val shared = new GrantRole("reader");
        val first = newFacebookClient();
        first.addAuthorizationGenerator(local);
        val clients = new Clients(first);
        clients.setAuthorizationGenerators(local, shared, shared);
        clients.init();
        val second = newYahooClient();
        clients.addClient(second);
        clients.findAllClients();
        clients.reinit();

        for (val client : List.of(first, second)) {
            val generators = client.getAuthorizationGenerators();
            assertEquals(2, generators.size());
            assertSame(local, generators.get(0));
            assertSame(shared, generators.get(1));
        }
    }

    @Test
    public void testConfiguredGeneratorArraysAreCopied() {
        val client = newFacebookClient();
        val clients = new Clients(client);
        val local = new DefaultRolesAuthorizationGenerator();
        val shared = new DefaultRolesAuthorizationGenerator();
        val extra = new DefaultRolesAuthorizationGenerator();
        val localGenerators = new AuthorizationGenerator[] {local};
        val sharedGenerators = new AuthorizationGenerator[] {shared};
        client.setAuthorizationGenerators(localGenerators);
        clients.setAuthorizationGenerators(sharedGenerators);
        localGenerators[0] = extra;
        sharedGenerators[0] = extra;

        clients.addAuthorizationGenerator(extra);
        clients.findAllClients();

        assertEquals(List.of(local, shared, extra), client.getAuthorizationGenerators());
    }

    @Test
    public void testAllClients() {
        val facebookClient = newFacebookClient();
        val yahooClient = newYahooClient();
        final List<Client> clients = new ArrayList<>();
        clients.add(facebookClient);
        clients.add(yahooClient);
        val clientsGroup = new Clients();
        clientsGroup.setClients(clients);
        clientsGroup.setCallbackUrl(CALLBACK_URL);
        val clients2 = clientsGroup.findAllClients();
        assertEquals(2, clients2.size());
        assertTrue(clients2.containsAll(clients));
    }

    @Test
    public void addsClientAfterConstructionWithImmutableList() {
        val first = newFacebookClient();
        val second = newYahooClient();
        val clients = new Clients(List.of(first));

        clients.addClient(second);

        assertEquals(List.of(first, second), clients.findAllClients());
    }

    @Test
    public void restoresLookupAfterCorrectingDuplicateRegistration() {
        val first = newFacebookClient();
        val second = newYahooClient();
        val clients = new Clients(first, second);
        clients.init();
        clients.setClients(first, first);
        assertThrows(TechnicalException.class, clients::init);

        clients.setClients(first, second);

        assertSame(second, clients.findClient(second.getName()).orElseThrow());
    }

    @Test
    @ResourceLock(Resources.LOCALE)
    public void findsClientIgnoringCaseInTurkishLocale() {
        val previousLocale = Locale.getDefault();
        val displayLocale = Locale.getDefault(Locale.Category.DISPLAY);
        val formatLocale = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"));
            val client = new MockDirectClient("OidcClient");
            val clients = new Clients(client);

            assertSame(client, clients.findClient("OIDCCLIENT").orElseThrow());
        } finally {
            Locale.setDefault(previousLocale);
            Locale.setDefault(Locale.Category.DISPLAY, displayLocale);
            Locale.setDefault(Locale.Category.FORMAT, formatLocale);
        }
    }

    @Test
    public void testByName1() {
        internalTestByName(false);
    }

    @Test
    public void testByName2() {
        internalTestByName(true);
    }

    private void internalTestByName(final boolean fakeFirst) {
        val facebookClient = newFacebookClient();
        val fakeClient = new MockDirectClient(NAME, Optional.empty(), null);
        final Clients clients;
        if (fakeFirst) {
            clients = new Clients(CALLBACK_URL, fakeClient, facebookClient);
        } else {
            clients = new Clients(CALLBACK_URL, facebookClient, fakeClient);
        }
        assertEquals(facebookClient, clients.findClient("FacebookClient").get());
        assertEquals(fakeClient, clients.findClient(NAME).get());
    }

    @Test
    public void rejectSameName() {
        val client1 =
            new MockIndirectClient(NAME, new FoundAction(LOGIN_URL), Optional.empty(), new CommonProfile());
        val client2 =
            new MockIndirectClient(NAME, new FoundAction(LOGIN_URL), Optional.empty(), new CommonProfile());
        val clients = new Clients(CALLBACK_URL, client1, client2);
        TestsHelper.expectException(() -> clients.findAllClients(),
            TechnicalException.class, "Duplicate name in clients: name");
    }

    @Test
    public void rejectSameNameOnAddingNewClient() {
        val client1 =
            new MockIndirectClient(NAME, new FoundAction(LOGIN_URL), Optional.empty(), new CommonProfile());
        val clients = new Clients(CALLBACK_URL, client1);
        Client client2 =
            new MockIndirectClient(NAME, new FoundAction(LOGIN_URL), Optional.empty(), new CommonProfile());
        clients.getClients().add(client2);
        TestsHelper.expectException(() -> clients.findClient(NAME),
            TechnicalException.class, "Duplicate name in clients: name");
    }

    @Test
    public void rejectSameNameDifferentCase() {
        val client1 =
            new MockIndirectClient(NAME, new FoundAction(LOGIN_URL), Optional.empty(), new CommonProfile());
        val client2 =
            new MockIndirectClient(NAME.toUpperCase(), new FoundAction(LOGIN_URL), Optional.empty(), new CommonProfile());
        val clients = new Clients(CALLBACK_URL, client1, client2);
        TestsHelper.expectException(() -> clients.findAllClients(),
            TechnicalException.class, "Duplicate name in clients: NAME");
    }

    @Test
    public void testFindByName() {
        val facebookClient = newFacebookClient();
        val yahooClient = newYahooClient();
        val clients = new Clients(facebookClient, yahooClient);
        assertNotNull(clients.findClient("FacebookClient"));
    }

    @Test
    public void testFindByNameCase() {
        val facebookClient = newFacebookClient();
        val yahooClient = newYahooClient();
        val clients = new Clients(facebookClient, yahooClient);
        assertNotNull(clients.findClient("FACEBOOKclient"));
    }

    @Test
    public void testFindByNameBlankSpaces() {
        val facebookClient = newFacebookClient();
        val yahooClient = newYahooClient();
        val clients = new Clients(facebookClient, yahooClient);
        assertNotNull(clients.findClient(" FacebookClient          "));
    }

    @Test
    public void testAddClient() {
        val facebookClient = newFacebookClient();
        val yahooClient = newYahooClient();
        val clients = new Clients(CALLBACK_URL, facebookClient);
        clients.findAllClients();
        final List<Client> list = new ArrayList<>();
        list.add(facebookClient);
        list.add(yahooClient);
        clients.setClients(list);
        clients.setCallbackUrlResolver(new NoParameterCallbackUrlResolver());
        val yclient = (IndirectClient) clients.findClient("YahooClient").get();
        assertTrue(yclient.getCallbackUrlResolver() instanceof NoParameterCallbackUrlResolver);
        val fclient = (IndirectClient) clients.findClient("FacebookClient").get();
        assertTrue(fclient.getCallbackUrlResolver() instanceof NoParameterCallbackUrlResolver);
    }

    @Test
    @Disabled
    public void testPerfFind() {
        val list = new ArrayList<Client>();
        final int max = 10000;
        for (int i = 1; i < max; i++) {
            list.add(new MockIndirectClient("Client" + i, new FoundAction(LOGIN_URL), Optional.empty(), new CommonProfile()));
        }
        val clients = new Clients(CALLBACK_URL, list);
        Optional<Client> c = Optional.empty();
        val t0 = System.currentTimeMillis();
        for (int j = 0; j < max; j++) {
            c = clients.findClient("Client" + (max/2));
        }
        val t1 = System.currentTimeMillis();
        assertTrue(c.isPresent());
        System.out.println("Time: " + (t1-t0) + " ms");
    }
}
