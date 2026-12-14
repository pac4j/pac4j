package org.pac4j.test.run;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pac4j.core.client.IndirectClient;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.exception.http.FoundAction;
import org.pac4j.core.profile.CommonProfile;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.test.context.MockWebContext;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests manual callbacks and the verification of their profiles.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class RunClientTests {

    private final RunClient runner = mock(RunClient.class, withSettings().useConstructor().defaultAnswer(CALLS_REAL_METHODS));
    private final IndirectClient client = mock();

    @Test
    @ResourceLock("java.lang.System.in")
    void buildsAndVerifiesTheProfileFromTheValidatedCredentials() {
        val extracted = new TokenCredentials("response");
        val validated = new TokenCredentials("validated");
        val profile = new CommonProfile();
        profile.setId("sample");
        when(client.getCredentials(any())).thenReturn(Optional.of(extracted));
        when(client.validateCredentials(any(), same(extracted))).thenReturn(Optional.of(validated));
        when(client.getUserProfile(any(), same(validated))).thenReturn(Optional.of(profile));

        runWithCallback();

        verify(runner, times(2)).verifyProfile(argThat(p -> "sample".equals(p.getId())));
    }

    @Test
    @ResourceLock("java.lang.System.in")
    void requiresAProfileUnlessCancellationIsAllowed() {
        assertThrows(AssertionError.class, this::runWithCallback);

        when(runner.canCancel()).thenReturn(true);
        runWithCallback();
        verify(runner, never()).verifyProfile(any());
    }

    private void runWithCallback() {
        when(runner.getClient()).thenReturn(client);
        when(client.getRedirectionAction(any())).thenReturn(Optional.of(new FoundAction("https://example.org/login")));
        val previous = System.in;
        try {
            System.setIn(new ByteArrayInputStream("?code=response\n".getBytes(StandardCharsets.UTF_8)));
            runner.run();
        } finally {
            System.setIn(previous);
        }
    }

    @Test
    void decodesQueryFieldsAndIgnoresTheTrailingFragment() {
        val context = MockWebContext.create();
        runner.populateContextWithUrl(context, "https://example.org/cb?display+name=Ren%C3%A9+Martin&code=abc==&note=#footer");

        assertEquals(Optional.of("René Martin"), context.getRequestParameter("display name"));
        assertEquals(Optional.of("abc=="), context.getRequestParameter("code"));
        assertEquals(Optional.of(Pac4jConstants.EMPTY_STRING), context.getRequestParameter("note"));
    }

    @Test
    void preservesQuestionMarksInFragmentValues() {
        val context = MockWebContext.create();
        runner.populateContextWithUrl(context, "https://example.org/cb#state=a?b=c");
        assertEquals(Optional.of("a?b=c"), context.getRequestParameter("state"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"#/callback?", "#?"})
    void readsQueryParametersInsideAFragment(final String fragment) {
        val context = MockWebContext.create();
        runner.populateContextWithUrl(context, "https://example.org/" + fragment + "lang=fr&theme=clair");

        assertEquals(Optional.of("fr"), context.getRequestParameter("lang"));
        assertEquals(Optional.of("clair"), context.getRequestParameter("theme"));
    }

    @Test
    void readsFormInputs() {
        val context = MockWebContext.create();
        runner.populateContextWithUrl(context, "code=abc%2Bdef==");
        assertEquals(Optional.of("abc+def=="), context.getRequestParameter("code"));
    }
}
