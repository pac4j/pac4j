package org.pac4j.cas.client;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.exception.http.HttpAction;
import org.pac4j.core.exception.http.OkAction;
import org.pac4j.test.util.TestsHelper;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.context.session.MockSessionStore;
import org.pac4j.test.util.TestsConstants;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * This class tests the {@link CasProxyReceptor} class.
 *
 * @author Jerome Leleu
 * @since 1.4.0
 */
public final class CasProxyReceptorTests implements TestsConstants {

    @Test
    public void testMissingCallbackUrl() {
        val client = new CasProxyReceptor();
        TestsHelper.initShouldFail(client,
                "callbackUrl cannot be blank: set it up either on this IndirectClient or on the global Config");
    }

    @Test
    public void testMissingStorage() {
        val client = new CasProxyReceptor();
        client.setCallbackUrl(CALLBACK_URL);
        client.setStore(null);
        TestsHelper.initShouldFail(client, "store cannot be null");
    }

    @Test
    public void testMissingPgt() {
        val client = new CasProxyReceptor();
        client.setCallbackUrl(CALLBACK_URL);
        val context = MockWebContext.create();
        val action = (HttpAction) TestsHelper.expectException(
            () -> client.getCredentials(new CallContext(context.addRequestParameter(CasProxyReceptor.PARAM_PROXY_GRANTING_TICKET, VALUE),
                new MockSessionStore())));
        assertEquals(200, action.getCode());
    }

    @Test
    public void testMissingPgtiou() {
        val client = new CasProxyReceptor();
        client.setCallbackUrl(CALLBACK_URL);
        val context = MockWebContext.create();
        val action = (HttpAction) TestsHelper.expectException(()
            -> client.getCredentials(new CallContext(context.addRequestParameter(CasProxyReceptor.PARAM_PROXY_GRANTING_TICKET_IOU, VALUE),
                new MockSessionStore())));
        assertEquals(200, action.getCode());
    }

    @Test
    public void testOk() {
        val client = new CasProxyReceptor();
        client.setCallbackUrl(CALLBACK_URL);
        val context = MockWebContext.create()
            .addRequestParameter(CasProxyReceptor.PARAM_PROXY_GRANTING_TICKET, VALUE)
            .addRequestParameter(CasProxyReceptor.PARAM_PROXY_GRANTING_TICKET_IOU, KEY);
        val action = assertThrows(OkAction.class, () -> client.getCredentials(new CallContext(context, new MockSessionStore())));
        assertEquals(200, action.getCode());
        assertTrue(action.getContent().contains("casClient:proxySuccess"));
        assertEquals(VALUE, client.getStore().get(KEY).orElseThrow());
    }

    @ParameterizedTest
    @CsvSource({"'', pgt", "' ', pgt", "iou, ''", "iou, ' '"})
    public void testBlankTicketParameter(final String iou, final String ticket) {
        val client = new CasProxyReceptor();
        client.setCallbackUrl(CALLBACK_URL);
        val context = MockWebContext.create()
            .addRequestParameter(CasProxyReceptor.PARAM_PROXY_GRANTING_TICKET_IOU, iou)
            .addRequestParameter(CasProxyReceptor.PARAM_PROXY_GRANTING_TICKET, ticket);
        val ctx = new CallContext(context, new MockSessionStore());

        val action = assertThrows(OkAction.class, () -> client.getCredentials(ctx));

        assertEquals("", action.getContent());
        assertTrue(client.getStore().get(iou).isEmpty());
    }
}
