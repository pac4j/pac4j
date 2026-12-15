package org.pac4j.core.util;

import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.exception.http.*;
import org.pac4j.test.context.MockWebContext;
import org.pac4j.test.util.TestsConstants;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests {@link HttpActionHelper}.
 *
 * @author Jerome LELEU
 * @since 4.0.0
 */
public final class HttpActionHelperTest implements TestsConstants {

    @AfterEach
    public void after() {
        HttpActionHelper.setAlwaysUse401ForUnauthenticated(true);
        HttpActionHelper.setUseModernHttpCodes(true);
    }

    @Test
    public void testRedirectUrlAfterGet() {
        HttpActionHelper.setUseModernHttpCodes(true);
        val action = HttpActionHelper.buildRedirectUrlAction(MockWebContext.create(), PAC4J_URL);
        assertTrue(action instanceof FoundAction);
        assertEquals(PAC4J_URL, ((FoundAction) action).getLocation());
    }

    @Test
    public void testRedirectUrlAfterPost() {
        HttpActionHelper.setUseModernHttpCodes(true);
        val action = HttpActionHelper
            .buildRedirectUrlAction(MockWebContext.create().setRequestMethod("POST"), PAC4J_URL);
        assertTrue(action instanceof SeeOtherAction);
        assertEquals(PAC4J_URL, ((SeeOtherAction) action).getLocation());
    }

    @Test
    public void testRedirectUrlAfterPostWithoutModernCode() {
        HttpActionHelper.setUseModernHttpCodes(false);
        val action = HttpActionHelper
            .buildRedirectUrlAction(MockWebContext.create().setRequestMethod("POST"), PAC4J_URL);
        assertTrue(action instanceof FoundAction);
        assertEquals(PAC4J_URL, ((FoundAction) action).getLocation());
    }

    @Test
    public void testFormPostContentAction() {
        val action = HttpActionHelper.buildFormPostContentAction(MockWebContext.create(), VALUE);
        assertTrue(action instanceof OkAction);
        assertFalse(action instanceof AutomaticFormPostAction);
        assertEquals(VALUE, ((OkAction) action).getContent());
    }

    @Test
    public void testBuildFormPostContent() {
        val content = HttpActionHelper.buildFormPostContent(MockWebContext.create().setFullRequestURL(CALLBACK_URL));
        assertEquals("<html>\n<body>\n<form action=\"" + CALLBACK_URL + "\" name=\"f\" method=\"post\">\n"
            + "<input value='POST' type='submit' />\n</form>\n" +
            "<script type='text/javascript'>document.forms['f'].submit();</script>\n" +
            "</body>\n</html>\n", content);
    }

    @Test
    public void testBuildFormPostContentKeepsRepeatedParameters() {
        val context = Mockito.spy(MockWebContext.create().setFullRequestURL(CALLBACK_URL));
        Mockito.when(context.getRequestParameters()).thenReturn(Map.of("color", new String[] {"blue", "green"}));
        val content = HttpActionHelper.buildFormPostContent(context);
        assertTrue(content.contains("<input type='hidden' name=\"color\" value=\"blue\" />\n"
            + "<input type='hidden' name=\"color\" value=\"green\" />"));
    }

    @Test
    public void testBuildFormPostContentKeepsQueryParametersOnlyInAction() {
        val context = Mockito.spy(MockWebContext.create().setFullRequestURL(CALLBACK_URL + "?tag=a&tag=b"));
        Mockito.when(context.getRequestParameters()).thenReturn(Map.of(
            "tag", new String[] {"a", "b"}, "q", new String[] {"ok"}));

        val content = HttpActionHelper.buildFormPostContent(context);

        assertTrue(content.contains("<form action=\"" + CALLBACK_URL + "?tag=a&amp;tag=b\""));
        assertFalse(content.contains("name=\"tag\""));
        assertTrue(content.contains("name=\"q\" value=\"ok\""));
    }

    @Test
    public void testBuildFormPostContentKeepsRepeatedBodyValuesSharedWithQuery() {
        val context = Mockito.spy(MockWebContext.create().setFullRequestURL(CALLBACK_URL + "?t%61g=a+b&tag=a%20b"));
        Mockito.when(context.getRequestParameters()).thenReturn(Map.of(
            "tag", new String[] {"a b", "a b", "first", "a b", "a b"}));

        val content = HttpActionHelper.buildFormPostContent(context);

        assertEquals(List.of(
            "<input type='hidden' name=\"tag\" value=\"first\" />",
            "<input type='hidden' name=\"tag\" value=\"a b\" />",
            "<input type='hidden' name=\"tag\" value=\"a b\" />"),
            content.lines().filter(line -> line.startsWith("<input type='hidden'")).toList());
    }

