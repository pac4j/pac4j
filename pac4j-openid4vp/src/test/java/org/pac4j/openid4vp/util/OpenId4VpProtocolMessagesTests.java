package org.pac4j.openid4vp.util;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.test.context.MockWebContext;
import org.slf4j.LoggerFactory;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests the transaction identifier in OpenID4VP protocol messages.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class OpenId4VpProtocolMessagesTests {

    @Test
    void logsTheTransactionIdentifierOnlyWhenPresent() {
        val logger = (Logger) LoggerFactory.getLogger(OpenId4VpProtocolMessages.PROTOCOL_MESSAGE_LOGGER);
        val previousLevel = logger.getLevel();
        val appender = new ListAppender<ILoggingEvent>();
        appender.start();
        logger.addAppender(appender);
        try {
            logger.setLevel(Level.DEBUG);
            val request = MockWebContext.create().setRequestMethod("POST").addRequestParameter("error", "access_denied");
            OpenId4VpProtocolMessages.received(null, OpenId4VpProtocolMessages.WALLET, request);
            OpenId4VpProtocolMessages.sent(null, OpenId4VpProtocolMessages.WALLET, "400");
            OpenId4VpProtocolMessages.received("tx-1", OpenId4VpProtocolMessages.PAGE, "POST");

            assertEquals(List.of("<<< wallet POST error=access_denied", ">>> wallet 400", "[tx tx-1] <<< page POST"),
                appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList());
        } finally {
            logger.detachAppender(appender);
            logger.setLevel(previousLevel);
            appender.stop();
        }
    }
}
