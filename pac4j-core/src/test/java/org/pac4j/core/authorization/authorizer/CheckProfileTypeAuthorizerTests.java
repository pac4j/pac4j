package org.pac4j.core.authorization.authorizer;

import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.CommonProfile;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.test.context.session.MockSessionStore;

import java.io.Serial;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link CheckProfileTypeAuthorizer}.
 *
 * @author Jerome Leleu
 * @since 1.8.1
 */
public final class CheckProfileTypeAuthorizerTests {

    private static class FakeProfile1 extends CommonProfile {
        @Serial
        private static final long serialVersionUID = 593942762996944056L;

        public FakeProfile1() {}
    }

    private static class FakeProfile2 extends CommonProfile {
        @Serial
        private static final long serialVersionUID = -7923087937494697612L;

        public FakeProfile2() {}
    }

    @Test
    public void testGoodProfile() {
        Authorizer authorizer = new CheckProfileTypeAuthorizer(FakeProfile1.class, FakeProfile2.class);
        final List<UserProfile> profiles = new ArrayList<>();
        profiles.add(new FakeProfile1());
        assertTrue(authorizer.isAuthorized(null, new MockSessionStore(), profiles));
    }

    @Test
    public void testBadProfileType() {
        Authorizer authorizer = new CheckProfileTypeAuthorizer(FakeProfile1.class);
        final List<UserProfile> profiles = new ArrayList<>();
        profiles.add(new FakeProfile2());
        assertFalse(authorizer.isAuthorized(null, new MockSessionStore(), profiles));
    }

    @Test
    public void testNoConfiguredProfileType() {
        Authorizer authorizer = new CheckProfileTypeAuthorizer();
        assertFalse(authorizer.isAuthorized(null, new MockSessionStore(), List.of(new CommonProfile())));
    }

    @Test
    public void testSuperClassProfileDoesNotMatchASubClassType() {
        Authorizer authorizer = new CheckProfileTypeAuthorizer(FakeProfile1.class);
        final List<UserProfile> profiles = new ArrayList<>();
        profiles.add(new CommonProfile());
        assertFalse(authorizer.isAuthorized(null, new MockSessionStore(), profiles));
    }

    @Test
    public void testSubClassProfileMatchesASuperClassType() {
        Authorizer authorizer = new CheckProfileTypeAuthorizer(CommonProfile.class);
        final List<UserProfile> profiles = new ArrayList<>();
        profiles.add(new FakeProfile1());
        assertTrue(authorizer.isAuthorized(null, new MockSessionStore(), profiles));
    }
}
