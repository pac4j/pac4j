---
layout: doc
title: Profile manager
seo_title: "Manage authenticated user profiles in Java | pac4j"
description: "Use pac4j ProfileManager to retrieve and manage authenticated users, work with multiple profiles and customize profile management."
---

The profile manager is meant to deal with the user profile: it can be used to save or restore it.

Since pac4j 7.0, you can obtain the profile manager directly from the current request's `FrameworkParameters`.
The configured factories build the `WebContext` and the `SessionStore` for that request.

```java
var manager = config.getProfileManagerFactory().build(config, parameters);
```

## 1) Retrieval

You can use the `getProfile()` method to return only one profile and the `getProfiles()` method to retrieve all profiles.

Both methods read the profiles from the current request and from the web session. The ability to ignore the web session is back in pac4j 7.0 (it was `getAll(false)` in pac4j 4.x): use `getProfiles(false)` to only retrieve the profiles of the current request:

```java
List<UserProfile> profiles = manager.getProfiles(false);
```

This is useful when the [security filter](security-filter.html#3-authentication-cases) is configured to ignore the web session (`loadProfilesFromSession` set to `false`), as this setting does not apply to the profile manager.

The returned profiles are of type `UserProfile`, but they should be at least cast as `CommonProfile` to retrieve the most common attributes that all profiles share
or to their real types like a `FacebookProfile` in case of a Facebook authentication.

You may also use the `getProfile(class)` if you already know the type of the user profile.

```java
CasProfile profile = manager.getProfile(CasProfile.class).get();
```

It returns the first profile of this type, or an empty `Optional` if there is none, even if the user is authenticated with another type of profile.

## 2) Custom profile managers

By default, the profile manager is the [`ProfileManager`](https://github.com/pac4j/pac4j/blob/master/pac4j-core/src/main/java/org/pac4j/core/profile/ProfileManager.java) component.

In some *pac4j* implementations, there are specific profile managers: `UndertowProfileManager`, `ShiroProfileManager`, etc.

A custom profile manager can be instantiated via the following factory:

- `setProfileManagerFactory(final ProfileManagerFactory factory)`.

It can be set at components level (like for the logics) or at the `Config` level.
