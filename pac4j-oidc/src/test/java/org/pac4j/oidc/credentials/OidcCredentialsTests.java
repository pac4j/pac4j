package org.pac4j.oidc.credentials;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.oauth2.sdk.Scope;
import com.nimbusds.oauth2.sdk.token.BearerAccessToken;
import com.nimbusds.oauth2.sdk.token.RefreshToken;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.val;
import org.apache.commons.lang3.SerializationUtils;
import org.junit.jupiter.api.Test;
import org.pac4j.test.util.TestsConstants;
import org.pac4j.core.util.serializer.JsonSerializer;
import org.pac4j.oidc.profile.OidcProfile;

import java.io.Serial;
import java.io.Serializable;
import java.text.ParseException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Tests {@link OidcCredentials}.
 *
 * @author Jerome Leleu
 * @since 1.9.2
 */
public final class OidcCredentialsTests implements TestsConstants {

    private static final String ID_TOKEN = """
        eyJhbGciOiJub25lIiwidHlwIjoiSldUIn0.eyJpc3MiOiJodHRwczovL2p3dC1pZHAuZXhhbX
        BsZS5jb20iLCJzdWIiOiJtYWlsdG86cGVyc29uQGV4YW1wbGUuY29tIiwibmJmIjoxNDQwMTEyMDE1LCJleHAiOjE0NDAxMTU2
        MTUsImlhdCI6MTQ0MDExMjAxNSwianRpIjoiaWQxMjM0NTYiLCJ0eXAiOiJodHRwczovL2V4YW1wbGUuY29tL3JlZ2lzdGVyIn0.""";

    @Test
    public void testSerialization() throws ParseException {
        val credentials = new OidcCredentials();
        credentials.setCode(VALUE);
        credentials.setAccessToken(new BearerAccessToken(VALUE, 0L, Scope.parse("oidc email")).toJSONObject());
        credentials.setRefreshToken(new RefreshToken(VALUE).toJSONObject());
        credentials.setIdToken(ID_TOKEN);
        val credentials2 = SerializationUtils.roundtrip(credentials);
        assertEquals(credentials.getAccessToken(), credentials2.getAccessToken());
        assertEquals(credentials.getRefreshToken(), credentials2.getRefreshToken());
        assertEquals(credentials.toIdToken().getParsedString(), credentials2.toIdToken().getParsedString());
    }

    @Test
    void distinguishesCredentialsFromImplicitFlow() {
        val firstId = new OidcCredentials().setIdToken("first-id-token");
        val secondId = new OidcCredentials().setIdToken("second-id-token");
        assertNotEquals(firstId, secondId);

        firstId.setAccessTokenObject(new BearerAccessToken("first-access", 60, Scope.parse("openid")));
        val otherAccess = new OidcCredentials().setIdToken("first-id-token");
        otherAccess.setAccessTokenObject(new BearerAccessToken("second-access"));
        assertNotEquals(firstId, otherAccess);

        val serializer = new JsonSerializer(OidcCredentials.class);
        val restored = serializer.deserializeFromString(serializer.serializeToString(firstId));
        assertEquals(firstId, restored);
        assertEquals(firstId.hashCode(), restored.hashCode());
    }

    @Test
    void distinguishesCredentialsFromRefreshFlow() {
        val firstRefresh = new OidcCredentials();
        firstRefresh.setRefreshTokenObject(new RefreshToken("first-refresh-token"));
        val secondRefresh = new OidcCredentials();
        secondRefresh.setRefreshTokenObject(new RefreshToken("second-refresh-token"));
        assertNotEquals(firstRefresh, secondRefresh);
        assertEquals(firstRefresh, SerializationUtils.roundtrip(firstRefresh));
    }

    @Test
    void preservesCodeIdentityAfterTokenExchange() {
        val extracted = new OidcCredentials().setCode("sample-code");
        val validated = new OidcCredentials().setCode("sample-code").setIdToken(ID_TOKEN);
        validated.setAccessTokenObject(new BearerAccessToken("sample-access"));
        validated.setRefreshTokenObject(new RefreshToken("sample-refresh"));
        assertEquals(extracted, validated);
        assertEquals(extracted.hashCode(), validated.hashCode());
    }

    @Test
    void formatsCredentialsForDiagnostics() {
        val credentials = new OidcCredentials().setCode("sample-code").setIdToken(ID_TOKEN).setRefreshedCredentials(true);
        credentials.setAccessTokenObject(new BearerAccessToken("sample-access"));
        credentials.setRefreshTokenObject(new RefreshToken("sample-refresh"));
        assertEquals("OidcCredentials(refreshedCredentials=true)", credentials.toString());
    }

    @Test
    public void testJsonSerializationOfOidcCredentials() throws Exception {
        val oidcCredentials = new OidcCredentials();
        oidcCredentials.setCode("authcode");
        oidcCredentials.setAccessToken(new BearerAccessToken("value", 0L, Scope.parse("oidc email")).toJSONObject());
        oidcCredentials.setIdToken(ID_TOKEN);
        val oidcProfile = new OidcProfile();
        oidcProfile.setId("id");
        oidcProfile.setIdTokenString(oidcCredentials.toIdToken().serialize());
        val container = new Container(oidcProfile, List.of(oidcCredentials));
        val jsonSerializer = new JsonSerializer(Container.class);
        val jsonContainer = jsonSerializer.serializeToString(container);
        val result = jsonSerializer.deserializeFromString(jsonContainer);
        assertNotNull(result);
    }

    @Test
    public void testJsonSerializationOfOidcCredentialsWithTyping() throws Exception {
        val oidcCredentials = new OidcCredentials();
        oidcCredentials.setCode("authcode");
        oidcCredentials.setAccessToken(new BearerAccessToken("value", 0L, Scope.parse("oidc email")).toJSONObject());
        oidcCredentials.setIdToken(ID_TOKEN);
        val oidcProfile = new OidcProfile();
        oidcProfile.setId("id");
        oidcProfile.setIdTokenString(oidcCredentials.toIdToken().serialize());
        val container = new Container(oidcProfile, List.of(oidcCredentials));
        val jsonSerializer = new JsonSerializer(Container.class);
        jsonSerializer.getObjectMapper().enableDefaultTyping(ObjectMapper.DefaultTyping.NON_FINAL);
        val jsonContainer = jsonSerializer.serializeToString(container);
        val result = jsonSerializer.deserializeFromString(jsonContainer);
        assertNotNull(result);
    }

    @Getter
    @Setter
    @AllArgsConstructor
    @NoArgsConstructor
    static class Container implements Serializable {
        @Serial
        private static final long serialVersionUID = 7527789439433199010L;
        public OidcProfile profile;
        public List<OidcCredentials> credential;
    }
}
