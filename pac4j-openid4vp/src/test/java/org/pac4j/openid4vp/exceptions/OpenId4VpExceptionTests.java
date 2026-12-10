package org.pac4j.openid4vp.exceptions;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests how wallet validation failures and their underlying causes are reported.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class OpenId4VpExceptionTests {

    @Test
    void testReportsEachCauseOnceInOrder() {
        val service = Mockito.mock(Exception.class);
        Mockito.when(service.getMessage()).thenReturn("service unavailable");
        val provider = new IllegalStateException("provider unavailable", service);
        // The double stops returning the provider after two reads, even with the original traversal.
        Mockito.when(service.getCause()).thenReturn(provider, provider, null);
        val failure = new OpenId4VpException("wallet response refused", provider);

        assertEquals("wallet response refused <- provider unavailable <- service unavailable", OpenId4VpException.reasons(failure));
    }

    @Test
    void testPreservesEqualMessagesFromDistinctCausesAndTheNullMessage() {
        val failure = new OpenId4VpException("validation failed", new IllegalStateException("validation failed", new Exception()));
        assertEquals("validation failed <- validation failed <- null", OpenId4VpException.reasons(failure));
    }
}
