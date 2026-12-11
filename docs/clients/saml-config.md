---
layout: doc
title: "SAML authentication, profiles and logout"
seo_title: "SAML authentication, profiles and logout | pac4j"
description: "Configure SAML authentication requests, bindings, signatures, profile attributes and single logout with pac4j."
---

See also:

<p> &nbsp; &#9656; <a href="saml.html">SAML 2.0 client for Java</a></p>
<p> &nbsp; &#9656; <a href="saml-metadata.html">Metadata and keystores</a></p>
<p> &nbsp; &#9656; <a href="saml-advanced.html">Advanced configuration</a></p>
<p> &nbsp; &#9656; <a href="saml-idps.html">Identity provider integrations</a></p>

<hr/>

## 1) Authentication requests

You can control aspects of the authentication request such as forced and/or passive authentication:

```java
cfg.setForceAuth(true);
cfg.setPassive(true);
```

Furthermore, forced/passive authentication requests can also be controlled on a per-request basis based on the presence of HTTP attributes defined in `RedirectionActionBuilder#ATTRIBUTE_FORCE_AUTHN` and `RedirectionActionBuilder#ATTRIBUTE_PASSIVE`.

You can define the binding type for the authentication request via the `setAuthnRequestBindingType` method and the binding type for the SP logout request via the `setSpLogoutRequestBindingType` method:

```java
cfg.setAuthnRequestBindingType(SAMLConstants.SAML2_REDIRECT_BINDING_URI);
// or cfg.setAuthnRequestBindingType(SAMLConstants.SAML2_POST_BINDING_URI);
// or cfg.setAuthnRequestBindingType(SAMLConstants.SAML2_POST_SIMPLE_SIGN_BINDING_URI);
```

You can define the binding type for the authentication response via the `setResponseBindingType` method (defaults to POST):

```java
cfg.setResponseBindingType(SAMLConstants.SAML2_POST_BINDING_URI);
// or cfg.setResponseBindingType(SAMLConstants.SAML2_ARTIFACT_BINDING_URI);
```

With HTTP-POST, pac4j also reads `RelayState` alongside `SAMLResponse` when the web framework exposes the URL-encoded form as a raw request body.

Notice that the SP metadata will define the POST binding for the IdP logout request.

To request password authentication over a protected transport, use `cfg.setAuthnContextClassRefs(List.of(AuthnContext.PPT_AUTHN_CTX))`. The default comparison is `exact`. To request another comparison, set `comparisonType` together with at least one class reference. When validating the response, pac4j requires every configured class reference to be present.

### a) Authentication lifetime and clock skew

Once you have an authenticated web session on the Identity Provider, usually it won't prompt you again to enter your credentials and it will automatically generate a new assertion for you. By default, the SAML client will accept assertions based on a previous authentication for one hour. If you want to change this behavior, set the `maximumAuthenticationLifetime` parameter:

```java
// lifetime in seconds
client.setMaximumAuthenticationLifetime(600);
```

To account for a clock difference between the Service Provider and the Identity Provider, the SAML client accepts a clock skew of 300 seconds by default when checking the dates of the response and assertions. Use `setClockSkewSeconds` to change this value.

```java
// clock skew in seconds
cfg.setClockSkewSeconds(120);
```

### b) Entity ID and NameQualifier

