package org.pac4j.oauth.client;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.pac4j.core.client.Client;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.exception.http.FoundAction;
import org.pac4j.core.exception.http.WithLocationAction;
import org.pac4j.test.util.TestsHelper;
import org.pac4j.core.util.generator.StaticValueGenerator;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;
import org.pac4j.test.util.TestsConstants;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This class tests the {@link OAuth20Client} class.
 *
 * @author Jerome Leleu
 * @since 1.0.0
 */
public final class OAuth20ClientTests implements TestsConstants {

    private OAuth20Client getClient() {
        val client = new GitHubClient();
        client.setKey(KEY);
        client.setSecret(SECRET);
        client.setCallbackUrl(CALLBACK_URL);
        return client;
    }

    @Test
    public void testState() throws MalformedURLException {
        var client = new FacebookClient(KEY, SECRET);
        client.setCallbackUrl(CALLBACK_URL);
        client.getConfiguration().setStateGenerator(new StaticValueGenerator("OK"));
        WithLocationAction action = (FoundAction) client.getRedirectionAction(
            new CallContext(MockWebContext.create(), new MockSessionStore())).get();
        var url = new URL(action.getLocation());
        assertTrue(url.getQuery().contains("state=OK"));
    }

    @Test
    public void testSetState() throws MalformedURLException {
        var client = new FacebookClient(KEY, SECRET);
        client.setCallbackUrl(CALLBACK_URL);
        client.getConfiguration().setStateGenerator(new StaticValueGenerator("oldstate"));
        val mockWebContext = MockWebContext.create();
        var action = (FoundAction) client.getRedirectionAction(
            new CallContext(mockWebContext, new MockSessionStore())).get();
        var url = new URL(action.getLocation());
        val stringMap = TestsHelper.splitQuery(url);
        assertEquals(stringMap.get("state"), "oldstate");
        action = (FoundAction) client.getRedirectionAction(
            new CallContext(mockWebContext, new MockSessionStore())).get();
        var url2 = new URL(action.getLocation());
        val stringMap2 = TestsHelper.splitQuery(url2);
        assertEquals(stringMap2.get("state"), "oldstate");
    }

    @Test
    public void testStateRandom() throws MalformedURLException {
        OAuth20Client client = new FacebookClient(KEY, SECRET);
        client.setCallbackUrl(CALLBACK_URL);
        var action = (FoundAction) client.getRedirectionAction(
            new CallContext(MockWebContext.create(), new MockSessionStore())).get();
        var url = new URL(action.getLocation());
        val stringMap = TestsHelper.splitQuery(url);
        assertNotNull(stringMap.get("state"));

        action = (FoundAction) client.getRedirectionAction(
            new CallContext(MockWebContext.create(), new MockSessionStore())).get();
        var url2 = new URL(action.getLocation());
        val stringMap2 = TestsHelper.splitQuery(url2);
        assertNotNull(stringMap2.get("state"));
        assertNotEquals(stringMap.get("state"), stringMap2.get("state"));
    }

    @Test
    public void testGetRedirectionGithub() {
        WithLocationAction action = (FoundAction) getClient().getRedirectionAction(
            new CallContext(MockWebContext.create(), new MockSessionStore())).get();
        val url = action.getLocation();
        assertTrue(url != null && !url.isEmpty());
    }

    @Test
    public void testDefaultName20() {
        final Client client = new FacebookClient();
        assertEquals("FacebookClient", client.getName());
    }

    @Test
    public void testDefinedName() {
        final OAuth20Client client = new FacebookClient();
        client.setName(TYPE);
        assertEquals(TYPE, client.getName());
    }

    @Test
    public void testMissingKey() {
        val client = getClient();
        client.setKey(null);
        TestsHelper.expectException(() -> client.getRedirectionAction(
            new CallContext(MockWebContext.create(), new MockSessionStore())),
            TechnicalException.class, "key cannot be blank");
    }

    @Test
    public void testMissingSecret() {
        val client = getClient();
        client.setSecret(null);
        TestsHelper.expectException(() -> client.getRedirectionAction(
            new CallContext(MockWebContext.create(), new MockSessionStore())),
            TechnicalException.class, "secret cannot be blank");
    }

