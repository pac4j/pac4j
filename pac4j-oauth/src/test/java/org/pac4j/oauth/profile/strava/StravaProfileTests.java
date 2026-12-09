package org.pac4j.oauth.profile.strava;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.Gender;
import org.pac4j.core.util.serializer.JsonSerializer;

import java.net.URI;
import java.time.Instant;
import java.util.Date;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests athlete profile extraction and persistence for Strava.
 *
 * @author Jerome Leleu
 * @since 7.0.0
 */
class StravaProfileTests {

    private static final String ATHLETE = """
        {"id":42,"firstname":"Sam","lastname":"Lee","resource_state":3,"sex":"F","profile":"avatar/athlete/large.png",
         "created_at":"2020-03-01T10:00:00Z","updated_at":"2024-07-12T11:00:00Z","premium":false,
         "bikes":[{"id":"b1","resource_state":2,"name":"Road","primary":true}],
         "shoes":[{"id":"g1","name":"Trail","distance":3100}],
         "clubs":[{"id":7,"name":"City Club","profile_medium":"club/medium.png"}]}
        """;

    @Test
    void readsPicturesGenderAndDatesAfterJsonPersistence() {
        val profile = restoreAthlete();
        assertAll(() -> assertEquals(URI.create("avatar/athlete/large.png"), profile.getPictureUrl()),
            () -> assertEquals(Gender.FEMALE, profile.getGender()),
            () -> assertEquals(Date.from(Instant.parse("2020-03-01T10:00:00Z")), profile.getCreatedAt()),
            () -> assertEquals(Date.from(Instant.parse("2024-07-12T11:00:00Z")), profile.getUpdatedAt()));
    }

    @Test
    void readsGearAndClubsAfterJsonPersistence() {
        val profile = new StravaProfileDefinition().extractUserProfile(ATHLETE);
        assertSame(profile.getAttribute(StravaProfileDefinition.BIKES), profile.getBikes());
        assertSame(profile.getAttribute(StravaProfileDefinition.SHOES), profile.getShoes());
        assertSame(profile.getAttribute(StravaProfileDefinition.CLUBS), profile.getClubs());

        val restored = restoreAthlete();
        assertAll(() -> assertEquals("b1", restored.getBikes().getFirst().getId()),
            () -> assertEquals(3100L, restored.getShoes().getFirst().getDistance()),
            () -> assertEquals("club/medium.png", restored.getClubs().getFirst().getProfileMedium()));
    }

    @Test
    void roundTripsTheDerivedPropertiesWithJackson() throws Exception {
        val mapper = new ObjectMapper();
        val json = mapper.writeValueAsString(new StravaProfileDefinition().extractUserProfile(ATHLETE));
        val tree = mapper.readTree(json);
        assertFalse(tree.get("premium").booleanValue());
        assertEquals(2, tree.at("/bikes/0/resource_state").intValue());

        val restored = mapper.readValue(json, StravaProfile.class);
        assertEquals("Sam Lee", restored.getDisplayName());
        assertEquals("7", restored.getClubs().getFirst().getId());
        assertEquals(1, restored.getBikes().size());
    }

    @Test
    void readsTheSubscriptionFlagFromCurrentAndHistoricalAthletes() {
        val definition = new StravaProfileDefinition();
        assertAll(() -> assertEquals(Boolean.TRUE, definition.extractUserProfile("{\"id\":42,\"summit\":true}").isPremium()),
            () -> assertEquals(Boolean.FALSE, definition.extractUserProfile("{\"id\":42,\"summit\":false,\"premium\":true}").isPremium()),
            () -> assertEquals(Boolean.TRUE, definition.extractUserProfile("{\"id\":42,\"premium\":true}").isPremium()),
            () -> assertNull(definition.extractUserProfile("{\"id\":42}").isPremium()));
    }

    @Test
    void usesTheAvailableNameFields() {
        val definition = new StravaProfileDefinition();
        assertAll(() -> assertNull(definition.extractUserProfile("{\"id\":42}").getDisplayName()),
            () -> assertEquals("Sam", definition.extractUserProfile("{\"id\":42,\"firstname\":\"Sam\"}").getDisplayName()),
            () -> assertEquals("Lee", definition.extractUserProfile("{\"id\":42,\"lastname\":\"Lee\"}").getDisplayName()));
    }

    @Test
    void buildsTheAthleteUrlWhenTheIdAttributeIsRemapped() {
        val definition = new StravaProfileDefinition();
        definition.setAttributesMapper(Map.of(StravaProfileDefinition.ID, "athleteId"));
        val profile = definition.extractUserProfile(ATHLETE);
        assertEquals(42L, profile.getAttribute("athleteId"));
        assertEquals(URI.create("http://www.strava.com/athletes/42"), profile.getProfileUrl());
    }

    private static StravaProfile restoreAthlete() {
        val profile = new StravaProfileDefinition().extractUserProfile(ATHLETE);
        val serializer = new JsonSerializer(StravaProfile.class);
        return (StravaProfile) serializer.deserializeFromString(serializer.serializeToString(profile));
    }
}
