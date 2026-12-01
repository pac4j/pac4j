---
permalink: /how-to-secure-a-shiro-application-with-cas.html
layout: guide
title: How to secure a Shiro client application with CAS (using pac4j)
seo_title: "How to secure an Apache Shiro client application with CAS | pac4j"
description: "Add CAS single sign-on to an Apache Shiro application: a pac4j implementation authenticates, the buji-pac4j bridge fills the Shiro subject and roles."
---

Here is your use case: your application already uses Shiro, you have defined URL rules in `shiro.ini`, it calls `SecurityUtils.getSubject()` and role checks in the code. Now you need to connect it to a **CAS server**, while keeping those authorization rules.

Since the `shiro-cas` module was retired, Shiro no longer provides its own CAS client. So we can use pac4j for the authentication and pass the result to Shiro.

This is the role of [buji-pac4j](https://github.com/bujiio/buji-pac4j). But there is a distinction to make: **buji-pac4j is a bridge, not an authentication implementation**. It transfers the pac4j profile to the Shiro subject, but it cannot start a CAS login on its own.

For that, you need to choose a pac4j implementation:

- [jakartaee-pac4j](https://github.com/pac4j/jee-pac4j), servlet filters that Shiro can map on URLs like its own filters, used in this guide
- [spring-webmvc-pac4j](https://github.com/pac4j/spring-webmvc-pac4j), if your Shiro application is also a Spring MVC application.

The implementation handles CAS and produces a user profile. The bridge then logs that profile into Shiro through a dedicated realm, exposing the pac4j roles as Shiro roles. Then, your `roles[...]` rules and `subject.hasRole` checks can use them.

For a new application, a [pac4j implementation alone](/how-to-secure-a-java-application-with-cas.html) is simpler. The bridge is useful when you already have Shiro code to keep.

**What you need:**

- Java 17 or later and Maven
- Apache Shiro 3.x on a Servlet 5 or 6 container: Tomcat 10+, Jetty 11+, or the Jetty Maven plugin used below
- the **login URL** of a CAS server and the right to register a service on it, or the public pac4j test server used below.


## 1) Create the Maven project

Create a small web application packaged as a WAR:

```bash
mkdir -p shiro-cas-app/src/main/java/org/example/security shiro-cas-app/src/main/resources
mkdir -p shiro-cas-app/src/main/webapp/WEB-INF shiro-cas-app/src/main/webapp/protected shiro-cas-app/src/main/webapp/admin
cd shiro-cas-app
```

Create a `pom.xml` file. Jetty 11 supplies the Jakarta Servlet runtime and serves the JSP pages:

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    <groupId>org.example</groupId>
    <artifactId>shiro-cas-app</artifactId>
    <version>1.0-SNAPSHOT</version>
    <packaging>war</packaging>

    <properties>
        <maven.compiler.release>17</maven.compiler.release>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
    </properties>

    <dependencies>
        <!-- Add the dependencies from section 2 here. -->
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
                <version>3.16.0</version>
            </plugin>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-war-plugin</artifactId>
                <version>3.5.1</version>
            </plugin>
            <plugin>
                <groupId>org.eclipse.jetty</groupId>
                <artifactId>jetty-maven-plugin</artifactId>
                <version>11.0.26</version>
                <configuration>
                    <webApp>
                        <contextPath>/</contextPath>
                    </webApp>
                </configuration>
            </plugin>
        </plugins>
    </build>
</project>
```

Create `src/main/webapp/WEB-INF/web.xml` to install the Shiro environment and filter:

```xml
<web-app xmlns="https://jakarta.ee/xml/ns/jakartaee"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="https://jakarta.ee/xml/ns/jakartaee https://jakarta.ee/xml/ns/jakartaee/web-app_5_0.xsd"
         version="5.0">
    <listener>
        <listener-class>org.apache.shiro.web.env.EnvironmentLoaderListener</listener-class>
    </listener>
    <filter>
        <filter-name>ShiroFilter</filter-name>
        <filter-class>org.apache.shiro.web.servlet.ShiroFilter</filter-class>
    </filter>
    <filter-mapping>
        <filter-name>ShiroFilter</filter-name>
        <url-pattern>/*</url-pattern>
    </filter-mapping>
    <welcome-file-list>
        <welcome-file>index.jsp</welcome-file>
    </welcome-file-list>
</web-app>
```

Create `src/main/webapp/index.jsp` with links to the resources we'll protect:

```jsp
<%@ page contentType="text/html; charset=UTF-8" %>
<a href="/protected/index.jsp">Protected area</a>
<a href="/admin/index.jsp">Admin area</a>
<a href="/pac4jLogout">Logout</a>
```

The [buji-pac4j-demo](https://github.com/pac4j/buji-pac4j-demo) is a more complete reference with several authentication mechanisms.


## 2) Add the Maven dependencies

Inside the `<dependencies>` element, add `shiro-web` and three pac4j artifacts: the pac4j implementation that authenticates, here the `jakartaee-pac4j` servlet filters, the CAS module, and the bridge.

```xml
<!-- Apache Shiro for web applications -->
<dependency>
    <groupId>org.apache.shiro</groupId>
    <artifactId>shiro-web</artifactId>
    <version>3.0.1</version>
</dependency>
<!-- the pac4j implementation: security, callback and logout filters -->
<dependency>
    <groupId>org.pac4j</groupId>
    <artifactId>jakartaee-pac4j</artifactId>
    <version>8.0.4</version>
</dependency>
<!-- pac4j support for CAS -->
<dependency>
    <groupId>org.pac4j</groupId>
    <artifactId>pac4j-cas</artifactId>
    <version>6.7.0</version>
</dependency>
<!-- the bridge: pushes the pac4j profile into the Shiro subject -->
<dependency>
    <groupId>io.buji</groupId>
    <artifactId>buji-pac4j</artifactId>
    <version>10.0.1</version>
</dependency>
```

Each dependency has a job: without `jakartaee-pac4j` (or `spring-webmvc-pac4j`), nothing starts the login, so the bridge has no profile to pass to Shiro.

The versions above use Jakarta APIs. Shiro 3 does not need a `jakarta` classifier, and bridge version 10 targets pac4j v6 and Shiro v3. For Shiro v2 with `javax.servlet`, use bridge version 9.1 and the `javaee-pac4j` filters.

You may notice that we haven't declared a realm yet. The bridge supplies a default Shiro INI alongside yours, loaded through its `WebEnvironment`. It declares `config`, `clients`, a `Pac4jRealm` and a subject factory.

On the pac4j side, it installs a `ShiroProfileManager`. Saving a profile logs the Shiro subject in while removing the profile logs it out. This is where the two security models meet.


## 3) Configure pac4j in shiro.ini

Create `src/main/resources/shiro.ini`. Everything else is plain Shiro INI. The `config` and `clients` objects come from the bridge. You declare the CAS client, plug it into `clients`, and define the pac4j filters as Shiro filters:

```ini
[main]
# the CAS client
casConfig = org.pac4j.cas.config.CasConfiguration
casConfig.loginUrl = https://www.casserverpac4j.dev/login

casClient = org.pac4j.cas.client.CasClient
casClient.configuration = $casConfig

# the callback URL and the list of clients (the "clients" object is declared by the bridge)
clients.callbackUrl = http://localhost:8080/callback
clients.clients = $casClient

# the pac4j filters, declared like any Shiro filter
casSecurityFilter = org.pac4j.jee.filter.SecurityFilter
casSecurityFilter.config = $config
casSecurityFilter.clients = CasClient

callbackFilter = org.pac4j.jee.filter.CallbackFilter
callbackFilter.config = $config

pac4jLogout = org.pac4j.jee.filter.LogoutFilter
pac4jLogout.config = $config
pac4jLogout.defaultUrl = /
pac4jLogout.destroySession = true

[urls]
/protected/** = casSecurityFilter
/callback = callbackFilter
/pac4jLogout = pac4jLogout
/admin/** = casSecurityFilter, roles[ROLE_ADMIN]
/** = anon
```

For CAS itself, `casConfig.loginUrl` is the only mandatory setting. pac4j derives the validation URL from it and uses CAS 3.0 by default to retrieve user attributes. If validation needs an internal address, set `casConfig.prefixUrl = http://cas-internal:8080/cas`. For an older server, `casConfig.protocol = CAS20` selects CAS 2.0.

`clients.callbackUrl`, with `?client_name=CasClient` appended by pac4j, is the service URL seen by CAS. Register it as explained in the [service registration section of the Spring Boot guide](/how-to-secure-a-java-application-with-cas.html#4-register-the-service-on-the-cas-server).

Now follow a request to `/protected/**`: `casSecurityFilter` starts the login for an anonymous user. On the way back, `callbackFilter` validates the service ticket, saves the pac4j profile and, through the bridge, logs the Shiro subject in. The same callback also receives CAS single logout notifications. You can declare more `SecurityFilter` instances for other clients or authorizers.

Pay attention to `/admin/**`: `roles[ROLE_ADMIN]` alone would not start the CAS login, so `casSecurityFilter` comes first in its chain. Shiro walks `[urls]` from top to bottom and **runs only the first chain whose pattern matches**, without adding the others. So each rule must list every filter it needs, and the catch-all `/** = anon` must stay last.

The `web.xml` is the standard Shiro one: the `EnvironmentLoaderListener` and the `ShiroFilter` mapped on `/*`. Nothing pac4j-specific goes there.


## 4) Map the CAS user to Shiro roles

Create `src/main/java/org/example/security/RoleAuthorizationGenerator.java`. We now have an authenticated user, but where do the Shiro roles come from? `Pac4jRealm` exposes the pac4j profile's roles with their names unchanged. CAS, however, sends **attributes**, not pac4j roles.

An **authorization generator** makes the connection. For example, we can derive a role from a `memberOf` attribute released by the CAS service:

```java
package org.example.security;

import java.util.Collection;
import java.util.Optional;
import org.pac4j.core.authorization.generator.AuthorizationGenerator;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.profile.UserProfile;

public class RoleAuthorizationGenerator implements AuthorizationGenerator {

    @Override
    public Optional<UserProfile> generate(final CallContext ctx, final UserProfile profile) {
        profile.addRole("ROLE_USER");
        final var groups = profile.getAttribute("memberOf");
        final var adminGroup = "cn=admins,ou=groups,dc=example,dc=com";
        if (adminGroup.equals(groups)
                || (groups instanceof Collection<?> values && values.contains(adminGroup))) {
            profile.addRole("ROLE_ADMIN");
        }
        return Optional.of(profile);
    }
}
```

Add these declarations to the `[main]` section, before `[urls]`:

```ini
roleGenerator = org.example.security.RoleAuthorizationGenerator
casClient.authorizationGenerators = $roleGenerator
```

Replace `adminGroup` with the exact group value released by your CAS server. Group membership must be controlled by administrators as a substring check could grant access to a different group with a similar name.

Shiro **permissions** work the same way: put the permission strings, or Shiro `Permission` objects, in the profile attribute named by `Pac4jRealm.SHIRO_PERMISSIONS`, as a collection, an array or a single value, and `subject.isPermitted(...)` sees them. With a Shiro cache manager, the realm caches the roles and permissions per login and clears them when pac4j renews the profiles.


## 5) Access the authenticated user

Create `src/main/webapp/protected/index.jsp` to read the user through the Shiro API, and copy it to `src/main/webapp/admin/index.jsp` to exercise the admin rule:

```jsp
<%@ page contentType="text/plain; charset=UTF-8" %>
<%@ page import="org.apache.shiro.SecurityUtils" %>
<%@ page import="io.buji.pac4j.subject.Pac4jPrincipal" %>
<%
    final var subject = SecurityUtils.getSubject();
    final var principal = subject.getPrincipals().oneByType(Pac4jPrincipal.class);
    out.println("Shiro principal: " + subject.getPrincipal());
    out.println("pac4j profile: " + principal.getProfile());
%>
```

The plain-text response displays the profile without interpreting its attributes as HTML. We can also read the user in Java code through the Shiro API. The subject is authenticated and its primary principal is the CAS principal, usually the username. A `Pac4jPrincipal` in the principal collection gives us the full pac4j profile:

```java
final var subject = SecurityUtils.getSubject();
subject.isAuthenticated();               // true after the CAS login
subject.hasRole("ROLE_ADMIN");           // from the authorization generator
subject.getPrincipal();                  // the CAS principal

final var principal = subject.getPrincipals().oneByType(Pac4jPrincipal.class);
final var profile = (CasProfile) principal.getProfile();
profile.getAttribute("email");
profile.getAttributes();                 // everything the release policy allowed
```

An empty attribute map can mean the release policy of the service is too restrictive, or the server still uses the CAS 2.0 protocol. To use another attribute as the principal name, set `pac4jRealm.principalNameAttribute = email` in the `[main]` section; a user without that attribute keeps the CAS principal as name.


## 6) Logout

For logout, use the `/pac4jLogout` URL (configured above). The pac4j filter (and bridge) remove the profile and log the Shiro subject out together (the `destroySession` option invalidates the session). This must not be confused with Shiro's built-in `logout` filter, which does not perform this whole operation.

To also end the CAS SSO session, enable central logout on the filter:

```ini
pac4jLogout.centralLogout = true
pac4jLogout.defaultUrl = http://localhost:8080/
```

pac4j then redirects the browser to the CAS `/logout` endpoint. The CAS server must allow the requested return URL. If you accept a dynamic `url` parameter, restrict it separately with `logoutUrlPattern`.

When CAS single logout is enabled, the CAS server can notify participating services on their callback URLs. Processing those notifications on pac4j Shiro side also requires a session store that can recover and destroy the recorded session. A local logout alone does not notify other applications.


## 7) Run the application

```bash
mvn clean package jetty:run
```

Open [http://localhost:8080/protected/index.jsp](http://localhost:8080/protected/index.jsp): you are redirected to the CAS login page, then back with a service ticket, and the page shows both the Shiro principals and the pac4j profile. Then try [http://localhost:8080/admin/index.jsp](http://localhost:8080/admin/index.jsp): access is denied unless CAS releases the exact administrator group expected by the generator.

**If unfortunately something goes wrong:**

- **"Application Not Authorized to Use CAS"**: the service is not registered, or its `serviceId` pattern does not match the full callback URL.
- **The subject is anonymous after the callback**: the bridge is not on the classpath, or another `WebEnvironment` is configured in `web.xml` and shadows the bridge's `Pac4jIniEnvironment`.
- **`roles[ROLE_ADMIN]` denies a CAS user**: no authorization generator sets the role, or the attribute it reads is not released by the service.
- **Nothing happens at all**: the bridge is alone on the classpath. Add a pac4j implementation, it is the one that authenticates.


## 8) Switching to OIDC or SAML

Add `pac4j-oidc` or `pac4j-saml`, declare the corresponding client in the INI, reference it in `clients.clients` and update the security filter's `clients` property. Keep the bridge and realm, but adapt profile casts, attribute-to-role mappings and callback/logout registration to the provider. The protocol-specific setup is described in the [OIDC guide](/docs/clients/openid-connect.html) and the [SAML guide](/docs/clients/saml.html). The demo's `shiro.ini` declares all three side by side.


## 9) Learn more

- The [buji-pac4j](https://github.com/bujiio/buji-pac4j) bridge and its [documentation](https://github.com/bujiio/buji-pac4j/wiki).
- The [buji-pac4j-demo](https://github.com/pac4j/buji-pac4j-demo) application, with CAS, OIDC, SAML and HTTP basic authentication.
- The documentation for the [CAS client for Java](/docs/clients/cas.html) for proxy tickets, the CAS REST API and all the `CasConfiguration` options, and the [Jakarta EE guide](/how-to-secure-a-jakarta-ee-application-with-oidc.html) for the pac4j filters used here, outside Shiro.

**Discover more [pac4j frameworks](/implementations.html) and more [authentication mechanisms](/docs/clients.html)…**
