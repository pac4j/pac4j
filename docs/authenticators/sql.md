---
layout: doc
title: Relational database
seo_title: "SQL database authentication in Java | pac4j"
description: "Authenticate Java application users against a relational database with pac4j-sql and DbProfileService, including password and profile configuration."
---

*pac4j* allows you to validate username/password and create, update and delete users on a SQL database.

## 1) Dependency

You need to use the following module: `pac4j-sql`.

**Example (Maven dependency):**

```xml
<dependency>
    <groupId>org.pac4j</groupId>
    <artifactId>pac4j-sql</artifactId>
    <version>${pac4j.version}</version>
</dependency>
```

## 2) `DbProfileService`

The [`DbProfileService`](https://github.com/pac4j/pac4j/blob/master/pac4j-sql/src/main/java/org/pac4j/sql/profile/service/DbProfileService.java) allows you to:

- validate a username/password on a relational database (it can be defined for HTTP clients which deal with `UsernamePasswordCredentials`)
- create, update or delete a user in the database.

It works with a [`DbProfile`](https://github.com/pac4j/pac4j/blob/master/pac4j-sql/src/main/java/org/pac4j/sql/profile/DbProfile.java).

It executes SQL directly through JDBC using the application's `javax.sql.DataSource` and JDBC driver.

**Example:**

```java
DataSource dataSource = JdbcConnectionPool.create("jdbc:h2:mem:test", dbuser, dbpwd);
DbProfileService dbProfileService = new DbProfileService(dataSource);
```

The `users` table in the database must be created with the following script:

```sql
CREATE TABLE users
(
  id varchar(255),
  username varchar(255),
  password varchar(255),
  linkedid varchar(255),
  serializedprofile varchar(10000)
);

ALTER TABLE users
	ADD PRIMARY KEY (id),
	ADD KEY username (username),
	ADD KEY linkedid (linkedid);
```

The name of the table in the database can be changed via the `setUsersTable` method. As well as the `id`, `username` and `password` columns using the `setIdAttribute`, `setUsernameAttribute` and `setPasswordAttribute` methods.

The service reads and writes the whole profile in the `serializedprofile` column. Support for the legacy mode ended in v7. If your application stored profile attributes in individual columns, populate `serializedprofile` for every existing user before upgrading. Preserve the profile IDs and keep the existing login and password fields separate.

This `DbProfileService` supports the use of a specific [`PasswordEncoder`](../authenticators.html#2-passwordencoder) to encode the passwords in the database.

Since v6.5, `JsonSerializer` is the default for `serializedprofile`. If you still have profiles stored with Java serialization, migrate them to JSON before upgrading because pac4j v7 removes `JavaSerializer`, the component that reads the old format.
