package org.pac4j.core.credentials.extractor;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.WebContext;
import org.pac4j.test.context.MockWebContext;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * This is {@link FormExtractorTests}.
 *
 * @author Misagh Moayyed
 * @since 6.0.0
 */
public class FormExtractorTests {
    @Test
    public void testExtractionFromRequestBody() {
        val context = MockWebContext.create()
            .setRequestMethod("post")
            .addRequestParameter("username", "pac4j")
            .addRequestParameter("password", "pac4j");
        val extractor = new FormExtractor("username", "password");
        extractor.setExtractionMode(FormExtractor.ExtractionMode.REQUEST_BODY);
        assertTrue(extractor.extract(new CallContext(context, null)).isPresent());
    }

    @Test
    public void testExtractionFromQueryString() {
        val context = MockWebContext.create()
            .setRequestMethod("get")
            .addRequestParameter("username", "pac4j")
            .addRequestParameter("password", "pac4j")
            .setQueryString("username=pac4j&password=pac4j");
        val extractor = new FormExtractor("username", "password");
        extractor.setExtractionMode(FormExtractor.ExtractionMode.QUERY_PARAM);
        assertTrue(extractor.extract(new CallContext(context, null)).isPresent());
    }

    @Test
    public void propagatesQueryReadFailure() {
        val context = mock(WebContext.class);
        val failure = new IllegalStateException("Request data unavailable");
        when(context.getQueryString()).thenThrow(failure);
        val extractor = new FormExtractor("username", "password").setExtractionMode(FormExtractor.ExtractionMode.QUERY_PARAM);

        assertSame(failure, assertThrows(IllegalStateException.class, () -> extractor.extract(new CallContext(context, null))));
    }
}
