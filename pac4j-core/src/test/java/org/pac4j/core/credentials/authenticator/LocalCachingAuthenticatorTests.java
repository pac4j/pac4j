package org.pac4j.core.credentials.authenticator;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.BadgeCredentials;
import org.pac4j.core.credentials.Credentials;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.credentials.UsernamePasswordCredentials;
import org.pac4j.core.exception.CredentialsException;
import org.pac4j.core.profile.CommonProfile;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.core.store.Store;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Test cases for {@link LocalCachingAuthenticator}.
 *
 * @author Misagh Moayyed
 * @since 1.8
 */
@SuppressWarnings("unchecked")
public class LocalCachingAuthenticatorTests {

    private static class OnlyOneCallAuthenticator implements Authenticator {

        private int n = 0;

        @Override
        public Optional<Credentials> validate(final CallContext ctx, final Credentials credentials) {
            if (n > 0) {
                throw new IllegalArgumentException("Cannot call validate twice");
            }
            credentials.setUserProfile(new CommonProfile());
            n++;
            return Optional.of(credentials);
        }
    }

    private static class SimpleUPAuthenticator implements Authenticator {

        @Override
        public Optional<Credentials> validate(final CallContext ctx, final Credentials credentials) {
            UserProfile profile = new CommonProfile();
            profile.setId(((UsernamePasswordCredentials) credentials).getUsername());
            credentials.setUserProfile(profile);
            return Optional.of(credentials);
        }
    }

    private final Authenticator delegate = new SimpleUPAuthenticator();

    private final UsernamePasswordCredentials credentials = new UsernamePasswordCredentials("a", "a");

    @Test
    public void preservesAnEmptyDelegateResult() {
        Store<Credentials, UserProfile> store = mock(Store.class);
        val authenticator = new LocalCachingAuthenticator(Authenticator.NEVER_VALIDATE, store);

        val result = authenticator.validate(null, credentials);

        assertTrue(result.isEmpty());
        verify(store, never()).set(any(), any());
    }

    @Test
    public void returnsCredentialsWithoutWritingAnAbsentProfile() {
        Store<Credentials, UserProfile> store = mock(Store.class);
        val authenticator = new LocalCachingAuthenticator(Authenticator.ALWAYS_VALIDATE, store);

        assertSame(credentials, authenticator.validate(null, credentials).orElseThrow());
        verify(store, never()).set(any(), any());
    }

    @Test
    public void returnsReplacementCredentialsOnSuccessiveValidations() {
        val replacement = new TokenCredentials("example-token");
        replacement.setUserProfile(new CommonProfile());
        val authenticator = new LocalCachingAuthenticator((ctx, input) -> Optional.of(replacement), 10, 1, TimeUnit.MINUTES);

        assertSame(replacement, authenticator.validate(null, credentials).orElseThrow());
        assertSame(replacement, authenticator.validate(null, credentials).orElseThrow());
        assertFalse(authenticator.isCached(credentials));
    }

    @Test
    public void allowsCacheOperationsBeforeFirstValidation() {
        val first = new LocalCachingAuthenticator(delegate, 10, 1, TimeUnit.MINUTES);
        val second = new LocalCachingAuthenticator(delegate, 10, 1, TimeUnit.MINUTES);

        assertAll(() -> assertFalse(first.isCached(credentials)),
            () -> assertDoesNotThrow(() -> second.removeFromCache(credentials)));
    }

    @Test
    public void testDoubleCalls() {
        val authenticator = new OnlyOneCallAuthenticator();
        val localCachingAuthenticator = new LocalCachingAuthenticator(authenticator, 10, 10, TimeUnit.SECONDS);
        localCachingAuthenticator.init();
        final Credentials credentials1 = new UsernamePasswordCredentials("a", "a");
        localCachingAuthenticator.validate(null, credentials1);
        final Credentials credentials2 = new UsernamePasswordCredentials("a", "a");
        localCachingAuthenticator.validate(null, credentials2);
    }

    @Test
    public void validatesATokenOnlyOnce() {
        val authenticator = new LocalCachingAuthenticator(new OnlyOneCallAuthenticator(), 10, 1, TimeUnit.MINUTES);
        val first = authenticator.validate(null, new TokenCredentials("token")).orElseThrow();
        val second = authenticator.validate(null, new TokenCredentials("token")).orElseThrow();

        assertNotSame(first, second);
        assertEquals(first.getUserProfile(), second.getUserProfile());
        assertFalse(authenticator.isCached(new TokenCredentials("other")));
    }

