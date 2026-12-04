---
layout: doc
title: User profile
seo_title: "Java user profiles, attributes and roles | pac4j"
description: "Understand pac4j user profiles, identifiers, attributes, roles and authentication data, including CommonProfile and custom profile definitions."
---

When the user is successfully authenticated by *pac4j*, his data are retrieved from the identity provider and a user profile is built. His profile has:

- an identifier (`getId()`)
- attributes (`getAttributes()`, `getAttribute(name)`)
- authentication-related attributes (`getAuthenticationAttributes()`, `getAuthenticationAttribute(name)`)
- roles (`getRoles()`)
- a client name (`getClientName()`)
- a remember-me nature (`isRemembered()`)
- a linked identifier (`getLinkedId()`)

In fact, the root class of the profile hierarchy is the [`BasicUserProfile`](https://github.com/pac4j/pac4j/blob/master/pac4j-core/src/main/java/org/pac4j/core/profile/BasicUserProfile.java). It implements the [`UserProfile`](https://github.com/pac4j/pac4j/blob/master/pac4j-core/src/main/java/org/pac4j/core/profile/UserProfile.java) interface.

This is for specific use cases when you want a minimal user profile.

In the *pac4j* environment, the first user profile which must be considered is the [`CommonProfile`](https://github.com/pac4j/pac4j/blob/master/pac4j-core/src/main/java/org/pac4j/core/profile/CommonProfile.java) which defines the most common methods available in most profiles.

User profiles are managed via the [profile manager](profile-manager.html).

## 1) Identifier

`getId()` returns the user ID supplied by the identity provider. `getTypedId()` includes the profile class, so pac4j can recreate the original profile type. Two OIDC clients can produce the same typed ID if both use `OidcProfile` and their providers assign the same user ID.

Use `getFullId()` when you need an identifier unique across those clients. It includes the client name as well as the profile class and user ID. For example, a user authenticated by an OIDC client named `Staff` has the following identifiers.

```java
profile.getId()      // 00001
profile.getTypedId() // org.pac4j.oidc.profile.OidcProfile#00001
profile.getFullId()  // org.pac4j.oidc.profile.OidcProfile|Staff#00001
```

Keep client names stable when storing full IDs. Renaming a client changes its full IDs. If the profile has no client name, `getFullId()` returns its typed ID. Within a client name, `%` and `#` are encoded as `%25` and `%23`. The user ID is preserved verbatim, including any `#` or `|`.

`ProfileHelper.sanitizeIdentifier` extracts the user ID from either format for recognized profile class prefixes. Applications can adopt full IDs at their own pace. `JwtGenerator.generate(profile)` continues to use the typed ID as the JWT subject.


## 2) Attributes

User profiles have attributes, populated from the data retrieved from the identity provider (after conversion).
Multiple attributes with the same name and value of collection type can be (optionally) merged into a single attribute.
In particular it can be useful for identity providers that return roles in different single-element collections.


## 3) Authentication-related attributes

Some identity providers will include attributes related to the authentication itself, such as authentication method,
time period for which the authentication is valid, or metadata about the identity provider.  These attributes are stored
separately from the user's attributes.


## 4) Roles

Roles can be added to the user profile via the `addRole(role)` and `addRoles(roles)` methods.

They are generally computed in an [`AuthorizationGenerator`](clients.html#2-compute-roles).


## 5) Client name

During the login process, the name of the client is saved into the user profile via the `setClientName(name)` method and can be retrieved later on via the `getClientName()` method.


## 6) Remember-me

A user profile can be defined as remember-me as opposed to fully authenticated via the `setRemembered(boolean)` method. The `isRemembered()` method returns if the user profile is remembered.


## 7) Common methods of the `CommonProfile`

The `CommonProfile` has the following methods:

| Method | Type | Returns |
|--------|------|---------|
| `getEmail()` | `String` | The `email` attribute |
| `getFirstName()` | `String` | The `first_name` attribute |
| `getFamilyName()` | `String` | The `family_name` attribute |
| `getDisplayName()` | `String` | The `display_name` attribute |
| `getUsername()` | `String` | The `username` attribute |
| `getGender()` | [`Gender`](https://github.com/pac4j/pac4j/blob/master/pac4j-core/src/main/java/org/pac4j/core/profile/Gender.java) | The `gender` attribute |
| `getLocale()` | `Locale` | The `locale` attribute |
| `getPictureUrl()` | `URI` | The `picture_url` attribute |
| `getProfileUrl()` | `URI` | The `profile_url` attribute |
| `getLocation()` | `String` | The `location` attribute |
| `asPrincipal()` | `Principal` | An object containing the name of the current authenticated user |
| `isExpired()` | `boolean` | false if the current profile is expired |
{:.striped}

## 8) Profile definition

The profile class and attributes are defined via [`ProfileDefinition`](https://github.com/pac4j/pac4j/blob/master/pac4j-core/src/main/java/org/pac4j/core/profile/definition/ProfileDefinition.java) implementations.

The `setProfileFactory` method allows you to define the instance class to return for the user profile while the `primary` and `secondary` methods allow you to define attributes with their specific converters.

Many attribute converters already exist: [`BooleanConverter`](https://github.com/pac4j/pac4j/blob/master/pac4j-core/src/main/java/org/pac4j/core/profile/converter/BooleanConverter.java), [`ColorConverter`](https://github.com/pac4j/pac4j/blob/master/pac4j-core/src/main/java/org/pac4j/core/profile/converter/ColorConverter.java)... Check the [org.pac4j.core.profile.converter](https://github.com/pac4j/pac4j/tree/master/pac4j-core/src/main/java/org/pac4j/core/profile/converter) package.

As a result, the `newProfile` method returns a new class instance while the `convertAndAdd` methods convert the attributes if there is an associated converter and add them to the profile.

With `setRestoreProfileFromTypedId(true)`, pass either a typed ID or a full ID as the first argument to `newProfile` to recreate the original profile type. The JWT profile definition enables this option by default.

## 9) Profile hierarchy

In fact, most clients never return a `CommonProfile`, but specific profiles like the `FacebookProfile`, the `OidcProfile`... which:

- (partially) override the common methods of the `CommonProfile` with specific implementations
- add their specific getters for their specific attributes.


## 10) Linked identifier

The [`LoadLinkedUserAuthorizationGenerator`](https://github.com/pac4j/pac4j/blob/master/pac4j-core/src/main/java/org/pac4j/core/authorization/generator/LoadLinkedUserAuthorizationGenerator.java)
looks up the local account whose `linkedId` matches the authenticated profile's `getId()` by default. It replaces the authenticated profile with that local account, including its roles.

<div class="warning">
<i class="fa fa-exclamation-triangle fa-2x" aria-hidden="true"></i>
When using multiple identity providers, the default lookup requires profile IDs to be unique across all providers that share a linked account store.
If two providers issue the same ID to different users, both users can receive the same local account and its roles.
</div>

Register the generator on the client that owns the links, or configure a separate linked account store for each provider.
Registering the generator via `Clients.addAuthorizationGenerator(...)` applies it to every client in that group.

Since v6.7.1, you can also override the `retrieveProfileId(UserProfile profile)` method to return a key that identifies both the provider and the user.
Store that same key as the local account's `linkedId` and migrate any existing links before switching to the new lookup.
