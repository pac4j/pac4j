---
layout: idoc
title: Implementations comparison for the authorization checks
seo_title: "Compare authorization across framework integrations | pac4j"
description: "Compare how pac4j integrations expose authorization checks across Java web frameworks and their security components."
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
        <th>The roles can be checked at a method level</th>
    </tr>
    <tr>
        <td>spring-webmvc-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">@RequireAnyRole</code> and <code class="highlighter-rouge">@RequireAllRoles</code> annotations</td>
    </tr>
    <tr>
        <td>spring-webflux-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>jee-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>buji-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />when using Spring and the <code class="highlighter-rouge">@RequiresRoles</code> annotation</td>
    </tr>
    <tr>
        <td>spring-security-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">@Secured</code> and <code class="highlighter-rouge">@PreAuthorize</code> annotations</td>
    </tr>
    <tr>
        <td>play-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">@Secure</code> annotation or the <code class="highlighter-rouge">Security</code> trait</td>
    </tr>
    <tr>
        <td>vertx-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>spark-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>javalin-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>ratpack-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>pippo-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>undertow-pac4j</td>
         <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>CAS</td>
         <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>jax-rs-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">@Pac4JSecurity(authorizers = ...)</code> annotation or the <code class="highlighter-rouge">SecurityContext.isUserInRole()</code> method</td>
    </tr>
    <tr>
        <td>dropwizard-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">@Pac4JSecurity(authorizers = ...)</code> annotation or the <code class="highlighter-rouge">SecurityContext.isUserInRole()</code> method</td>
    </tr>
    <tr>
        <td>http4s-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>Knox</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /><br />No method-level authorization (via jee-pac4j)</td>
    </tr>
    <tr>
        <td>jooby-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /><br />The authorizers are defined per path pattern in the <code class="highlighter-rouge">Pac4jModule</code></td>
    </tr>
</table>
