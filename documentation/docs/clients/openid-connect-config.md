---
layout: doc
title: OpenID Connect / Advanced configuration
seo_title: "Advanced OIDC configuration for Java clients | pac4j"
description: "Configure OpenID Connect client authentication, state, nonce, signing algorithms, tokens and key rotation with pac4j-oidc."
---

See also:

<p> &nbsp; &#9656; <a href="openid-connect.html">OpenID Connect client for Java</a></p>
<p> &nbsp; &#9656; <a href="openid-connect-clients.html">Basic configuration and OIDC clients</a></p>
<p> &nbsp; &#9656; <a href="openid-connect-federation.html">OIDC federation support</a></p>

<hr/>

Once the client can log in, you may need to adapt it to your provider: how it authenticates at the token endpoint, which signing algorithms it accepts, or how long the user profile stays valid. These settings belong to `OidcConfiguration`.


## 1) Client authentication method

### a) `client_secret_basic` / `client_secret_post`

At the token endpoint, the client authenticates with its `clientId` and `secret`. Choose the method your provider expects with `setClientAuthenticationMethod`: `client_secret_basic` sends them in the HTTP Authorization header, while `client_secret_post` sends them in the request body.

```java
config.setClientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC); // or CLIENT_SECRET_POST
```


### b) `client_secret_jwt`

For `client_secret_jwt`, configure the signing algorithm (HS256 by default). For both `client_secret_jwt` and `private_key_jwt`, the audience of the JWT is the token endpoint of the provider, or its issuer with OpenID Federation. For `client_secret_jwt`, you can define another audience with `setAudience`.

```java
oidcConfiguration.setClientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_JWT);

val clientSecretJwtConfig = new ClientSecretJwtClientAuthnMethodConfig().setJwsAlgorithm(JWSAlgorithm.HS256);
oidcConfiguration.setClientSecretJwtClientAuthnMethodConfig(clientSecretJwtConfig);
```


### c) `private_key_jwt`

For `private_key_jwt`, configure `org.pac4j.oidc.config.method.PrivateKeyJwtClientAuthnMethodConfig` with a JWKS containing the client's private signing key. The key must have `"use": "sig"`. Use `setKid` to select it by its identifier. The signing algorithm comes from the JWK's `alg` or is inferred from the key.

```java
val jwks = new JwksProperties("classpath:/static/op/keystore.jwks");
jwks.setKid("cas-qGcosGMN");
val privateKeyJwtConfig = new PrivateKeyJwtClientAuthnMethodConfig(jwks);
config.setClientAuthenticationMethod(ClientAuthenticationMethod.PRIVATE_KEY_JWT);
config.setPrivateKeyJwtClientAuthnMethodConfig(privateKeyJwtConfig);
```

You can also use the relying party's JWKS. If the configured file does not exist, pac4j generates a signing key and writes the JWKS to that file.

```java
config.getRpJwks().setPath("file:./metadata/rpjwks.jwks").setKid("defaultjwks0326");
config.setClientAuthenticationMethod(ClientAuthenticationMethod.PRIVATE_KEY_JWT);
config.setPrivateKeyJwtClientAuthnMethodConfig(new PrivateKeyJwtClientAuthnMethodConfig(config));
```

By default, the client authentication JWT is valid for 60 seconds and is renewed when it is within 10 seconds of expiration. To adjust these intervals:

```java
privateKeyJwtConfig.setValidity(120);
privateKeyJwtConfig.setKeyClockSkew(5);
```

To disable expiration-based renewal, call `privateKeyJwtConfig.setUseExpiration(false)`.

If your configuration supports several client authentication methods, supply them with `setSupportedClientAuthenticationMethods`.


## 2) State/Nonce

To supply a custom `state` value:

```java
config.setWithState(true);
config.setStateData("custom-state-value");
```

If the provider does not return the original `nonce` when refreshing an ID token, you can disable that check for refreshes:

```java
config.setUseNonceOnRefresh(false);
```


## 3) Algorithms

You can choose the algorithm (matched against the OP metadata) to verify the ID token signatures:

```java
config.setIdTokenSigningAlgorithm(JWSAlgorithm.RS256);
```

You can also choose the algorithm (matched against the OP metadata) to sign the request objects:

```java
config.setRequestObjectSigningAlgorithm(JWSAlgorithm.RS256);
```

The request object is signed with the key from the RP JWKS (`config.getRpJwks()`), so configure that key as well as the algorithm.


## 4) Tokens

The `OidcProfile` expiration is driven by the access token. When the access token is received, its lifetime is extracted:
either from the `expires_in` field returned by the token endpoint, or, if not present, from the `exp` claim of the access token JWT itself.

This value is used to set the profile's expiration date. As a consequence, `profile.isExpired()` returns `true` when the access token has expired,
which in turn triggers the refresh token flow (if a refresh token is available) to silently obtain a new access token and keep the user's session alive.

By default, the local session expires when the access token does, but this can be disabled using:

```java
config.setExpireSessionWithToken(false);
```

To treat the token as expired a little earlier, set `tokenExpirationAdvance` in seconds. The default is `0`; this example advances expiration by 10 seconds:

```java
config.setTokenExpirationAdvance(10);
```

When validating an ID token at login, allow for a difference between the provider's clock and your application's clock with:

```java
// 1 minute
config.setMaxClockSkew(60);
```

Unsigned ID tokens (`alg=none`) are refused unless you explicitly allow them. The following setting accepts them without signature validation:

```java
config.setAllowUnsignedIdTokens(true);
```


## 5) Other settings

For provider parameters without a dedicated setter, use `addCustomParam(String key, String value)`:

```java
// select display mode: page, popup, touch, and wap
config.addCustomParam("display", "popup");
// select prompt mode: none, consent, select_account
config.addCustomParam("prompt", "none");
```

You can disable the call to the user info endpoint using:

```java
config.setCallUserInfoEndpoint(false);
```

The client validates each back-channel logout token before using its session ID.

To use Pushed Authorization Requests (PAR):

```java
config.setPushedAuthorizationRequest(true);
```

To rename claims, supply a mapping from each source claim to its destination name:

```java
config.setMappedClaims(mapping);
```

The pushed authorization, token and UserInfo requests can be changed just before they are sent with an
`HttpInterceptor`. It receives the Nimbus `HTTPRequest` (to which the request must be cast), on which the HTTP settings of the configuration
(timeouts, SSL socket factory, hostname verifier) are already applied, and the `CallContext`:

```java
config.setHttpInterceptor((request, ctx) ->
    ((HTTPRequest) request).setHeader("X-Request-Id", UUID.randomUUID().toString()));
```

The interceptor can also handle the response, a Nimbus `HTTPResponse`, by overriding its `handleResponse` method: returning `true`
makes the request configured and sent again, once. This is how [DPoP](dpop.html) is supported.


## 6) Keys rotation

The federation keys are reloaded when the entity statement expires. The generic RP keys used to sign request objects, and the keys used for `private_key_jwt`, are only loaded at startup: changing those files alone does not reload them.


## 7) Logging

The messages exchanged with the browser and the OpenID provider are logged raw on the `PROTOCOL_MESSAGE.OIDC` logger, at
DEBUG level. The client secret and the client assertion are masked, and the `Authorization` header is not logged:

```properties
logging.level.PROTOCOL_MESSAGE.OIDC=DEBUG
```

The `PROTOCOL_MESSAGE.OIDC` logger is a child of `PROTOCOL_MESSAGE`, which enables the messages of all protocols at once.
Messages are logged as they travel, tokens included: enable these logs to diagnose, not permanently in production.