By default, the entity ID of your application (the Service Provider) will be equal to the [callback URL](../clients.html#3-the-callback-url).
But you can force your own entity ID with the `serviceProviderEntityId` parameter:

```java
// custom SP entity ID
cfg.setServiceProviderEntityId("http://localhost:8080/callback?extraParameter");
```

By SAML specification, the authentication request must not contain a NameQualifier, if the SP entity is in the format nameid-format:entity. However, some IdPs require that information to be present. You can force a NameQualifier in the request with the `useNameQualifier` parameter:

```java
// force NameQualifier in the authn request
cfg.setUseNameQualifier(true);
```

### c) Response destination and service indexes

The SAML specification suggests that responses should have a value set for the `Destination` attribute. For security reasons, *pac4j* will check for its presence. You can change this behavior if needed:

```java
// force support of missing `Destination` attribute
cfg.setResponseDestinationAttributeMandatory(false);
```

To allow the authentication request sent to the identity provider to specify an attribute consuming index:

```java
cfg.setAttributeConsumingServiceIndex(1);
```

To allow the authentication request sent to the identity provider to specify an assertion consumer service index:

```java
cfg.setAssertionConsumerServiceIndex(1);
```

The index must exist in the SP metadata. Index `0` selects the service with that index, even when another service is marked as the default.

### d) Signatures

To configure the supported algorithms and digest methods for the initial authentication request, specify what is supported via the configuration object:

```java
cfg.setBlackListedSignatureSigningAlgorithms(...);
cfg.setSignatureAlgorithms(...);
cfg.setSignatureReferenceDigestMethods(...);
cfg.setSignatureCanonicalizationAlgorithm(...);
```

The SAML client always requires assertions to be signed either directly or via the response that contains them.
When the assertions need to be processed separately from the response, you can request them to be signed directly using:

```java
cfg.setWantsAssertionsSigned(true);
```

You may also want to enable signing of the authentication requests using:

```java
cfg.setAuthnRequestSigned(true);
```

The final result will be determined based on the IdP metadata and the configuration above.
The IdP metadata will always be chosen in favor of the *pac4j* configuration, so if you need to purely rely on *pac4j*, you need to modify the metadata.

For a signed HTTP-Redirect request, the signature covers the encoded SAML message, the optional `RelayState` and `SigAlg`. If the IdP endpoint already contains a query parameter such as `tenant=acme`, pac4j preserves it in the redirect URL and excludes it from the signature calculation.

## 2) Profile and attributes

You can control the way SAML attributes are converted from the SAML authentication response into pac4j attributes by setting the appropriate `AttributeConverter` at the `SAML2Configuration` level (by default, it's `SimpleSAMLAttributeConverter`):

```java
cfg.setSamlAttributeConverter(new ComplexTypeSAML2AttributeConverter());
```

Attributes can be mapped via the following configuration (mapping is from source to destination):

```java
cfg.setMappedAttributes(mapping);
```

By default, the profile ID is the SAML `NameID`. To use an attribute instead, call `cfg.setAttributeAsId("employeeNumber")`. pac4j matches the attribute by its `Name` or `FriendlyName`, ignoring case.

<div class="notice-cards">
<div class="warning">
  <i class="fa fa-exclamation-triangle fa-2x" aria-hidden="true"></i>
  <b>The attribute must have exactly one nonblank value to replace the <code>NameID</code>.</b>
  If the IdP sends multiple values, either in one attribute or across repeated occurrences, pac4j keeps the <code>NameID</code> as the profile ID and logs one warning.
  If the attribute is missing or its only value is blank, pac4j keeps the <code>NameID</code> without logging that warning.
</div>
</div>

<p id="a-authentication-attributes">The client populates the following authentication attributes:</p>

- The entityID of the IdP (`getAuthenticationAttribute("issuerId")` or `SAML2Profile.getIssuerId()`)
- The authentication method(s) asserted by the IdP (`getAuthenticationAttribute("authnContext")` or `SAML2Profile.getAuthnContexts()`)
- The NotBefore SAML Condition (`getAuthenticationAttribute("notBefore")` or `SAML2Profile.getNotBefore()`)
- The NotOnOrAfter SAML Condition (`getAuthenticationAttribute("notOnOrAfter")` or `SAML2Profile.getNotOnOrAfter()`)
- the first `SessionIndex` supplied by an authentication statement (`SAML2Profile.getSessionIndex()`), used for single logout.

## 3) Single logout

The SAML support handles the HTTP-POST and the HTTP-Redirect bindings for logout requests/responses (and the SOAP binding for incoming logout requests).

The `SAML2Client` can participate in the central logout and send a logout request to the IdP.
The binding of this request is controlled by the `spLogoutRequestBindingType` property and
the request can be signed using the `spLogoutRequestSigned` property of the `SAML2Configuration`.

The IdP can also send a logout request to the `SAML2Client` (on its callback URL) to end the user session in the application.
This `LogoutRequest` is validated this way:

- if it is signed, the signature is checked against the IdP certificate of the IdP metadata, and the request is rejected if the signature is invalid.
  With the HTTP-POST and SOAP bindings, the signature is in the XML message. With the HTTP-Redirect binding, it is in the `Signature` and `SigAlg` parameters of the URL (supported since v6.6.1)
- if it is not signed, it is only accepted if it contains a `SessionIndex`. This value is opaque and cannot be guessed, so pac4j tolerates the missing signature for compatibility with the IdPs that do not sign their logout requests. A warning is logged
- if it is not signed and has no `SessionIndex`, it is rejected: the `NameID` alone is too easy to guess to identify the session to destroy.

The SAML specification requires the IdP to sign its logout requests (SAML Profiles 2.0, §4.4.4.1).
**The tolerance of unsigned logout requests may be removed in a future version to require the signature: configure your IdP to sign its logout requests.**

The signature of a `LogoutResponse` sent by the IdP is checked the same way, if it exists.