    @Test
    public void testMissingFieldsFacebook() {
        val client = new FacebookClient(KEY, SECRET);
        client.setCallbackUrl(CALLBACK_URL);
        client.setFields(null);
        TestsHelper.initShouldFail(client, "fields cannot be blank");
    }

    private Google2Client getGoogleClient() {
        val google2Client = new Google2Client(KEY, SECRET);
        google2Client.setCallbackUrl(CALLBACK_URL);
        return google2Client;
    }

    @Test
    public void testMissingScopeGoogle() {
        val client = getGoogleClient();
        client.setScope(null);
        TestsHelper.initShouldFail(client, "scope cannot be null");
    }

    @Test
    public void testDefaultScopeGoogle() {
        getGoogleClient().getRedirectionAction(new CallContext(MockWebContext.create(), new MockSessionStore()));
    }

    @Test
    public void testMissingFieldsOk() {
        val client = new OkClient();
        client.setKey(KEY);
        client.setSecret(SECRET);
        client.setCallbackUrl(CALLBACK_URL);
        client.setPublicKey(null);
        TestsHelper.initShouldFail(client, "publicKey cannot be blank");
    }

    private LinkedIn2Client getLinkedInClient() {
        val client = new LinkedIn2Client(KEY, SECRET);
        client.setCallbackUrl(CALLBACK_URL);
        return client;
    }

    @Test
    public void testMissingScopeLinkedIn() {
        val client = getLinkedInClient();
        client.setScope(null);
        TestsHelper.initShouldFail(client, "scope cannot be blank");
    }

    @Test
    public void testMissingFieldsPaypal() {
        val client = new PayPalClient(KEY, SECRET);
        client.setCallbackUrl(CALLBACK_URL);
        client.setScope(null);
        TestsHelper.initShouldFail(client, "scope cannot be blank");
    }

    @Test
    @ResourceLock(Resources.LOCALE)
    void testScopeNamesInTurkishLocale() {
        val previous = Locale.getDefault();
        val display = Locale.getDefault(Locale.Category.DISPLAY);
        val format = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"));
            val qq = new QQClient(KEY, SECRET);
            val wechat = new WechatClient(KEY, SECRET);
            wechat.addScope(WechatClient.WechatScope.SNSAPI_USERINFO);
            val weibo = new WeiboClient(KEY, SECRET);
            assertAll(
                () -> assertEquals("get_user_info", initializedScope(qq)),
                () -> assertEquals("snsapi_userinfo", initializedScope(wechat)),
                () -> assertEquals("email", initializedScope(weibo)));
        } finally {
            Locale.setDefault(previous);
            Locale.setDefault(Locale.Category.DISPLAY, display);
            Locale.setDefault(Locale.Category.FORMAT, format);
        }
    }

    @Test
    void testAddsScopesAfterSettingImmutableLists() {
        val qq = new QQClient(KEY, SECRET);
        qq.setScopes(List.of(QQClient.QQScope.GET_USER_INFO));
        val wechat = new WechatClient(KEY, SECRET);
        wechat.setScopes(List.of(WechatClient.WechatScope.SNSAPI_BASE));
        assertAll(() -> {
            qq.addScope(QQClient.QQScope.GET_VIP_INFO);
            assertEquals("get_user_info,get_vip_info", initializedScope(qq));
        }, () -> {
            wechat.addScope(WechatClient.WechatScope.SNSAPI_USERINFO);
            assertEquals("snsapi_base,snsapi_userinfo", initializedScope(wechat));
        });
    }

    private String initializedScope(OAuth20Client client) {
        client.setCallbackUrl(CALLBACK_URL);
        client.init();
        return client.getConfiguration().getScope();
    }

    @Test
    void testEmptyScopeListsKeepProviderDefaults() {
        val qq = new QQClient(KEY, SECRET);
        qq.setScopes(List.of());
        val wechat = new WechatClient(KEY, SECRET);
        wechat.setScopes(List.of());
        assertNull(initializedScope(qq));
        assertEquals("snsapi_base", initializedScope(wechat));
        assertEquals(List.of(WechatClient.WechatScope.SNSAPI_BASE), wechat.getScopes());
    }
}
