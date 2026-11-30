---
layout: idoc
title: Implementations comparison for the profile management
seo_title: "Compare user profile management across frameworks | pac4j"
description: "Compare user profile management in pac4j integrations to understand how authenticated users are accessed across Java frameworks."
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
        <th>The default profile manager</th>
        <th>The profile manager is automatically available</th>
        <th>One profile is automatically available</th>
        <th>All profiles are automatically available</th>
    </tr>
    <tr>
        <td>spring-webmvc-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">ProfileManager</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />by injection thanks to the <code class="highlighter-rouge">ComponentConfig</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>spring-webflux-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">ProfileManager</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>jee-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">ProfileManager</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />by injection thanks to the <code class="highlighter-rouge">Pac4jProducer</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />via the <code class="highlighter-rouge">getUserPrincipal()</code> method in the <code class="highlighter-rouge">HttpServletRequest</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>buji-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">ShiroProfileManager</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />via the regular <code class="highlighter-rouge">SecurityUtils.getSubject()</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />via the regular <code class="highlighter-rouge">SecurityUtils.getSubject()</code></td>
    </tr>
    <tr>
        <td>spring-security-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">SpringSecurityProfileManager</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />via the regular <code class="highlighter-rouge">SecurityContextHolder.getContext().getAuthentication()</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />via the regular <code class="highlighter-rouge">SecurityContextHolder.getContext().getAuthentication()</code></td>
    </tr>
    <tr>
        <td>play-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">ProfileManager</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />in the templates via the <code class="highlighter-rouge">Pac4jScalaTemplateHelper</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />in the templates via the <code class="highlighter-rouge">Pac4jScalaTemplateHelper</code></td>
    </tr>
    <tr>
        <td>vertx-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">VertxProfileManager</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>spark-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">ProfileManager</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>javalin-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">ProfileManager</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>ratpack-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">ProfileManager</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />via the <code class="highlighter-rouge">RatpackPac4j.userProfile(ctx)</code> method</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>pippo-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">ProfileManager</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>undertow-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">UndertowProfileManager</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />From the <code class="highlighter-rouge">securityContext.getAuthenticatedAccount()</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />From the <code class="highlighter-rouge">securityContext.getAuthenticatedAccount()</code></td>
    </tr>
    <tr>
        <td>CAS</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">ProfileManager</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>jax-rs-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JaxRsProfileManager</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />via <code class="highlighter-rouge">@Pac4JProfileManager</code> injection</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />via <code class="highlighter-rouge">@Pac4JProfile</code> injection or <code class="highlighter-rouge">SecurityContext.getUserPrincipal()</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />via <code class="highlighter-rouge">Pac4JSecurityContext.getProfiles()</code></td>
    </tr>
    <tr>
        <td>dropwizard-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JaxRsProfileManager</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />via <code class="highlighter-rouge">@Pac4JProfileManager</code> injection</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />via <code class="highlighter-rouge">@Pac4JProfile</code> injection or <code class="highlighter-rouge">SecurityContext.getUserPrincipal()</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />via <code class="highlighter-rouge">Pac4JSecurityContext.getProfiles()</code></td>
    </tr>
    <tr>
        <td>http4s-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">ProfileManager</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />via the <code class="highlighter-rouge">AuthedRoutes[List[CommonProfile], F]</code> of the secured routes</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />via the <code class="highlighter-rouge">AuthedRoutes[List[CommonProfile], F]</code> of the secured routes</td>
    </tr>
    <tr>
        <td>Knox</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">ProfileManager</code> (via jee-pac4j)</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />via <code class="highlighter-rouge">getUserPrincipal()</code> method (via jee-pac4j)</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>jooby-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">ProfileManager</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />via the <code class="highlighter-rouge">ctx.getUser()</code> method</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
</table>