    @Test
    public void testBuildFormPostContentSkipsMalformedQueryFieldsAndHandlesEmptyValues() {
        val context = Mockito.spy(MockWebContext.create().setFullRequestURL(CALLBACK_URL + "?bad=%zz&flag&empty=&tag=a%26b%3Dc"));
        Mockito.when(context.getRequestParameters()).thenReturn(Map.of(
            "flag", new String[] {Pac4jConstants.EMPTY_STRING}, "empty", new String[] {Pac4jConstants.EMPTY_STRING},
            "tag", new String[] {"a&b=c", "other"}));

        val content = HttpActionHelper.buildFormPostContent(context);

        assertFalse(content.contains("name=\"flag\""));
        assertFalse(content.contains("name=\"empty\""));
        assertFalse(content.contains("value=\"a&amp;b=c\""));
        assertTrue(content.contains("name=\"tag\" value=\"other\""));
    }

    @Test
    public void testBuildFormPostContentWithData() {
        val content = HttpActionHelper
            .buildFormPostContent(MockWebContext.create().setFullRequestURL(CALLBACK_URL).addRequestParameter(NAME, VALUE));
        assertEquals("<html>\n<body>\n<form action=\"" + CALLBACK_URL + "\" name=\"f\" method=\"post\">\n"
            + "<input type='hidden' name=\"" + NAME + "\" value=\"" + VALUE + "\" />\n" +
            "<input value='POST' type='submit' />\n</form>\n" +
            "<script type='text/javascript'>document.forms['f'].submit();</script>\n" +
            "</body>\n</html>\n", content);
    }

    @Test
    public void testBuildUnauthenticated401WithHeader() {
        final WebContext context = MockWebContext.create();
        context.setResponseHeader(HttpConstants.AUTHENTICATE_HEADER, VALUE);
        val action = HttpActionHelper.buildUnauthenticatedAction(context);
        assertTrue(action instanceof UnauthorizedAction);
        assertEquals(VALUE, context.getResponseHeader(HttpConstants.AUTHENTICATE_HEADER).get());
    }

    @Test
    public void testBuildUnauthenticated401WithoutHeader() {
        final WebContext context = MockWebContext.create();
        val action = HttpActionHelper.buildUnauthenticatedAction(context);
        assertTrue(action instanceof UnauthorizedAction);
        assertEquals("Bearer realm=\"pac4j\"", context.getResponseHeader(HttpConstants.AUTHENTICATE_HEADER).get());
    }

    @Test
    public void testBuildUnauthenticated403WithHeader() {
        HttpActionHelper.setAlwaysUse401ForUnauthenticated(false);
        final WebContext context = MockWebContext.create();
        context.setResponseHeader(HttpConstants.AUTHENTICATE_HEADER, VALUE);
        val action = HttpActionHelper.buildUnauthenticatedAction(context);
        assertTrue(action instanceof UnauthorizedAction);
        assertEquals(VALUE, context.getResponseHeader(HttpConstants.AUTHENTICATE_HEADER).get());
    }

    @Test
    public void testBuildUnauthenticated403WithoutHeader() {
        HttpActionHelper.setAlwaysUse401ForUnauthenticated(false);
        final WebContext context = MockWebContext.create();
        val action = HttpActionHelper.buildUnauthenticatedAction(context);
        assertTrue(action instanceof ForbiddenAction);
        assertTrue(context.getResponseHeader(HttpConstants.AUTHENTICATE_HEADER).isEmpty());
    }

    @Test
    public void testBuildUnauthenticated401WithBlankHeader() {
        final WebContext context = MockWebContext.create();
        context.setResponseHeader(HttpConstants.AUTHENTICATE_HEADER, Pac4jConstants.EMPTY_STRING);
        val action = HttpActionHelper.buildUnauthenticatedAction(context);
        assertTrue(action instanceof UnauthorizedAction);
        assertEquals("Bearer realm=\"pac4j\"", context.getResponseHeader(HttpConstants.AUTHENTICATE_HEADER).get());
    }

    @Test
    public void testBuildUnauthenticated403WithBlankHeader() {
        HttpActionHelper.setAlwaysUse401ForUnauthenticated(false);
        final WebContext context = MockWebContext.create();
        context.setResponseHeader(HttpConstants.AUTHENTICATE_HEADER, Pac4jConstants.EMPTY_STRING);
        assertTrue(HttpActionHelper.buildUnauthenticatedAction(context) instanceof ForbiddenAction);
    }
}
