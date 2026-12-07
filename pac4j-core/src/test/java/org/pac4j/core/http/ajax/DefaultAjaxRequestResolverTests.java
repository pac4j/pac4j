package org.pac4j.core.http.ajax;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.exception.http.FoundAction;
import org.pac4j.core.exception.http.OkAction;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.test.context.MockWebContext;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the {@link DefaultAjaxRequestResolver}.
 *
 * @author Jerome Leleu
 * @since 1.8.0
 */
public final class DefaultAjaxRequestResolverTests {

    private final AjaxRequestResolver resolver = new DefaultAjaxRequestResolver();

    @Test
    public void testRealAjaxRequest() {
        val context = MockWebContext.create().addRequestHeader("X-Requested-With", "XMLHttpRequest");
        assertTrue(resolver.isAjax(new CallContext(context, null)));
    }

    @Test
    public void testForcedAjaxParameter() {
        val context = MockWebContext.create().addRequestParameter("is_ajax_request", "true");
        assertTrue(resolver.isAjax(new CallContext(context, null)));
    }

    @Test
    public void testForcedAjaxHeader() {
        val context = MockWebContext.create().addRequestHeader("is_ajax_request", "true");
        assertTrue(resolver.isAjax(new CallContext(context, null)));
    }

    @ParameterizedTest
    @CsvSource({ "partial/ajax,", ",true", "partial/ajax,false", "partial/process,true" })
    public void testFacesAjaxRequest(final String facesHeader, final String facesParameter) {
        val context = Mockito.spy(MockWebContext.create());
        if (facesHeader != null) {
            context.addRequestHeader("Faces-Request", facesHeader);
        }
        if (facesParameter != null) {
            context.addRequestParameter(HttpConstants.FACES_PARTIAL_AJAX_PARAMETER, facesParameter);
        }
        val call = new CallContext(context, null);
        assertTrue(resolver.isAjax(call));
        val action = resolver.buildAjaxResponse(call, ctx -> Optional.empty());
        assertTrue(assertInstanceOf(OkAction.class, action).getContent().contains("<partial-response>"));
        Mockito.verify(context).setResponseContentType(HttpConstants.XML_CONTENT_TYPE);
    }

    @ParameterizedTest
    @ValueSource(strings = {Pac4jConstants.EMPTY_STRING, "false", "preview"})
    public void testNonAffirmativeFacesParameter(final String value) {
        val context = MockWebContext.create().addRequestHeader("Faces-Request", "partial/process")
            .addRequestParameter(HttpConstants.FACES_PARTIAL_AJAX_PARAMETER, value);
        val call = new CallContext(context, null);
        assertFalse(resolver.isAjax(call));
        context.addRequestHeader(HttpConstants.AJAX_HEADER_NAME, HttpConstants.AJAX_HEADER_VALUE);
        assertTrue(resolver.isAjax(call));
        val ajaxResolver = new DefaultAjaxRequestResolver().setAddRedirectionUrlAsHeader(true);
        val location = "https://example.org/login";
        ajaxResolver.buildAjaxResponse(call, ctx -> Optional.of(new FoundAction(location)));
        assertEquals(Optional.of(location), context.getResponseHeader(HttpConstants.LOCATION_HEADER));
    }

    @Test
    public void testNotAnAjaxRequest() {
        assertFalse(resolver.isAjax(new CallContext(MockWebContext.create(), null)));
    }
}
