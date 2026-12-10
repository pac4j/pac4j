---
layout: doc
title: SAML 2.0 client for Java
seo_title: "SAML 2.0 client for Java: SSO authentication | pac4j"
description: "Use pac4j-saml as your SAML 2.0 client for Java. Set up your service provider with IdP metadata, a keystore and single logout, with a step-by-step tutorial."
---

`pac4j-saml` provides a **SAML 2.0 client for Java** applications. Its `SAML2Client` lets your application act as a service provider (SP), connecting it to a SAML identity provider (IdP) through the [pac4j framework integrations](/implementations.html).

SAML 2.0 provides single sign-on (SSO) through XML assertions exchanged between the identity provider and your application. The identity provider authenticates the user; the service provider validates the SAML response to establish who signed in.

**[How to secure a Java client application with SAML (using Spring Boot)](/how-to-secure-a-java-application-with-saml.html)** — follow a complete Spring Boot example, then use the reference below for the full configuration.

It has been tested with various SAML 2 providers: Okta, testshib.org, CAS SAML2 IdP, Shibboleth v3.4...

## 1) Dependency

You need to use the following module: `pac4j-saml`.

```xml
<dependency>
    <groupId>org.pac4j</groupId>
    <artifactId>pac4j-saml</artifactId>
    <version>${pac4j.version}</version>
</dependency>
```

## 2) Basic configuration

Create a [`SAML2Configuration`](https://github.com/pac4j/pac4j/blob/master/pac4j-saml/src/main/java/org/pac4j/saml/config/SAML2Configuration.java) with the service provider keystore and the identity provider metadata, then pass it to the [`SAML2Client`](https://github.com/pac4j/pac4j/blob/master/pac4j-saml/src/main/java/org/pac4j/saml/client/SAML2Client.java).

```java
SAML2Configuration cfg = new SAML2Configuration(
    new KeystoreProperties("classpath:samlKeystore.jks")
        .setKeystorePassword("pac4j-demo-passwd")
        .setPrivateKeyPassword("pac4j-demo-passwd"),
    new ResourceProperties("classpath:testshib-providers.xml"));
SAML2Client client = new SAML2Client(cfg);
```

After a successful authentication, a [`SAML2Profile`](https://github.com/pac4j/pac4j/blob/master/pac4j-saml/src/main/java/org/pac4j/saml/profile/SAML2Profile.java) is returned.

The `SAML2Client` configures a `ReplayCache`, which protects against replay attacks. This `ReplayCache` must keep state between authentications. Therefore a single instance of the `SAML2Client` must be used. If this is not possible, you can override the `initSAMLReplayCache` method to create a custom `ReplayCacheProvider`.

The default in-memory cache rejects a repeated message ID until its entry expires. To reclaim memory in long-running clients, every 1,024 successful insertions it removes expired entries across all replay contexts. Each entry keeps its own expiration time.

## 3) Configuration guides

- [Authentication, profiles and logout](saml-config.html)
- [Metadata and keystores](saml-metadata.html)
- [Advanced configuration](saml-advanced.html)
- [Identity provider integrations](saml-idps.html)

{% include saml-moved-sections.html %}