    @Test
    public void keepsTheChangesMadeByARequestOutOfTheCachedProfile() {
        val authenticator = new LocalCachingAuthenticator(delegate, 10, 1, TimeUnit.MINUTES);

        for (var request = 1; request <= 3; request++) {
            val profile = authenticator.validate(null, new UsernamePasswordCredentials("a", "a")).orElseThrow().getUserProfile();
            assertEquals("a", profile.getId());
            assertNull(profile.getClientName());
            assertTrue(profile.getRoles().isEmpty());

            profile.setClientName("client");
            profile.addRole("role");
        }
    }

    @Test
    public void validatesADPoPBoundTokenEachTime() {
        val authenticator = new LocalCachingAuthenticator((ctx, input) -> {
            ((TokenCredentials) input).setTokenConfirmation(Map.of("jkt", "thumbprint"));
            input.setUserProfile(new CommonProfile());
            return Optional.of(input);
        }, 10, 1, TimeUnit.MINUTES);

        for (var i = 0; i < 2; i++) {
            val validated = (TokenCredentials) authenticator.validate(null, new TokenCredentials("token")).orElseThrow();
            assertTrue(validated.getDpopBound());
        }
        assertFalse(authenticator.isCached(new TokenCredentials("token")));
    }

    @Test
    public void distinguishesTheUsersWhenTheCredentialsDoNotDefineTheirEquality() {
        val authenticator = new LocalCachingAuthenticator((ctx, input) -> {
            val badge = ((BadgeCredentials) input).getBadge();
            if ("unknown".equals(badge)) {
                return Optional.empty();
            }
            val profile = new CommonProfile();
            profile.setId(badge);
            input.setUserProfile(profile);
            return Optional.of(input);
        }, 10, 1, TimeUnit.MINUTES);

        for (val badge : List.of("alice", "bob")) {
            val validated = authenticator.validate(null, new BadgeCredentials(badge)).orElseThrow();
            assertEquals(badge, validated.getUserProfile().getId());
        }
        assertTrue(authenticator.validate(null, new BadgeCredentials("unknown")).isEmpty());
        assertFalse(authenticator.isCached(new BadgeCredentials("alice")));
    }

    @Test
    public void testNoCache() {
        val authenticator = new
                LocalCachingAuthenticator(this.delegate, 10, 2, TimeUnit.SECONDS);
        authenticator.init();

        assertFalse(authenticator.isCached(this.credentials));
    }

    @Test
    public void testValidateAndCache() {
        val authenticator = new
                LocalCachingAuthenticator(this.delegate, 10, 2, TimeUnit.SECONDS);
        authenticator.init();

        authenticator.validate(null, this.credentials);
        assertTrue(authenticator.isCached(this.credentials));
    }

    @Test
    public void testValidateAndCacheSwitchDelegate() {
        val authenticator = new
                LocalCachingAuthenticator(this.delegate, 10, 2, TimeUnit.SECONDS);
        authenticator.init();

        authenticator.validate(null, this.credentials);
        assertTrue(authenticator.isCached(this.credentials));
        authenticator.setDelegate(new ThrowingAuthenticator());
        authenticator.validate(null, this.credentials);
        assertTrue(authenticator.isCached(this.credentials));
    }

    @Test
    public void testValidateAndNoCacheSwitchDelegate() {
        assertThrows(CredentialsException.class, () -> {
            val authenticator = new
                    LocalCachingAuthenticator(this.delegate, 10, 2, TimeUnit.MINUTES);
            authenticator.init();
            authenticator.validate(null, this.credentials);
            assertTrue(authenticator.isCached(this.credentials));
            authenticator.setDelegate(new ThrowingAuthenticator());
            authenticator.removeFromCache(this.credentials);
            authenticator.validate(null, this.credentials);
        });
    }

    @Test
    public void testValidateAndCacheAndRemove() {
        val authenticator = new
                LocalCachingAuthenticator(this.delegate, 10, 2, TimeUnit.SECONDS);
        authenticator.init();

        authenticator.validate(null, this.credentials);
        assertTrue(authenticator.isCached(this.credentials));
        authenticator.removeFromCache(this.credentials);
        assertFalse(authenticator.isCached(this.credentials));
    }

    @Test
    public void testValidateAndExpire() {
        val authenticator = new
                LocalCachingAuthenticator(this.delegate, 10, 500, TimeUnit.MILLISECONDS);
        authenticator.init();

        authenticator.validate(null, this.credentials);
        assertTrue(authenticator.isCached(this.credentials));
        try {
            Thread.sleep(600);
        } catch (final InterruptedException e) {
            throw new RuntimeException(e);
        }
        assertFalse(authenticator.isCached(this.credentials));
    }

    private static class ThrowingAuthenticator implements Authenticator {

        @Override
        public Optional<Credentials> validate(final CallContext ctx, Credentials credentials) {
            throw new CredentialsException("fail");
        }
    }
}
