---
layout: idoc
title: Implementations comparison for the web objects
seo_title: "Compare HTTP contexts and sessions across frameworks | pac4j"
description: "Compare the web context and session store implementations used by pac4j integrations across Java web frameworks."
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
        <th>The default <code class="highlighter-rouge">WebContext</code></th>
        <th>The default <code class="highlighter-rouge">SessionStore</code></th>
        <th>The default <code class="highlighter-rouge">HttpActionAdapter</code></th>
        <th>The default <code class="highlighter-rouge">UrlResolver</code></th>
        <th>The default <code class="highlighter-rouge">AjaxRequestResolver</code></th>
    </tr>
    <tr>
        <td>spring-webmvc-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEEContext</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEESessionStoreFactory.INSTANCE</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEEHttpActionAdapter.INSTANCE</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultUrlResolver</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultAjaxRequestResolver</code></td>
    </tr>
    <tr>
        <td>spring-webflux-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">SpringWebfluxWebContext</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">SpringWebfluxSessionStore</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">SpringWebfluxHttpActionAdapter.INSTANCE</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultUrlResolver</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultAjaxRequestResolver</code></td>
    </tr>
    <tr>
        <td>jee-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEEContext</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEESessionStoreFactory.INSTANCE</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEEHttpActionAdapter.INSTANCE</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultUrlResolver</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultAjaxRequestResolver</code></td>
    </tr>
    <tr>
        <td>buji-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEEContext</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">ShiroSessionStore.INSTANCE</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEEHttpActionAdapter.INSTANCE</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultUrlResolver</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultAjaxRequestResolver</code></td>
    </tr>
    <tr>
        <td>spring-security-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEEContext</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEESessionStoreFactory.INSTANCE</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEEHttpActionAdapter.INSTANCE</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultUrlResolver</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultAjaxRequestResolver</code></td>
    </tr>
    <tr>
        <td>play-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">PlayWebContext</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">PlayCacheSessionStore</code> to use the Play Cache, <code class="highlighter-rouge">PlayCookieSessionStore</code> to use the Play session cookie</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">PlayHttpActionAdapter.INSTANCE</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultUrlResolver</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultAjaxRequestResolver</code></td>
    </tr>
    <tr>
        <td>vertx-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">VertxWebContext</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">VertxSessionStore</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">VertxHttpActionAdapter.INSTANCE</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultUrlResolver</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultAjaxRequestResolver</code></td>
    </tr>
    <tr>
        <td>spark-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">SparkWebContext</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEESessionStore</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">SparkHttpActionAdapter</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultUrlResolver</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultAjaxRequestResolver</code></td>
    </tr>
    <tr>
        <td>javalin-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JavalinWebContext</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEESessionStore</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JavalinHttpActionAdapter</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultUrlResolver</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultAjaxRequestResolver</code></td>
    </tr>
    <tr>
        <td>ratpack-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">RatpackWebContext</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">RatpackSessionStore</code></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultUrlResolver</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultAjaxRequestResolver</code></td>
    </tr>
    <tr>
        <td>pippo-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">PippoWebContext</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">PippoSessionStore</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">PippoNopHttpActionAdapter.INSTANCE</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultUrlResolver</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultAjaxRequestResolver</code></td>
    </tr>
    <tr>
        <td>undertow-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">UndertowWebContext</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">UndertowSessionStore</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">UndertowHttpActionAdapter.INSTANCE</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultUrlResolver</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultAjaxRequestResolver</code></td>
    </tr>
    <tr>
        <td>CAS</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEEContext</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEESessionStoreFactory.INSTANCE</code>, <code class="highlighter-rouge">TicketRegistrySessionStore</code> or <code class="highlighter-rouge">BrowserWebStorageSessionStore</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEEHttpActionAdapter.INSTANCE</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultUrlResolver</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultAjaxRequestResolver</code></td>
    </tr>
    <tr>
        <td>jax-rs-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JaxRsContext</code>, <code class="highlighter-rouge">ServletJaxRsContext</code> and <code class="highlighter-rouge">GrizzlyJaxRsContext</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">NoOpSessionStoreFactory</code>, <code class="highlighter-rouge">ServletSessionStore</code> and <code class="highlighter-rouge">GrizzlySessionStore</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultJaxRsHttpActionAdapter.INSTANCE</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JaxRsUrlResolver</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JaxRsAjaxRequestResolver</code></td>
    </tr>
    <tr>
        <td>dropwizard-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JaxRsContext</code> and <code class="highlighter-rouge">JEEContext</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">ServletSessionStore</code> and <code class="highlighter-rouge">JEESessionStore</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultJaxRsHttpActionAdapter.INSTANCE</code> and <code class="highlighter-rouge">JEEHttpActionAdapter.INSTANCE</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JaxRsUrlResolver</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JaxRsAjaxRequestResolver</code></td>
    </tr>
    <tr>
        <td>http4s-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">Http4sWebContext</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">Http4sCacheSessionStore</code>, <code class="highlighter-rouge">Http4sCookieSessionStore</code> or <code class="highlighter-rouge">Http4sGenericSessionStore</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultHttpActionAdapter</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultUrlResolver</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultAjaxRequestResolver</code></td>
    </tr>
    <tr>
        <td>Knox</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEEContext</code> (federation provider)</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">KnoxSessionStore</code> (encrypted cookies) or <code class="highlighter-rouge">JEESessionStore</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">JEEHttpActionAdapter.INSTANCE</code> (federation)</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultUrlResolver</code> (federation)</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultAjaxRequestResolver</code> (federation)</td>
    </tr>
    <tr>
        <td>jooby-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">Pac4jContext</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">SessionStoreImpl</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">ActionAdapterImpl</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">UrlResolverImpl</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br /><code class="highlighter-rouge">DefaultAjaxRequestResolver</code></td>
    </tr>
</table>
