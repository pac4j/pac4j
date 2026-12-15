---
layout: doc
title: Security filter
seo_title: "Protect Java application URLs with security filters | pac4j"
description: "Configure pac4j security filters to authenticate requests, apply authorizers and matchers, and handle login redirects or access-denied responses."
---

To protect URLs, a security filter is necessary that defines which authentication/authorization mechanisms are applied.

## 1) Behavior

By default, it relies on the `DefaultSecurityLogic` which has the following behaviour:

1. If the HTTP request matches the matchers configuration (or no matchers are defined), the security is applied. Otherwise, the user is automatically granted access.

2. First, if the user is not authenticated (no profile) and if some clients have been defined in the clients parameter, a login is tried for the direct clients.

3. Then, if the user has a profile, authorizations are checked according to the authorizers configuration. If the authorizations are valid, the user is granted access. Otherwise, a 403 error page is displayed.

4. Finally, if the user is not authenticated (no profile), he is redirected to the appropriate identity provider if the first defined client is an indirect one in the clients configuration. Otherwise, a 401 error page is displayed.

When the 401 HTTP status code is set, a `WWW-Authenticate` header is added with the value: `Bearer realm="pac4j"` if it does not already exist (to be compliant with the HTTP spec). A 403 HTTP status code can be used instead if the `WWW-Authenticate` header does not exist by setting: `HttpActionHelper.setAlwaysUse401ForUnauthenticated(false);`.

## 2) Options

The following options are available for the security filter. They can be defined via setters, constructors, servlet parameters, etc... depending on the *pac4j* implementation:

### a) config

It's the [security configuration](config.html).

### b) clients

It's a string of the list of the [client](clients.html) names (separated by commas) used for authentication. It is an optional parameter.

In all cases, this filter requires the user to be authenticated. Thus, if the `clients` is blank or not defined, the user must have been previously authenticated or a 401 error is returned.

A specific client may be chosen among all defined clients for the filter by using the request parameter: `force_client`.

### c) authorizers

It's a string of the list of the [authorizer](authorizers.html) names (separated by commas) used to check authorizations. It is an optional parameter.

By default, if the `authorizers` is blank or not defined, the `csrfCheck` authorizer is applied for web applications (at least one `IndirectClient` is defined or the user profile has been created by an `IndirectClient`) but not for web services.
The `isAuthenticated` authorizer is also applied by default if no `AnonymousClient` is configured.

You can also use the [out-of-the-box authorizers](authorizers.html#-default-authorizer-names), already available without defining them in the security configuration.
Start the `authorizers` string by "+" to add other authorizers to the default ones or without to replace them.

### d) matchers

It's the list of the [matcher](matchers.html) names (separated by commas) that the request must satisfy to check authentication/authorizations. It is an optional parameter.

By default, if the `matchers` is blank or not defined, the [`securityHeaders`](matchers.html#4-securityheaders) is applied and the `csrfToken` is applied only for web applications (at least one `IndirectClient` is defined).

You can also use the [out-of-the-box matchers](matchers.html#5-other-matchers), already available without defining them in the security configuration.
Start the `matchers` string by "+" to add other matchers to the default ones or without to replace them.

## 3) Authentication cases

The security filter can find the user in two places:

- the **web session**, which contains the profile saved by a previous login
- the **current request**, when a direct client authenticates it (from a bearer token, for example).

### a) Which profiles are used?

The `loadProfilesFromSession` property of the `DefaultSecurityLogic` defines whether the web session is read. It is `true` by default.

In the following table, Mary is the user already saved in the web session and Paul is the user authenticated for the current request by a direct client with its default settings:

| Case | `loadProfilesFromSession` | Profile in session | Direct authentication | Result |
|:---:|---|---|---|---|
| 1 | `true` (default) | none | fails or no credentials | not authenticated |
| 2 | `true` (default) | none | succeeds for Paul | Paul |
| 3 | `true` (default) | Mary | not tried (no or invalid credentials) | Mary |
| 4 | `true` (default) | Mary | not tried, even with valid credentials for Paul | Mary |
| 5 | `false` | none | fails or no credentials | not authenticated |
| 6 | `false` | none | succeeds for Paul | Paul |
| 7 | `false` | Mary (ignored) | fails or no credentials | not authenticated |
| 8 | `false` | Mary (ignored) | succeeds for Paul | Paul |

The resulting profiles are then checked by the authorizers. When the user is not authenticated, a 401 error is returned or a login is started if the first client is an indirect one.

In short:

- with `true`, the web session comes first: the direct clients are only tried if it contains no profile
- with `false`, the web session is ignored: the direct clients are tried for each request.

To ignore the web session, for a web service for example:

```java
config.setSecurityLogic(new DefaultSecurityLogic().setLoadProfilesFromSession(false));
```

Do not use `false` with an indirect client: the profile saved in the web session after the login would be ignored and the login would start again for each request.

### b) What happens to the web session?

After a successful direct authentication (cases 2, 6 and 8), two properties of the direct client define how its profile is saved:

| `saveProfileInSession` | `multiProfile` | Web session afterwards | Profiles used in case 8 |
|---|---|---|---|
| `false` (default) | `false` (default) or `true` | unchanged | Paul |
| `true` | `false` (default) | Paul, who replaces Mary | Paul |
| `true` | `true` | Mary and Paul | Mary and Paul |

In the last row, Mary is also used although `loadProfilesFromSession` is `false`, because the direct client is explicitly configured to add its profile to the ones of the web session.

### c) Using both profiles without saving

Before version 7, case 8 used both Paul and Mary. If you need this behavior, override the `loadProfiles` method, which is called after a successful direct authentication:

```java
val securityLogic = new DefaultSecurityLogic() {
    @Override
    protected List<UserProfile> loadProfiles(final CallContext ctx, final ProfileManager manager, final List<Client> clients) {
        return manager.getProfiles(); // from the request and the web session
    }
}.setLoadProfilesFromSession(false);
```

Be careful: most authorizers only need one matching profile. A role of Mary can then grant access to a request authenticated for Paul.

### d) In your application

The `loadProfilesFromSession` property only applies to the security filter. In your application, the [`ProfileManager`](profile-manager.html) still reads the web session by default:

- `getProfiles()` returns the profiles of the request and of the web session
- `getProfiles(false)` only returns the profiles of the request.
