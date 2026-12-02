package org.pac4j.core.authorization.generator;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.CommonProfile;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.profile.service.ProfileService;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public final class LoadLinkedUserAuthorizationGeneratorTests {

    private final ProfileService<CommonProfile> service = mock();
    private final CommonProfile authenticated = new CommonProfile();
    private final CommonProfile linked = new CommonProfile();

    @Test
    public void looksUpRawProfileIdByDefault() {
        authenticated.setClientName("corp");
        authenticated.setId("123");
        when(service.findByLinkedId("123")).thenReturn(linked);

        val generator = new LoadLinkedUserAuthorizationGenerator(service);
        assertSame(linked, generator.generate(null, authenticated).orElseThrow());
    }

    @Test
    public void looksUpIdReturnedByOverride() {
        authenticated.setClientName("corp");
        authenticated.setId("123");
        when(service.findByLinkedId("corp#123")).thenReturn(linked);

        val generator = new LoadLinkedUserAuthorizationGenerator(service) {
            @Override
            protected String retrieveProfileId(final UserProfile profile) {
                return profile.getClientName() + "#" + profile.getId();
            }
        };
        assertSame(linked, generator.generate(null, authenticated).orElseThrow());
    }
}
