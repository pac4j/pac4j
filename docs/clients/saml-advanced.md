---
layout: doc
title: "Advanced SAML configuration"
seo_title: "Advanced SAML configuration | pac4j"
description: "Customize OpenSAML initialization, correlate SAML requests and responses with a message store, and enable protocol logging."
---

See also:

<p> &nbsp; &#9656; <a href="saml.html">SAML 2.0 client for Java</a></p>
<p> &nbsp; &#9656; <a href="saml-config.html">Authentication, profiles and logout</a></p>
<p> &nbsp; &#9656; <a href="saml-metadata.html">Metadata and keystores</a></p>
<p> &nbsp; &#9656; <a href="saml-idps.html">Identity provider integrations</a></p>

<hr/>

## 1) Custom OpenSAML bootstrap

Behind the scenes, OpenSAML uses a singleton registry to hold its configuration (builders, marshallers, parsers, etc).
While *pac4j* ships with generally sane defaults for this configuration
(see `org.pac4j.saml.util.Configuration$DefaultConfigurationManager`), it might be useful for a developer to override
this configuration.

*Pac4j* uses a Java service provider to find a configuration class and bootstrap the OpenSAML libraries. It will load all
implementations of `org.pac4j.saml.util.Configuration` it can find on the classpath and use the one with the `javax.annotation.Priority` value.

Furthermore, bootstrapping the SAML configuration harness can be done using Java's `ServiceLoader` API. In order to be discovered,
you must create a provider configuration file: `META-INF/services/org.pac4j.saml.util.ConfigurationManager`. The content of the file is the
fully qualified class name of the SPI implementation: `com.example.impl.MyConfigurationManager`.

To use a custom configuration, one must add a jar with the following to the classpath:

- Implementation of `org.pac4j.saml.util.Configuration`. This implementation should have a `javax.annotation.Priority` annotation
denoting the priority. The lowest value is the one that will ultimately be used as the configuration. The default implementation has
an effective priority of `100`. Generic providers likely should use something like `50`, while end user implementors should
use `1`.  for example:

    ```java
    @Priority(100)
    public static class DefaultConfigurationManager implements ConfigurationManager {
        @Override
        public void configure() {
            XMLObjectProviderRegistry registry;
            synchronized (ConfigurationService.class) {
                registry = ConfigurationService.get(XMLObjectProviderRegistry.class);
                if (registry == null) {
                    registry = new XMLObjectProviderRegistry();
                    ConfigurationService.register(XMLObjectProviderRegistry.class, registry);
                }
            }

            try {
                InitializationService.initialize();
            } catch (final InitializationException e) {
                throw new RuntimeException("Exception initializing OpenSAML", e);
            }

            ParserPool parserPool = initParserPool();
            registry.setParserPool(parserPool);
        }

        private static ParserPool initParserPool() {

            try {
                BasicParserPool parserPool = new BasicParserPool();
                parserPool.setMaxPoolSize(100);
                parserPool.setCoalescing(true);
                parserPool.setIgnoreComments(true);
                parserPool.setNamespaceAware(true);
                parserPool.setExpandEntityReferences(false);
                parserPool.setXincludeAware(false);
                parserPool.setIgnoreElementContentWhitespace(true);

                final Map<String, Object> builderAttributes = new HashMap<String, Object>();
                parserPool.setBuilderAttributes(builderAttributes);

                final Map<String, Boolean> features = new HashMap<>();
                features.put("http://apache.org/xml/features/disallow-doctype-decl", Boolean.TRUE);
                features.put("http://apache.org/xml/features/validation/schema/normalized-value", Boolean.FALSE);
                features.put("http://javax.xml.XMLConstants/feature/secure-processing", Boolean.TRUE);
                features.put("http://xml.org/sax/features/external-general-entities", Boolean.FALSE);
                features.put("http://xml.org/sax/features/external-parameter-entities", Boolean.FALSE);

                parserPool.setBuilderFeatures(features);
                parserPool.initialize();
                return parserPool;
            } catch (final ComponentInitializationException e) {
                throw new RuntimeException("Exception initializing parserPool", e);
            }
        }
    }
    ```

- `/META-INF/services/org.pac4j.saml.util.ConfigurationManager` file. This file should have the fully qualified classname
of the `org.pac4j.saml.util.Configuration` implementation

For more information, see [https://docs.oracle.com/javase/tutorial/ext/basics/spi.html]

## 2) SAML message store

A Message Store is an abstraction used by pac4j to track ongoing requests and incoming responses.
None is defined by default (`EmptyStoreFactory`).

When one is defined (`cfg.setSamlMessageStoreFactory(new HttpSessionStoreFactory())`), the `InResponseTo` of the response and of its bearer subject confirmation must match the authentication request sent.

Responses which do not answer any request (IdP-initiated SSO) are accepted by default, which exposes to login CSRF. To reject them (a message store is required):

```java
cfg.setAllowUnsolicitedResponses(false);
```

This protects from login CSRF only with the `HttpSessionStore`, which binds the request to the session of the user: the `HazelcastSAMLMessageStore` is shared by all users, so a response obtained by an attacker for their own request is still accepted in the browser of another user.

### a) HttpSessionStore

`HttpSessionStore` keeps SAML messages in the user's HTTP session and assumes one SAML exchange at a time per session. A successful `get(id)` clears all pending SAML messages in that session. An explicit `remove(id)` removes only the named message.

### b) HazelcastSAMLMessageStore

This implementation stores messages in Hazelcast. A successful `get(id)` retrieves and removes the named message in a single map operation. Add the dependency and pass a `HazelcastInstance` to the constructor.

```xml
<dependency>
    <groupId>com.hazelcast</groupId>
    <artifactId>hazelcast</artifactId>
    <version>${hazelcast.version}</version>
    <optional>true</optional>
</dependency>
```

## 3) Logging

The SAML messages exchanged with the identity provider are logged raw on the `PROTOCOL_MESSAGE.SAML` logger, at DEBUG
level:

```properties
logging.level.PROTOCOL_MESSAGE.SAML=DEBUG
```

The `PROTOCOL_MESSAGE.SAML` logger is a child of `PROTOCOL_MESSAGE`, which enables the messages of all protocols at once.
Messages are logged as they travel, assertions included: enable these logs to diagnose, not permanently in production.
