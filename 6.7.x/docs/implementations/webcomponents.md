---
layout: idoc
title: Implementations comparison for the web components
seo_title: "Compare security web components across frameworks | pac4j"
description: "Compare the filters, controllers and endpoints that pac4j integrations provide for security checks, authentication callbacks and logout."
---

<a href="./comparison.html" class="back-link"><span class="back-circle"><i class="fa fa-long-arrow-left" aria-hidden="true"></i></span> Categories</a>

<style>
    table {
        margin-top: 20px
    }
    table img {
        border: 0
    }
</style>

<table class="centered">
    <tr>
        <th>Implementation</th>
        <th>The security filter applies at a URL level</th>
        <th>The security filter applies at a method level</th>
        <th>The callback endpoint</th>
        <th>The logout endpoint</th>
    </tr>
    <tr>
        <td>spring-webmvc-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">SecurityInterceptor</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">CallbackController</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">LogoutController</code></td>
    </tr>
    <tr>
        <td>spring-webflux-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">SecurityFilter</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">CallbackController</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">LogoutController</code></td>
    </tr>
    <tr>
        <td>jee-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">SecurityFilter</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">CallbackFilter</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">LogoutFilter</code></td>
    </tr>
    <tr>
        <td>buji-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">SecurityFilter</code> (via jee-pac4j)</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">CallbackFilter</code> (via jee-pac4j)</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">LogoutFilter</code> (via jee-pac4j)</td>
    </tr>
    <tr>
        <td>spring-security-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">SecurityFilter</code> (via jee-pac4j)</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">CallbackFilter</code> (via jee-pac4j)</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">LogoutFilter</code> (via jee-pac4j)</td>
    </tr>
    <tr>
        <td>play-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">SecurityFilter</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">@Secure</code> annotation or the <code>Security</code> trait</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">CallbackController</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">LogoutController</code></td>
    </tr>
    <tr>
        <td>vertx-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">SecurityHandler</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">CallbackHandler</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">LogoutHandler</code></td>
    </tr>
    <tr>
        <td>spark-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">SecurityFilter</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">CallbackRoute</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">LogoutRoute</code></td>
    </tr>
    <tr>
        <td>javalin-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">SecurityHandler</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">CallbackHandler</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">LogoutHandler</code></td>
    </tr>
    <tr>
        <td>ratpack-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">RatpackPac4j.login</code> and <code class="highlighter-rouge">RatpackPac4j.requireAuth</code> methods</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">RatpackPac4j.authenticator</code> method</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">RatpackPac4j.logout()</code> method</td>
    </tr>
    <tr>
        <td>pippo-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">Pac4jSecurityHandler</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">Pac4jCallbackHandler</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">Pac4jLogoutHandler</code></td>
    </tr>
    <tr>
        <td>undertow-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">SecurityHandler</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">CallbackHandler</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">LogoutHandler</code></td>
    </tr>
    <tr>
        <td>CAS</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>jax-rs-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">SecurityFilter</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">@Pac4JSecurity</code> annotation</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">CallbackFilter</code> or the <code class="highlighter-rouge">@Pac4JCallback</code> annotation</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">LogoutFilter</code> or the <code class="highlighter-rouge">@Pac4JLogout</code> annotation</td>
    </tr>
    <tr>
        <td>dropwizard-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">SecurityFilter</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">@Pac4JSecurity</code> annotation</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">CallbackFilter</code> or the <code class="highlighter-rouge">@Pac4JCallback</code> annotation</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">LogoutFilter</code> or the <code class="highlighter-rouge">@Pac4JLogout</code> annotation</td>
    </tr>
    <tr>
        <td>http4s-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">SecurityFilterMiddleware</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">CallbackService</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">LogoutService</code></td>
    </tr>
    <tr>
        <td>Knox</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />Federation provider for KnoxSSO service</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />SSO callback via <code class="highlighter-rouge">pac4j.callbackUrl</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /><br />SSO logout handled by identity provider</td>
    </tr>
    <tr>
        <td>jooby-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />installed by the <code class="highlighter-rouge">Pac4jModule</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />installed by the <code class="highlighter-rouge">Pac4jModule</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />installed by the <code class="highlighter-rouge">Pac4jModule</code></td>
    </tr>
</table>
