package org.pac4j.oauth.profile.definition;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.oauth.profile.foursquare.FoursquareProfileDefinition;
import org.pac4j.oauth.profile.generic.GenericOAuth20ProfileDefinition;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests error reporting for OAuth profile extraction.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class OAuthProfileDefinitionTests {

    @Test
    void reportsExtractionErrorsWithoutLoggingProfileAttributes() {
        val logger = (Logger) LoggerFactory.getLogger("org.pac4j.oauth.profile");
        val level = logger.getLevel();
        val additive = logger.isAdditive();
        val events = new ListAppender<ILoggingEvent>();
        events.start();
        logger.addAppender(events);
        logger.setAdditive(false);
        logger.setLevel(Level.ERROR);
        try {
            val body = "{\"response\":{\"display_name\":\"Sample Person\"}}";
            final OAuthProfileDefinition foursquare = new FoursquareProfileDefinition();
            val generic = new GenericOAuth20ProfileDefinition();
            generic.setFirstNodePath("profile");

            val missingUser = assertThrows(TechnicalException.class, () -> foursquare.extractUserProfile(body));
            val missingRoot = assertThrows(TechnicalException.class, () -> generic.extractUserProfile(body));
            val other = assertThrows(TechnicalException.class, () -> foursquare.raiseProfileExtractionError(body));
            assertEquals("No JSON node 'user' to extract user profile from", missingUser.getMessage());
            assertEquals("No JSON node to extract user profile from", missingRoot.getMessage());
            assertEquals("Unable to extract user profile", other.getMessage());
            assertEquals(3, events.list.size());
            assertTrue(events.list.getFirst().getFormattedMessage().contains("'user'"));
            assertTrue(events.list.stream().noneMatch(event -> event.getFormattedMessage().contains("Sample Person")));
        } finally {
            logger.detachAppender(events);
            logger.setLevel(level);
            logger.setAdditive(additive);
            events.stop();
        }
    }
}
