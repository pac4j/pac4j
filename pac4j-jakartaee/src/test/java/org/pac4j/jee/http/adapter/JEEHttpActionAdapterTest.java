package org.pac4j.jee.http.adapter;

import jakarta.servlet.http.HttpServletResponse;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.exception.http.FoundAction;
import org.pac4j.core.exception.http.OkAction;
import org.pac4j.core.exception.http.StatusAction;
import org.pac4j.core.exception.http.UnauthorizedAction;
import org.pac4j.jee.context.JEEContext;
import org.pac4j.test.util.TestsConstants;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/**
 * Tests the {@link JEEHttpActionAdapter}.
 *
 * @author Jerome LELEU
 * @since 4.0.0
 */
public final class JEEHttpActionAdapterTest implements TestsConstants {

    private HttpServletResponse response;

    private JEEContext context;

    private PrintWriter writer;

    @BeforeEach
    public void setUp() throws IOException {
        response = mock(HttpServletResponse.class);
        writer = mock(PrintWriter.class);
        when(response.getWriter()).thenReturn(writer);
        context = mock(JEEContext.class);
        when(context.getNativeResponse()).thenReturn(response);
    }

    @Test
    public void testNullAction() {
        assertThrows(TechnicalException.class, () -> {
            JEEHttpActionAdapter.INSTANCE.adapt(null, context);
        });
    }

    @Test
    public void testActionWithLocation() {
        JEEHttpActionAdapter.INSTANCE.adapt(new FoundAction(PAC4J_URL), context);
        verify(response).setStatus(302);
        verify(context).setResponseHeader(HttpConstants.LOCATION_HEADER, PAC4J_URL);
    }

    @Test
    public void testError500() throws IOException {
        JEEHttpActionAdapter.INSTANCE.adapt(new StatusAction(500), context);
        verify(response).sendError(500);
        verify(response, never()).getWriter();
    }

    @Test
    public void testErrorWithContent() throws IOException {
        when(context.getSavedAuthenticateHeader()).thenReturn("Basic realm=\"example\"");
        JEEHttpActionAdapter.INSTANCE.adapt(new UnauthorizedAction().setContent(VALUE), context);
        verify(response).setStatus(401);
        verify(response).setHeader(HttpConstants.AUTHENTICATE_HEADER, "Basic realm=\"example\"");
        verify(writer).write(VALUE);
        verify(response, never()).sendError(401);
    }

    @Test
    public void replacesBufferedContentWithTheExplicitErrorBody() throws IOException {
        val buffer = new StringWriter();
        buffer.write("draft");
        when(response.getWriter()).thenReturn(new PrintWriter(buffer));
        doAnswer(invocation -> {
            buffer.getBuffer().setLength(0);
            return null;
        }).when(response).resetBuffer();

        JEEHttpActionAdapter.INSTANCE.adapt(new StatusAction(400).setContent(VALUE), context);

        assertEquals(VALUE, buffer.toString());
        verify(response).setStatus(400);
        verify(response, never()).reset();
    }

    @Test
    public void leavesCommittedResponsesUntouchedOnExplicitError() throws IOException {
        when(response.isCommitted()).thenReturn(true);

        JEEHttpActionAdapter.INSTANCE.adapt(new StatusAction(400).setContent(VALUE), context);

        verify(response, never()).resetBuffer();
        verify(response, never()).setStatus(400);
        verify(response, never()).getWriter();
    }

    @Test
    public void testErrorWithNullContent() throws IOException {
        when(context.getSavedAuthenticateHeader()).thenReturn("Basic realm=\"example\"");
        JEEHttpActionAdapter.INSTANCE.adapt(new UnauthorizedAction().setContent(null), context);
        verify(response).setHeader(HttpConstants.AUTHENTICATE_HEADER, "Basic realm=\"example\"");
        verify(response).sendError(401);
        verify(response, never()).getWriter();
    }

    @Test
    public void testActionWithContent() {
        JEEHttpActionAdapter.INSTANCE.adapt(new OkAction(VALUE), context);
        verify(response).setStatus(200);
        verify(response, never()).resetBuffer();
        verify(writer).write(VALUE);
    }
}
