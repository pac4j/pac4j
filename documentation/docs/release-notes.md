---
layout: doc
title: Release notes
seo_title: "Release notes for Java security and authentication | pac4j"
description: "Review pac4j release notes for supported Java lines, including authentication features, security fixes, dependency updates and API changes."
---

### JDK21:

**v7.0.0**:
- Updated to JDK21
- Full code review with AI:
  - dead code is removed and Lombok syntax sugars are used as much as possible
  - bug fixes across client reinitialization, callback and logout redirects, session renewal, profile serialization (including dates and other typed attributes), [profile loading after a direct authentication](security-filter.html#3-authentication-cases), [token caching](authenticators.html#1-dealing-with-performance-issues), rejection of blank usernames and passwords in `*ProfileService`, malformed profile attributes (ignored instead of failing the login), CSRF token expiration, blank `WWW-Authenticate` header on 401 responses, and [profile retrieval by type](profile-manager.html#1-retrieval)
  - security hardening across resource type detection, token and client secret redaction in logs, token and signature validation, JDBC parameter binding for SAML metadata, cache control headers (path parameters are ignored when detecting static resources), and permissions of the generated keystore and private key files (run `chmod 600` on the existing ones)
  - the test suite grew from 1,662 to 2,503 tests (+51%)
- With OpenID Federation, client authentication JWTs now use the provider issuer as their sole audience.
- SAML authentication requests now ask for the response at the callback URL, even if your service provider metadata file declares another URL. Use `SAML2Configuration.setAssertionConsumerServiceUrl(...)` to keep the declared one.
- SAML identity provider metadata are now downloaded through the JVM proxy (`http.proxyHost` or `https.proxyHost`) when one is defined. If this proxy cannot reach the identity provider, add its host to `http.nonProxyHosts`.
- The parameters of the CAS login and logout URLs are now inserted before the fragment. A login page with a route after the `#` (like `https://sso/#/login`) must read `service` from the query string of the page instead of its route.
- With the `GenericOAuth20Client`, an attribute mapped to a path is now left out when this path is missing from the response. It no longer takes the value of the property with the same name.
- `QQClient` now rejects the login when the QQ profile API returns an error.
- `toString()` now only returns the identifier and the client name of an OAuth or OpenID Connect profile. Use `getAttributes()` and `getRoles()` to display the other data.
- Removed `BitbucketClient` and its profile classes from `pac4j-oauth` because Bitbucket Cloud retired its 1.0 API.
- Removed `WindowsLiveClient` and its profile classes from `pac4j-oauth` because Microsoft retired the Live Connect API.
- Removed `YahooClient` and its profile classes from `pac4j-oauth` because Yahoo retired the Social Directory API.
- In custom subclasses of `OidcOpMetadataResolver`, override `createTokenValidator(OIDCProviderMetadata metadata)` and use the supplied metadata to build the validator.
- In custom subclasses of `DPoPHttpInterceptor`, `retrieveNonce(...)` now receives the HTTP status of the response as its first parameter.
- Removed the shared `INSTANCE` constants of `AnonymousClient`, `AnonymousCredentials` and `AnonymousProfile`. Use their constructors instead. The credentials and the profile are now created for each request, so that roles and attributes are never shared between anonymous users.
- Removed `Config.withClients(Clients)`. Use `new Config(clients)` to create a configuration or `config.setClients(clients)` to update an existing one.
- Removed the `with…` copy methods from `OAuth20Configuration` and its provider-specific subclasses. Use the corresponding setters on the existing instance, for example `config.setWithState(true)` or `facebookConfig.setLimit(50)`.
- Removed the `with…` copy methods from `OidcConfiguration`, `AppleOidcConfiguration`, `AzureAd2OidcConfiguration` and `KeycloakOidcConfiguration`. Use the corresponding setters on the existing instance, for example `azureConfig.setTenant(tenant)`.
- Removed the `with…` methods from `SAML2Configuration` except for `withMetadataGenerator(...)`. Use setters such as `config.setForceAuth(true)` to update an instance.
- Removed `SAML2UrlResource.canEqual(Object)`. Resource equality now follows Spring’s URL-based `UrlResource.equals(Object)`.
- Removed the `AzureAd2OidcConfiguration(OidcConfiguration)` copy constructor. Create an Azure AD configuration with `new AzureAd2OidcConfiguration(tenant)` and apply the desired settings with its setters.
- `InterceptingHttpClient.executeAsync(...)` now throws `UnsupportedOperationException`. Use synchronous requests when calling ScribeJava with a pac4j OAuth HTTP interceptor.
- Lombok-generated setters now support chaining across pac4j. Update custom implementations of `UserProfile.setRemembered`, `UserProfile.setClientName`, `UserProfile.setLinkedId` and `Pac4jSAMLResponse.setRedirectUrl` to return `this`.
- Added `UserProfile.getFullId()` to distinguish users across named clients. Profile type restoration accepts both full IDs and existing typed IDs.
- Added `getAuthenticationAttribute(String)` and `getAuthenticationAttributes()` to `UserProfile` to read authentication attributes directly. Custom implementations of `UserProfile` must provide both methods or inherit them from `BasicUserProfile`.
- Added `ProfileManagerFactory.build(Config, FrameworkParameters)` to create a profile manager using the configured web context and session store factories.
- Upgraded the Apereo CAS client from 4.0.4 (JDK 17) to 4.1.0 (JDK 21) in `pac4j-cas`.
- Upgraded the EUDI SD-JWT library from v0.21.0 to v1.0.0 in `pac4j-openid4vp`. As this dependency is optional, upgrade it in your application too.
- Replaced JDBI with JDBC in `pac4j-sql`.
- Moved the public constants from `OidcConfiguration` to `org.pac4j.oidc.util.OidcConstants`. Update references and static imports to use the interface.
- Replaced `VpTransaction.copy()` with `copyForWalletResponse()`, which copies the pending request and starts with empty response fields.
- Remove deprecated components:
  - The legacy attribute-mapping mode of `AbstractProfileService`, including `setAttributes(...)` and the LDAP, SQL and MongoDB service constructors accepting an attribute list. Before upgrading, migrate existing profiles stored as individual attributes to `serializedprofile` (JSON by default).
  - `JavaSerializer`. Use `JsonSerializer` for JSON data. Migrate existing Java-serialized data before switching formats.
  - The `pac4j-config` module. Define your configuration programmatically.
  - The deprecated `CommonHelper` string and collection methods. Use Apache Commons Lang `StringUtils` for `isBlank`, `isNotBlank`, `substringBefore`, `substringAfter` and `substringBetween`. Replace `ifBlank` with `StringUtils.defaultIfBlank`, `areEquals` with `Objects.equals`, `areNotEquals` with `!Objects.equals(...)` and `isNotEmpty` with `!CommonHelper.isEmpty(...)`.
  - `BaseClient.setAuthorizationGenerator(...)` and `BaseClient.addAuthorizationGenerators(...)`. Use `addAuthorizationGenerator(...)` to append each generator.
  - The `Config` constructors that accepted a map of authorizers. Call `setAuthorizers(map)` after construction.
  - `DefaultConfigFactory`. To reuse an existing configuration, use `ConfigFactory factory = parameters -> config;`.
  - The getter and setter for `SpringResourceLoader.minimumDelayBetweenChangeDetectionInMilliseconds`. Remove this setting from your configuration. The minimum interval between checks is 2 seconds before the first successful load and 60 seconds thereafter.
  - The resource and path accessors specific to `JwksProperties` and `KeystoreProperties`. Use `getResource()`, `setResource(...)` or `setPath(...)`. For a classpath resource, pass `"classpath:" + path` to `setPath`.
  - The class `org.pac4j.oidc.config.PrivateKeyJWTClientAuthnMethodConfig` and the interface `IPrivateKeyJwtClientAuthnMethodConfig`. Use `org.pac4j.oidc.config.method.PrivateKeyJwtClientAuthnMethodConfig` with a `JwksProperties` containing the location of the private signing key and its optional key ID.
  - The `OidcConfiguration.logoutValidation` setting. Back-channel logout tokens are always validated.
  - The `OidcConfiguration` accessors for `preferredJwsAlgorithm` (including `setPreferredJwsAlgorithmAsString`) and `privateKeyJWTClientAuthnMethodConfig`. Use the corresponding `idTokenSigningAlgorithm` and `privateKeyJwtClientAuthnMethodConfig` accessors.
  - `OidcConfiguration.findResourceRetriever()`. Use `getResourceRetriever()` after the configuration has been initialized.
  - `KeycloakRolesAuthorizationGenerator(String)`. Pass the client's `OidcConfiguration` so the generator can validate the access token before extracting roles.
  - `IOidcOpMetadataResolver.getClientAuthentication()`. Use `getClientAuthenticationTokenEndpoint()`.
  - The `OidcTrustAnchorProperties` constructors taking a JWKS path or Spring resource, and the `getJwksResource()`, `setJwksResource(...)` and `setJwksPath(...)` methods. Use `OidcTrustAnchorProperties(String, JwksProperties)` or configure the JWKS through `getJwks()`.
  - The deprecated `SAML2Configuration` constructors and accessors for the keystore, metadata and clock skew. Use `SAML2Configuration(KeystoreProperties, ResourceProperties)`, `getKeystore()`, `getIdentityProviderMetadata()`, `getServiceProviderMetadata()` and `clockSkewSeconds`.
  - `SAML2ResponseValidator.setAcceptedSkew(long)`. Use `setClockSkewSeconds(long)`.
  - `SAML2KeystoreGenerator`, `BaseSAML2KeystoreGenerator` and `SAML2FileSystemKeystoreGenerator`. Use `KeystoreGenerator`, `BaseKeystoreGenerator` and `FileSystemKeystoreGenerator` from `org.pac4j.core.keystore.generation`, respectively.
  - `SAML2Utils.logProtocolMessage(XMLObject)`. Use `SAML2ProtocolMessages.sent(message)` for outgoing messages and `SAML2ProtocolMessages.received(message)` for incoming messages.
  - `org.pac4j.jwt.util.JWKHelper`. Use `org.pac4j.core.util.JwkHelper` with the same method names.
- `JwtAuthenticator` now requires encrypted JWTs by default when an encryption configuration is defined. Call `setEncryptionRequired(false)` to restore the previous behavior.


### JDK17:

**v6.7.2**:
- SAML SSO now accepts a response addressed to either `Location` or `ResponseLocation` when the service provider advertises two distinct URLs.
- <u>Security</u> — OpenID Federation refreshes trust chains before expiration. If renewal fails, new authentications can use the cached chain only until its signed expiration.
  This change removes the protected fields `clientAuthToken`, `clientAuthPar`, `tokenValidator`, and `trustChain` and the protected `setChainExpirationTime` method from `OidcFederationOpMetadataResolver`. Subclasses overriding `registerClient` or `createTokenValidator` must now accept a `ResolutionResult` or `OIDCProviderMetadata` parameter, respectively.
  Configure the refresh margin with `OidcFederationOpMetadataResolver.setRefreshMargin(Duration)`. The default is two minutes.

**v6.7.1**:
- <u>Security</u>: use defined service URL for `DirectCasClient`
- Improve `LoadLinkedUserAuthorizationGenerator`
- If the SAML client cannot reach the IdP metadata URL on first load, the exception now includes the URL and the underlying connection error.

**v6.7.0**:
- Added the DPoP (RFC 9449) client support via the new `pac4j-dpop` module: set a `DPoPHttpInterceptor` on the OAuth or OIDC configuration to enable it (the nonce required by a server is handled, and the proofs and nonces are logged on the `PROTOCOL_MESSAGE.DPOP` logger)
- Added the DPoP (RFC 9449) server support in the `pac4j-dpop` module: the `DirectDPoPAuthClient` authenticates an access token sent with the `DPoP` scheme after its `DPoPAuthExtractor` has checked the proof (claims, signature, `ath`, `jkt` and single use via a `Store`). A stateless nonce is required when a `nonceSecret` is defined, and renewed in advance in the response to an accepted request
- Introduced the `HttpInterceptor` to customize, using `CallContext`, every request sent to the OAuth server (an `OAuthHttpRequest`) and the OIDC pushed authorization, token and UserInfo requests (a Nimbus `HTTPRequest`), and to handle their response, possibly sending the request again once. `OAuthConfiguration.buildService`, `OidcAuthenticator.refresh`, `OidcProfileCreator.callUserInfoEndpoint` and `OidcRedirectionActionBuilder.buildAuthenticationRequestUrl` now take a `CallContext`.
- The ScribeJava HTTP client used by the OAuth clients can be defined via the `httpClient` property of the `OAuthConfiguration`.
- Fix the `DefaultCsrfTokenGenerator` with `rotateTokens` disabled: an expired CSRF token is now renewed instead of being returned forever, which made every POST/PUT/PATCH/DELETE request of the session fail
- Fix a race condition in the `AzureAdIdTokenValidator` and the `AzureAdLogoutTokenValidator`: with the multi-tenant `{tenantid}` issuer, concurrent logins or back-channel logouts from different tenants could wrongly reject a valid token
- SAML logout now rejects ambiguous or badly encoded parameter names in HTTP-Redirect messages
- Improved `ConcurrentMapStore` write performance: each write checks a single bucket for expired entries, the buckets being checked in turn (`AbstractConcurrentMapStore.purgeExpired()` now purges one bucket per call)
- Warn when `IpExtractor` receives a comma-separated IP address list
- <u>Security</u>: fix the Ok profile URL to HTTPS (`OkClient`)
- <u>Security</u>: fix bypass for specific OIDC / `HeaderClient` scenario

**v6.6.1**:
- The `JwtAuthenticator` now rejects a JWT whose `nbf` (not before) date is in the future
- The `JwtAuthenticator` now accepts a clock skew (`clockSkewSeconds`, 60 seconds by default) when checking the `exp` and `nbf` dates
- The SAML `acceptedSkew` property is renamed `clockSkewSeconds` in the `SAML2Configuration` and the `SAML2ResponseValidator`: the `getAcceptedSkew()`, `setAcceptedSkew(...)` and `withAcceptedSkew(...)` methods are deprecated
- The custom SAML response validators must implement `setClockSkewSeconds(...)` and use the protected `clockSkewSeconds` field (formerly `acceptedSkew`)
- SAML: the signature of the logout requests/responses received with the HTTP-Redirect binding (in the URL) is now checked
- SAML: a warning is logged when an unsigned `LogoutRequest` is accepted thanks to its `SessionIndex` (this tolerance may be removed in a future version)
- SAML: with a message store, the `InResponseTo` of the bearer subject confirmation is now checked against the authentication request sent
- SAML: the new `allowUnsolicitedResponses` property (`true` by default) of the `SAML2Configuration` allows to reject the unsolicited responses (it requires a message store)
- SAML: when an assertion has several `AudienceRestriction`, the SP entity ID must now be in each of them

**v6.6.0**:
- Moved most test components from the `org.pac4j.test` package of the `pac4j-core` module into the new `pac4j-test` module (only `MockWebContext`, `MockSessionStore`, `TestsConstants` and `TestsHelper` remain in `pac4j-core`)
- Update dependencies. Especially Spring v7: although the project is built against this version, you may use older versions of Spring
- Rework the `SpringResourceLoader` behavior to improve the OIDC/SAML metadata loading resilience:
  - retry every 2 seconds before anything has been loaded
  - retry every 60 seconds after the first loading and return the old data in case of error
  - the `minimumDelayBetweenChangeDetectionInMilliseconds` property is deprecated and ignored (with a warning)
- Fix OpenID federation forced signing of the auth request object for explicitly registered clients when it is not mandatory
- OIDC's login hints can be provided dynamically as a `login_hint` request attribute
- Only empty credentials or a `CredentialsException` (from the `CredentialsExtractor` or the `Authenticator`) now block further authentication attempts of an indirect client: any other exception allows a retry.
- Added the `ConcurrentMapStore`, a `Store` expiring its entries (without any additional dependency), and the `AbstractConcurrentMapStore` for the values carrying their own expiration date
- The `DefaultSessionLogoutHandler` now uses a `ConcurrentMapStore` by default (30 minutes, no maximum size) instead of a `GuavaStore`: the `pac4j-core` module no longer needs Guava, unless a `GuavaStore` is configured
- Updated the `JwkHelper`:
  - `buildSignedJwt` can now publish in the `x5c` header the certificate chain the signing key carries, for the protocols binding the identity of the signer to a certificate rather than to a key
  - the new `resolveSigningKey` method reads the signing key from a JWKS, or from a keystore when the JWKS is not defined, the logic the OpenID federation used to hold
  - the new `generateKey` method creates a signature key for a given algorithm, and `loadJwkFromOrCreateJwks` takes an optional algorithm for the key it creates when none exists yet, the default staying RSA-2048
  - a signing key loaded from a keystore now carries the whole certificate chain of its entry, intermediate authorities included, instead of the certificate of the alias alone
- Added the OpenID4VP protocol support via the new `pac4j-openid4vp` module and the `EudiWalletClient`, `OpenId4VpClient` and `OpenId4VpDcApiClient` clients (+ `OpenId4VpConfiguration` and `OpenId4VpDcApiConfiguration` configurations)
- Added the `ResourceProperties` to define a resource by its path (`new ResourceProperties(path)`); the `KeystoreProperties` and `JwksProperties` now extend it (`new KeystoreProperties(path)`, `new JwksProperties(path)`): use `getResource()`, `setResource(...)` and `setPath(...)`, the `getKeystoreResource()`, `setKeystoreResource(...)`, `setKeystorePath(...)`, `getJwksResource()`, `setJwksResource(...)` and `setJwksPath(...)` methods being deprecated
- The SAML identity and service provider metadata are now defined by `ResourceProperties`: use `getIdentityProviderMetadata()` and `getServiceProviderMetadata()`, the `SAML2Configuration` constructors and methods based on a `Resource` or a path for the keystore or the metadata being deprecated in favor of the `SAML2Configuration(KeystoreProperties, ResourceProperties)` constructor
- The JWKS of an OpenID federation trust anchor is now defined by `JwksProperties`: use `getJwks()` and the `OidcTrustAnchorProperties(String, JwksProperties)` constructor, the `getJwksResource()`, `setJwksResource(...)` and `setJwksPath(...)` methods and the other constructors being deprecated
- The messages exchanged by the SAML, CAS, OAuth, OpenID Connect and OpenID4VP supports are logged raw on the `PROTOCOL_MESSAGE.SAML`, `PROTOCOL_MESSAGE.CAS`, `PROTOCOL_MESSAGE.OAUTH`, `PROTOCOL_MESSAGE.OIDC` and `PROTOCOL_MESSAGE.OPENID4VP` loggers (all children of the `PROTOCOL_MESSAGE` logger), at DEBUG level, one line per message with its direction, the secrets of the application being masked (see the `ProtocolMessages` class and the `SAML2ProtocolMessages`, `CasProtocolMessages`, `OAuthProtocolMessages`, `OidcProtocolMessages` and `OpenId4VpProtocolMessages` classes): they are no longer logged on the loggers of the SAML, CAS, OAuth and OIDC classes, and `SAML2Utils.logProtocolMessage` is deprecated
- Normalize path in `JEEContext.getPath()`
- `JwtAuthenticator`: reject RSA/EC-only encryption without a signature; warn for other encryption-only configurations

**v6.5.9**:
- <u>Security fix</u>: always apply the CSRF protection for direct clients after an indirect client authentication

**v6.5.8**:
- <u>Security fix</u>: the logout redirect URL is rejected if it contains a control character or a space (the browsers strip tabs and new lines before parsing a URL, which allowed an open redirect with `/<TAB>/evil.example.org`)

**v6.5.7**:
- OIDC: ProfileCreator - skip nonce when Bearer Access Token is used
- SAML: OpenSAML can be initialized when a standalone Apache Xerces is on the classpath

**v6.5.6**:
- <u>Security fixes</u>/hardenings:
  - an unsigned SAML `LogoutRequest` can no longer destroy a session based on the `NameID` (when the IdP sends no `SessionIndex`) unless the signature is validated
  - fix an open redirect in the logout
  - fix the reversed profile type check of the `CheckProfileTypeAuthorizer` (this may change the outcome of existing type checks in both directions)
  - the OIDC callback no longer accepts an access token without an authorization code or an ID token
  - the UserInfo subject is now compared to the ID token subject if available
  - the Keycloak access token is now validated before its roles are added to the profile (no role is added if it cannot be validated)
  - display a warning if no `state` parameter is enabled for the OAuth 2 protocol
- Upgrade `httpclient5` (and `httpclient5-cache`) to v5.6.4 and `httpcore5` to v5.4.3 as a precaution against three CVEs (CVE-2026-54399, CVE-2026-54428, CVE-2026-71290)
- `JEESessionStore`: Consider invalidated session in set method (handle `IllegalStateException`)

**v6.5.5**:
- OpenID federation: trust anchors can now be defined only by their URLs (without specifying the JWKS) although it is better to have the JWKS out of band

**v6.5.4**:
- Improve JWT warning messages
- OIDC attribute names can be mapped via the `OidcConfiguration.setMappedClaims` method

**v6.5.3**:
- SAML protocol:
  - fix missing `InResponseTo` attribute in logout responses
  - fix `PROTOCOL_MESSAGE` logging and Velocity deprecations

**v6.5.2**:
- Fix OpenID federation explicit registration request Content-Type value to `application/entity-statement+jwt`
- Fix OpenID federation explicit registration response Content-Type validation to expect `application/explicit-registration-response+jwt`
- Added missing audience claim to the OpenID federation explicit registration request
- respect `scope`, `token_endpoint_auth_method`, `request_object_signing_alg`, `id_token_signed_response_alg` and `response_types` claims from OpenID federation explicit registration response

**v6.5.1**:
- <u>Security fix</u> on the `pac4j-core` module

**v6.5.0**:
- Removed the GAE, CouchDB and SpringBoot modules
- Created the `org.pac4j.test` package for test components in the `pac4j-core` module instead of `test-jar` modules
- Removed the shading Maven phase
- Update PMD plugin (v3.28.0)
- Deprecated the legacy attribute-mapping mode for LDAP, SQL and MongoDB profile services (removed in v7.0.0).
- Default serializer for `(Ldap|Db|Mongo)ProfileService` is `JsonSerializer` (`JavaSerializer` is deprecated)
- Fix missing JWKS for request object signing
- OpenID Federation support:
  - saves the received secret into a file during an explicit registration
- Generalized the `Announcement` concept to existing warnings here and there

**v6.4.3**:
- Update announcements

**v6.4.2**:
- Removes initialization check on the SP provider metadata resource/path (SAML support)
- Fix bug in `OidcConfiguration.toString()`
- Announcement on breaking changes

**v6.4.1**:
- Ensures proper initialization of `SAML2Configuration`
- Expires the entity statement after `validityInDays` in `DefaultEntityConfigurationGenerator`
- <u>Security fixes</u> on the `pac4j-core` and `pac4j-ldap` modules

**v6.4.0**:
- Upgrade to Shiro v2.1 for security reasons. Defaults remain the ones of Shiro v1.13 though and will change in a future major version.
- Add the `encryptionRequired` flag (by default `false`) for the `JWtAuthenticator`
- `KeystoreGenerator` and its implementation `FileSystemKeystoreGenerator` are now in the core (copy/pasted from the SAML components)
- OIDC support:
  - `get/setPreferredJwsAlgorithm` is deprecated in favor of `get/setIdTokenSigningAlgorithm`
  - it supports the `private_key_jwt` authentication method via the `PrivateKeyJwtClientAuthnMethodConfig` (`PrivateKeyJWTClientAuthnMethodConfig` is deprecated)
  - it supports the request object signing (on the authorization URL) via the `config.setRequestObjectSigningAlgorithm`
  - it supports the PAR mechanism on the authorization URL
- Support for the OpenID Connect Federation protocol v1.0
- Improve object initialization by avoiding re-entrant calls
- Limit detection change in `SpringResourceLoader` (interval: 60s)
- The `JWKHelper` (`pac4j-jwt`) is deprecated and replaced by `JwkHelper` (in `pac4j-core`) for `pac4j-jwt` and `pac4j-oidc`
- The `pac4j-gae`, `pac4j-couchdb` and `pac4j-springboot` modules are deprecated and will be removed in the next version 6.5.0
- The `pac4j-javaee` module is deprecated and you should upgrade to the `pac4j-jakartaee` module
- The `pac4j-config` module is deprecated: you should define your pac4j configuration programmatically

**v6.3.4**:
- Upgrade Jackson to v2.21.1 (annotations to v2.21)

**v6.3.3**:
- <u>Security fix</u> on the `pac4j-jwt` module

**v6.3.2**:
- Reinforce security in `PathMatcher`
- OIDC: Manage PrivateJWTKey expiration

**v6.3.1**:
- OIDC: Support `login_hint` parameter for authentication requests
- SAML2: Support `Subject` element when building SAML2 `AuthnRequest` objects
- Fix duplication on SAML metadata merge for SP

**v6.3.0**:
- OIDC: Fix rejected logout token (back-channel logout, OIDC)
- OIDC: Deprecate OidcConfiguration#logoutValidation
- Use an empty string instead of `null` if need be for the conditional `Authorization` header (issue with Play)
- Fix uninitialized components required for handling http artifact (SAML protocol)
- Add `<meta charset>` tag to request saved during authentication

**v6.2.2**:
- Fix the X509 `SubjectDN` parsing
- OIDC: Allow to ignore nonce for idToken on refresh
- Properly handle spaces in keytab path

**v6.2.1**:
- Fix the SAML `IssueInstant` check
- Fix the conditional `Authorization` header

**v6.2.0**:
- Only return an `Authorization` header when there is no credentials or when credentials are invalid (for `DirectBasicAuthClient`, `DirectBearerAuthClient` and `DirectDigestAuthClient`)

**v6.1.4**:
- Downloading SAML2 metadata over a URL is able to support SSL context and hostname verification options when checking for metadata updates.
- Fix the `SAMLSOAPDecoderBodyHandler` initialization (in the `Pac4jHTTPPostDecoder`)

**v6.1.3**:
- SAML2 operations that use `FilesystemMetadataResolver` are replaced with a DOM parser instead.
- OIDC: prevent creating a profile from an unvalidated access token

**v6.1.2**:
- Use the configured scope in OpenID Connect authenticator
- Fix the `getFullRequestURL` method
- Fixes setting proper implementation of `OidcOpMetadataResolver` in `OidcConfiguration` and its descendants when `internalInit` is called with `forceReinit` set to true
- SAML2 metadata URLs can be downloaded and resolved concurrently if the URL resource supports the `Accept-Ranges` header as `bytes`.
- SAML2 clients that point to the same SP metadata resource can be merged together so the final SP metadata may reference all clients.
- SAML2 `BasicParserPool` is adjusted to have a larger pool size.
- SAML2 client fields and references are only initialized if they are undefined.
- There is `SAML2DelegatingMetadataResolver` that delegates resolution tasks to an existing metadata resolver.
- There is `SAML2InMemoryMetadataGenerator` that keeps data in memory and acts as a virtual generator.
- Removal of various code constructs in favor of Lombok.

**v6.1.1**:
- Protect the `getRequestAttribute` method for Jetty 12.0.8+
- Fix bug for HTML values in POST forms

**v6.1.0**:
- Deprecate basic `CommonHelper` methods in favor of `commons-lang3`
- Allow serializing SAML2Profiles using the JsonSerializer with default typing

**v6.0.7**:
- SAML2: `maximumAuthenticationLifetime` is set to `0` by default to disable the validation of `authnInstant` in SAML2 assertions.

**v6.0.6**:
- <u>Security fix</u>: cannot accept empty OIDC credentials

**v6.0.5**:
- Allow to force the reloading of the SAML metadata
- Reinforce security by checking OIDC logout requests (can be disabled via `OidConfiguration.setLogoutValidation(false)`)
- Retrieving OIDC resources such as keys from a remote IDP now recognizes the OIDC configuration for remote hostname verification
- OAuth2 credentials can now be serialized from/to JSON correctly using an intermediate object to carry the access token
- Properly handle the common tenant for Microsoft Azure OIDC

**v6.0.4**:
- OIDC support: set the profile identifier from the subject of the userinfo endpoint if need be
- Fix: `StaticOidcOpMetadataResolver` should not enforce a discovery URI
- `OidcOpMetadataResolver`: secret is not mandatory for `private_key_jwt` client authentication method
- SAML2 support: service provider metadata can now be stored in AWS S3 buckets.
- Reinforce security on `JBCryptPasswordEncoder`

**v6.0.3**:
- Only 'SAML version 2' in metadata
- Fix `ConcurrentModificationException` in `ProfileManager.removeOrRenewExpiredProfiles`
- Add the `oidc.withState` config property
- De-duplicate user profile attribute values (avoid memory overconsumption)

**v6.0.2**:
- Fix NPE on `SAML2FileSystemMetadataGenerator`

**v6.0.1**:
- Fix the flatten OAuth profile attributes parsing (`CasOAuthWrapperClient`)
- Added the `setAccessTokenObject` and `setRefreshTokenObject` methods to the `OidcCredentials`
- Fix the `forceReinit` behavior on `OidcConfiguration`

**v6.0.0**:
- Based on JDK17
- Removed the deprecated `pac4j-saml`, `pac4j-cas` and `pac4j-springboot` modules
- Renamed the `pac4j-cas-clientv4` module as `pac4j-cas`
- Renamed the `pac4j-saml-opensamlv5` module as `pac4j-saml`
- Renamed the `pac4j-springbootv3` module as `pac4j-springboot`
- Removed the `JEESessionStore.INSTANCE`
- Removed deprecated concepts and components
- `Authenticator` now returns an `Optional<Credentials>`
- Usage of Lombok
- Removed `ProfileManagerFactoryAware`
- Removed `FindBest`
- Customisations for the endpoints/interceptors can only be done via the `Config` component and thanks to the `FrameworkParameters`
- Framework specificities (to set up by default) are specified in `org.pac4j.framework.adapter.FrameworkAdapterImpl` or `org.pac4j.jee.adapter.JEEFramworkAdapter` or `DefaultFrameworkAdapter`
- Renamed `defaultXXX` methods as `setXXXIfUndefined`
- Gather the web context, the session store and the profile manager factory in a `CallContext`
- `Client` interface:
  - Split the `getCredentials` method into the `getCredentials` and `validateCredentials` methods
  - Add a new `processLogout` method based on the `LogoutProcessor` component
- Renamed the `LogoutHandler` as `SessionLogoutHandler`
- Created the `SpringResourceLoader` for OIDC/SAML metadata loading: for the OIDC support, the `discoveryURI` can use the "file:", "classpath:" or "resource:" prefix in addition to HTTP/HTTPS URLs
- The `DefaultSessionLogoutHandler` smartly tries a front channel logout and then a back channel logout
- The `OidcProfile` will internally encode/decode codes, access and refresh tokens. Asking the profile to return back the actual object will effectively reconstruct it, to avoid issues with JSON serialization.
- Added `getQueryString` on the `WebContext`
- `X509CredentialsExtractor` is now given the ability to specify a custom header for certificate extraction.
- `Credentials` are now able to specify and carry their source, typically set by the credential extraction process.
- It is now possible to specify extraction modes for `FormExtractor`
- An `AutomaticFormPostAction` is inferred for SAML requests/responses
- The `SessionLogoutHandler` is now part of the `Config` (and may be set to `null`)

---

### JDK11:

**v5.8.0**:
- OIDC: Fix issue with rejected logout token (backchannel logout)

**v5.7.11**:
- <u>Security fix</u> on the `pac4j-core` module

**v5.7.10**:
- <u>Security fixes</u> on the `pac4j-core` and `pac4j-ldap` modules

**v5.7.9**:
- <u>Security fix</u> on the `pac4j-jwt` module

**v5.7.8**:
- Fix the X509 `SubjectDN` parsing
- Fix bug for HTML values in POST forms
- Fix the `getFullRequestURL` method
- OIDC: prevent creating a profile from an unvalidated access token

**v5.7.7**:
- <u>Security fix</u>: cannot accept empty OIDC credentials

**v5.7.6**:
- De-duplicate user profile attribute values (avoid memory overconsumption)
- OIDC support: set the profile identifier from the subject of the userinfo endpoint if need be
- `OidcAuthenticator`: secret is not mandatory for `private_key_jwt` client authentication method
- Reinforce security on `JBCryptPasswordEncoder`
- Reinforce security by checking OIDC logout requests (can be disabled via `OidConfiguration.setLogoutValidation(false)`)

**v5.7.5**:
- Add the `oidc.withState` config property

**v5.7.4**:
- Only 'SAML version 2' in metadata
- Fix `ConcurrentModificationException` in `ProfileManager.removeOrRenewExpiredProfiles`

**v5.7.3**:
- Fix the flatten OAuth profile attributes parsing (`CasOAuthWrapperClient`)
- Upgrade the `nimbus-jose-jwt` library to version `9.37.2` for security reasons

**v5.7.2**:
- Allow to disable user info endpoint calls (OIDC)
- Handle non-existing ID tokens (OIDC)
- Added prefixed `SessionStore`

**v5.7.1**:
- Allow to disable tokens rotation on the `DefaultCsrfTokenGenerator`

**v5.7.0**:
- The `oauth.getProfileCreator()` and the `oidc.getProfileCreator()` can directly be used in the `ParameterClient`, `HeaderClient` and `DirectBearerAuthClient` for bearer calls; Deprecated the `UserInfoOidcAuthenticator`
- Created a new `pac4j-saml-opensamlv5` module based on OpenSAML v5 (JDK 17)
- Created a new `pac4j-cas-clientv4` module based on the Apereo CAS client v4 (JDK 17)
- Deprecated old modules (`pac4j-javaee`, `pac4j-cas`, `pac4j-springboot` and `pac4j-saml`)
- SAML2 service provider metadata generators can be discovered using [Java's `ServiceLoader` API](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/util/ServiceLoader.html).
- Added support for `SAML2MongoMetadataGenerator` to manage SAML2 metadata via `pac4j-saml-opensamlv5`.
- Added support for `SAML2JdbcMetadataGenerator` to manage SAML2 metadata via `pac4j-saml-opensamlv5`.
- Added a `LocalCachingProfileCreator`
- Added the `PRIVATE_KEY_JWT` client authentication method support for the OIDC protocol
- Deprecated the `permission` concept in the user profile

**v5.6.1**:
- Allow to override the "computation" of the `defaultUrl` in the `DefaultLogoutLogic`
- <u>Security fix</u> on the `logoutUrlPattern`

**v5.6.0**:
- Added a new `pac4j-springbootv3` module for Spring Boot v3 (JDK 17)
- Can control if the CSRF token is added as an attribute (`true` by default), as a header (`false` by default) or as a cookie (`true` by default) for the `CsrfTokenGeneratorMatcher`
- Removed all `javax.annotation.Nullable` and `javax.annotation.Nonnull` references from the `pac4j-saml` module
- Added the `JEEAdapter` class in the `pac4j-core` module based on the `JEEAdapterImpl` class in the `pac4j-javaee` or `pac4j-jakartaee` module
- Removed unwanted "javax" dependencies
- Removed any `org.jasig.cas.client.util.CommonUtils` usage from the `pac4j-cas` module
- Added a `addClient` method to the `Clients` component
- Made the `Config` parameter optional for the `SecurityEndpointBuilder`

**v5.5.0**:
- Allow to override a default `Matcher` (even the `securityheaders` shortcut)
- Remove the deprecated `pac4j-jee` module
- Allow to include paths for the `PathMatcher`
- Add the `Pac4jConstants.EMPTY_STRING` constant
- Can set the content on the `BadRequestAction`, `ForbiddenAction`, `StatusAction` and `UnauthorizedAction` actions
- Add the new concept of `SessionStoreFactory` to replace any direct `SessionStore` instantiation
- Add a `SecurityEndpointBuilder` to help build configuration for security endpoints from multiple parameters
- Improve (SAML) user attribute types handling
- Use `destroySessionBack` on `DefaultLogoutHandler` when session can't be inferred from the Logout Request's context
- Fix "nosuchelement error" on `SessionStore.getSessionId(context, true)`

**v5.4.6**:
- Disable JWT access token parsing by default, use `OidcConfiguration.setIncludeAccessTokenClaimsInProfile` to re-enable.
- Upgrade nimbus-jwt to v9.24.2
- Deprecate the static methods: `Config.set|defaultProfileManagerFactory(name,ProfileManagerFactory)` in favor of the class methods: `config.set|defaultProfileManagerFactory(ProfileManagerFactory)`. Add the `config.defaultSessionStore(SessionStore)` method
- <div class="warning"><i class="fa fa-exclamation-triangle fa-2x" aria-hidden="true"></i> Upgrade to slf4j v2.0.0: be careful as it may break logging!</div>

**v5.4.5**:
- Deprecated the `new PathMatcher(regex)` constructor
- Fix NPE on JWT access token parsing

**v5.4.4**:
- Fixes the behavior of the `RequireAnyRoleAuthorizer` and `RequireAnyPermissionAuthorizer` with no roles or permissions
- Allows the `DefaultSAML2MetadataSigner` to accept a `SAML2Configuration`
- Fixes `pac4j-springboot` dependencies
- OIDC support: collect claims from the access token if it is a valid JWT

**v5.4.3**:
- Fix [CVE-2022-22968](https://spring.io/blog/2022/03/31/spring-framework-rce-early-announcement)

**v5.4.2**:
- Fix [CVE-2022-22965](https://spring.io/blog/2022/03/31/spring-framework-rce-early-announcement)

**v5.4.0**:
- Deprecated the `pac4j-jee` dependency (JEE components in the `org.pac4j.core` and `org.pac4j.saml` packages, based on the `javax.servlet-api` library v4) to be replaced by:
  - the `pac4j-javaee` dependency (JEE components in the `org.pac4j.jee` package, based on the `javax.servlet-api` library v4) or
  - the `pac4j-jakartaee` dependency (JEE components in the `org.pac4j.jee` package, based on the `jakarta.servlet-api` library v5)
- Refactored the SAML2 attributes conversion (from the SAML2 authn response) to rely on a defined `AttributeConverter` at the `SAML2Configuration` level
- Implemented RFC 9207 OAuth 2.0 Authorization Server Issuer Identification in `pac4j-oidc`

**v5.3.1**:
- Added Cronofy support (OAuth v2)
- Fully fix CVE-2021-44878 by checking the OIDC response type when creating the token validator

**v5.3.0**:
- `InitializableObject`: the number of attempts and the last attempt time are tracked and checked with the max attempts and the min time interval between attempts (for the CAS implementation)
- `InitializableObject`: allow re-initialization
- Refactor the `CasOAuthWrapperClient` configuration

**v5.2.1**:
- Update `log4j-to-slf4j` and `log4j-api` to v2.17.0 although only `log4j-core` has security vulnerabilities

**v5.2.0**:
- The JEE core components are now in the `pac4j-jee` dependency (and no longer in the `pac4j-core` dependency)
- CVE-2021-44878: reinforce security on the OIDC protocol support: the `none` algorithm must be explicitly accepted on client side (`allowUnsignedIdTokens`)

**v5.1.5**:
- Fixed a NPE on the `SAML2AuthnResponseValidator`
- Added the `setExpiration(Date)` method on the `OidcProfile`
- Fixed the `expireSessionWithToken` behavior for the `OidcProfile`
- Set the `secure` and `httpOnly` flag to `true` for the CSRF cookie
- Fix multi-values attribute duplication in `SAML2Profile`

**v5.1.4**:
- SAML2 configuration can now accept custom socket factories and hostname verification options
- Ability to ignore an existing authentication via the `loadProfilesFromSession` flag at the security filter level.

**v5.1.3**:
- Treat SAML partial logout responses as success

**v5.1.2**:
- Support SAML2 `Scoping` in authentication requests
- `WebContext` is now able to provide the request url directly
- Fix SAML2 response attributes resolution when using ADFS as IdP
- Add claims mapping for the OIDC support.

**v5.1.1**:
- Removed the ORCID OAuth client which no longer works. Use the `OidcClient` instead
- Fixed PKCE OIDC flow support
- Properly parse SAML complex attributes
- For the CAS server OIDC support: allow to disable the checking of authentication attempts

**v5.1.0**:
- SAML2 identity provider metadata resolver can optionally be forced to download the metadata again.
- SAML2 identity provider metadata resolver is given the ability to support `last-modified` attributes for URLs.
- SAML2 response validation can now disable the validation of `authnInstant` by assigning a zero/negative value to
  `SAML2Configuration#configuration.setMaximumAuthenticationLifetime()`. This setting should be used sparingly.
- Clients can be changed at any time in the `Clients` component

**v5.0.1**:
- Hazelcast-based implementation for SAMLMessageStore
- Added an option to tolerate missing SAML response `Destination` attribute
- SAML support: don't add the friendly name if it is the same as the (mapped) name (avoid duplication of values)
- Improve JWT parsing for nested attributes

**v5.0.0** (see: [what's new in pac4j v5?](/blog/what_s_new_in_pac4j_v5.html)):
- Upgraded to JDK 11
- Removed the `pac4j-saml-opensamlv3` and `pac4j-openid` modules
- Removed deprecated methods and classes
- Removed most generics
- Slightly refactored the auto-initialization
- Refactored the session management (mainly `ProfileManager` and `SessionStore`): reading in the web session does not create it while writing a non-null value in the session always creates it. The multi-profile and save-profile-in-session-or-not options can now be defined at the `Client` level, and no longer in the "security filter" and "callback endpoint". The `get(readFromSession)` and `getAll(readFromSession)` methods of the `ProfileManager` are replaced by the `getProfile()` and `getProfiles()` methods
- The SAML central logout does not perform any local logout
- When no authorizers are defined, one of the default authorizers is `isAuthenticated` if the `AnonymousClient` is not used
- Serialize profiles in JSON (instead of using the Java serialization) for the MongoDB, SQL, LDAP and CouchDB `ProfileService` supports; Added a `JsonSerializer` and turned the `JavaSerializationHelper` into a `JavaSerializer`; Removed the `ProfileServiceSerializer`
- Removed the 307 HTTP code for a new POST request after a POST request (use 200 instead)
- Turned the `UserProfile` component into a pure interface and use it as much as possible (especially in the `JwtGenerator` and `JwtAuthenticator`)
- The `ProfileHelper.restoreOrBuildProfile` method has been removed and the behavior is controlled by the `ProfileDefinition` and its `setRestoreProfileFromTypedId` method (enabled for JWT, disabled for others)
- Authorizers and matchers can be defined additionally with "+"
- CSRF security improvements proposed by Xhelal Likaj (https://github.com/xhlika): longer CSRF token values (32 bytes), CSRF tokens generated per HTTP request and with an internal expiration date (4 hours), CSRF token verification protected against time-based attacks
- Improved responses for unauthenticated users: 401 with "WWW-Authenticate" header or 403 to be compliant with the HTTP spec
- Default authorizers and matchers can be re-defined by users
- Separate the `SessionStore` from the `WebContext`
- Signing operations for SAML2 metadata can now be done using the existing default method or via XMLSec. The choice for the signer component can be decided via `SAML2Configuration`.
- Ability to specify the SAML2 SLO url in the `SAML2Configuration` and metadata.
- Options in `SAML2Configuration` to determine how to URLs should be compared when doing endpoint verifications with SAML2 responses.
- SAML2 logout validation can be given an expected destination so as to not just rely on the SLO endpoint defined in the SAML2 metadata.
- SAML2 requested authentication context class refs are now checked and enforced again in SAML responses.
- The presence of `NameID` elements in SAML2 responses is now made optional, if the `SAML2Configuration` is configured to build the final credential using a SAML2 attribute found in the assertion. If the attribute is not found or is undefined, `NameID` is expected as the default.
- Handle the "same site policy" in cookies (default: `lax`). Renamed `ContextHelper` as `WebContextHelper`
- Authentication requests for protocols that support forced/passive authentication can now be modified on a per-request basis using pre-defined HTTP attributes to control the type of authentication request sent to the provider.

---

### JDK8:

**v4.5.10**:
- <u>Security fix</u> on the `pac4j-ldap` module

**v4.5.9**:
- <u>Security fix</u> on the `pac4j-jwt` module

**v4.5.8**:
- Only 'SAML version 2' in metadata
- Fix `ConcurrentModificationException` in `ProfileManager.removeOrRenewExpiredProfiles`
- <u>Security fix</u>: cannot accept empty OIDC credentials

**v4.5.7**:
- <u>Security fix</u> on the `logoutUrlPattern`

**v4.5.6**:
- Fix [CVE-2022-22965](https://spring.io/blog/2022/03/31/spring-framework-rce-early-announcement)

- **v4.5.5**:
- Fix CVE-2021-44878

**v4.5.4**:
- Update `log4j-to-slf4j` and `log4j-api` to v2.17.0 although only `log4j-core` has security vulnerabilities

**v4.5.1**:
- Removed the ORCID OAuth client which no longer works. Use the `OidcClient` instead
- Fixed PKCE OIDC flow support

**v4.5.0**:
- SAML2 identity provider metadata resolver can optionally be forced to download the metadata again.
- SAML2 identity provider metadata resolver is given the ability to support `last-modified` attributes for URLs.
- Improve JWT parsing for nested attributes
- Avoid NPE with `null` domain for cookies on `JEEContext`

**v4.4.0**:
- For SAML IdP metadata defined as files, the metadata are reloaded if the file is changed

**v4.3.0**:
- Added a `ChainingConverter` for attributes
- Fix expired access tokens for the OIDC protocol

**v4.2.0**:
- Apple SignIn support (OIDC protocol)
- Serialize profiles in JSON (instead of using the Java serialization) for the MongoDB, SQL, LDAP and CouchDB `ProfileService` supports

**v4.1.0** (see: [what's new in pac4j v4.1?](/blog/what_s_new_in_pac4j_v4_1.html)):
- The `RememberMeAuthorizationGenerator` is deprecated and will be removed in the next version (v5)
- The OpenID support (`YahooOpenIdClient`) is deprecated and will be removed in the next version (v5)
- The `ProfileManagerFactory2` is deprecated and will be removed in the next version (v5)
- Removed the `InternalAttributeHandler`
- The default matchers/authorizers are `securityHeaders`/`none` for web services instead of `csrfToken,securityHeaders`/`csrfCheck` for web applications

**v4.0.3**:
- Fix the expiration date for the SAML generated certificate
- Added a new `ValueRetriever` interface and its implementation `SessionStoreValueRetriever` for the OpenID Connect protocol
- Added support for PKCE to the OpenID Connect protocol [RFC-7636](https://tools.ietf.org/html/rfc7636)
- Improved handling of expired tokens in `OidcProfile`

**v4.0.2**:
- Fix the `ClassCastException` when receiving a SAML logout response
- Send the access token as a header for the `GithubClient`
- CAS front channel logout: fix the 401 error after the logout
- Fix default `CallbackUrlResolver` in `CasClient`

**v4.0.1**:
- Type parameters: add the `? extends Credentials` type parameter for the `Client` in the return type of the method `find` of the `ClientFinder` and add the `UserProfile` type parameter for the `ProfileManager` in the return type of the `getProfileManager` method of the `ProfileManagerFactoryAware*`
- Add setters on `Color`
- Pull the `pac4j-saml-opensamlv3` dependency instead of the `pac4j-saml` dependency
- Remove deprecated behaviors: the retrieval of one `CommonProfile` in request or session via the `ProfileManager` and the retrieval of a `String` as the requested URL
- The default client name parameter used for security has a new value (`force_client`) to avoid conflicting with the default client name parameter (`client_name`) used on the callback (the old value is still used as a fallback, but will be removed)
- Allow `pac4j-saml` to store and generate SAML metadata and keystores using a REST API and provide options for extensibility so custom components can be designed and injected to manage metadata artifacts externally. Resolution of SAML2 identity provider metadata can be controlled/overridden.
- Handle a strange use case for the `JEEContext` where the `request.getRequestURI()` returns a path starting with a double slash
- Can return a custom profile when the authentication fails or is cancelled ("silent login")
- Fix the CAS logout URL computation (for central logout without prefix)
- Introduce the `WebContextFactory` concept and the `JEEContextFactory` implementation

**v4.0.0**:
- Improved the profile manager configuration
- Renamed `J2E` components as `JEE`
- Started updating dependencies via Renovate
- A client can return any kind of profile (using a custom `AuthorizationGenerator` or `ProfileCreator`) and even a minimal user profile (`UserProfile`)
- HTTP actions are no longer applied automatically to the web context (the `setResponseStatus` and `writeResponseContent` methods have been removed from the `WebContext` interface), an `HttpActionAdapter` must be used for that. Multiple HTTP actions (inheriting from `HttpAction`) are created to handle the necessary HTTP actions. The `RedirectAction` is replaced by the new HTTP actions inheriting from `RedirectionAction`. The `redirect` method is renamed as `getRedirectionAction`
- By default, the CSRF check applies on the PUT, PATCH and DELETE requests in addition to the POST requests
- Renamed the `SAMLMessageStorage*` classes as `SAMLMessageStore*` (based on `Store`)
- For `Google2Client`, change profile URL from `https://www.googleapis.com/plus/v1/people/me` to `https://www.googleapis.com/oauth2/v3/userinfo`. This change is to prepare for the shutdown of Google plus API. This change will remove the `birthday` and `emails` attributes for `Google2Client`.
- For an AJAX request, only generates the redirection URL when requested (`addRedirectionUrlAsHeader` property of the `DefaultAjaxRequestResolver`)
- Updated the APIs to use `Optional` instead of returning `null`
- Use the 303 "See Other" and 307 "Temporary Redirect" HTTP actions after a POST request (`RedirectionActionHelper`)
- Handles originally requested URLs with POST method
- Add HTTP POST Simple-Sign protocol implementation
- Properly handle states and nonces for multiple OIDC clients
- A profile can be renewed by its client when it's expired
- Most web authorizers are now matchers. The default matchers are "securityHeaders,csrfToken" and the default authorizer is "csrfCheck". Use "none" for no matcher or authorizer
- Use the `FindBest` utility class to find the best adapter, logic...
- Support for the OIDC back-channel and front-channel logouts
- Load the profiles in the `ProfileManager` (from the session or not) like in the `DefaultSecurityLogic` via the `getLikeDefaultSecurityLogic` and `getAllLikeDefaultSecurityLogic` methods
- REVERT: remove the ID token in the `removeLoginData` method (previously `clearSensitiveData`)
- The `pac4j-saml` module is saved as the legacy `pac4j-saml-opensamlv3` module and upgraded to JDK 11 and OpenSAML v4

[&#9656; Previous versions...](release-notes-previous.html)
