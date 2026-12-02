---
layout: doc
title: MongoDB
seo_title: "MongoDB authentication and user profiles in Java | pac4j"
description: "Use pac4j-mongo and MongoProfileService to authenticate users and manage profiles stored in MongoDB from your Java application."
---

*pac4j* allows you to validate username/password and create, update and delete users on a MongoDB database.

## 1) Dependency

You need to use the following module: `pac4j-mongo`.

**Example (Maven dependency):**

```xml
<dependency>
    <groupId>org.pac4j</groupId>
    <artifactId>pac4j-mongo</artifactId>
    <version>${pac4j.version}</version>
</dependency>
```

## 2) `MongoProfileService`

The [`MongoProfileService`](https://github.com/pac4j/pac4j/blob/master/pac4j-mongo/src/main/java/org/pac4j/mongo/profile/service/MongoProfileService.java) allows you to:

- validate a username/password on a MongoDB database (it can be defined as the `Authenticator` for HTTP clients which deal with `UsernamePasswordCredentials`)
- create, update or delete a user in the MongoDB database.

It works with a [`MongoProfile`](https://github.com/pac4j/pac4j/blob/master/pac4j-mongo/src/main/java/org/pac4j/mongo/profile/MongoProfile.java).

It is built from a `com.mongodb.MongoClient`.

**Example:**

```java
MongoClient mongoClient = new MongoClient(server, port);
MongoProfileService mongoProfileService = new MongoProfileService(mongoClient);
```

The users are managed in a `users` database in a `users` collection, but both can be changed via the `setUsersDatabase(String)` and `setUsersCollection(String)` methods.
As well as the `id`, `username` and `password` attribute names using the `setIdAttribute`, `setUsernameAttribute` and `setPasswordAttribute` methods.

The service reads and writes the whole profile in the `serializedprofile` field. Support for the legacy mode ended in v7. If your application stored profile attributes in individual document fields, populate `serializedprofile` for every existing user before upgrading. Preserve the profile IDs and keep the existing login and password fields separate.

This `MongoProfileService` supports the use of a specific [`PasswordEncoder`](../authenticators.html#2-passwordencoder) to encode the passwords in the MongoDB database.

Since v6.5, `JsonSerializer` is the default for `serializedprofile`. If you still have profiles stored with Java serialization, migrate them to JSON before upgrading because pac4j v7 removes `JavaSerializer`, the component that reads the old format.
