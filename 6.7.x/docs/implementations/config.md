---
layout: idoc
title: Implementations comparison for configuration
seo_title: "Compare security configuration across frameworks | pac4j"
description: "Compare how Java framework integrations define and supply pac4j security configuration for authentication and authorization."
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
        <th>The configuration can be defined by properties<br />(YAML or properties file)</th>
        <th>The configuration can be defined by source code</th>
    </tr>
    <tr>
        <td>spring-webmvc-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" />via dependency injection</td>
    </tr>
    <tr>
        <td>spring-webflux-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" />via dependency injection</td>
    </tr>
    <tr>
        <td>jee-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">ConfigFactory</code> servlet parameter or via dependency injection (using Spring/Guice)</td>
    </tr>
    <tr>
        <td>buji-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using .ini files</td>
        <td><img src="/img/supported.svg" alt="Supported" />via dependency injection (using Spring)</td>
    </tr>
    <tr>
        <td>spring-security-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" />via dependency injection</td>
    </tr>
    <tr>
        <td>play-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" />via dependency injection</td>
    </tr>
    <tr>
        <td>vertx-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /></td>
    </tr>
    <tr>
        <td>spark-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /></td>
    </tr>
    <tr>
        <td>javalin-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /></td>
    </tr>
    <tr>
        <td>ratpack-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /></td>
    </tr>
    <tr>
        <td>pippo-pac4j</td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using the <code class="highlighter-rouge">SettingsConfigFactory</code> (<code class="highlighter-rouge">pac4j.*</code> settings)</td>
        <td><img src="/img/supported.svg" alt="Supported" /></td>
    </tr>
    <tr>
        <td>undertow-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /></td>
    </tr>
    <tr>
        <td>CAS (authentication delegation)</td>
        <td><img src="/img/supported.svg" alt="Supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />via customization</td>
    </tr>
    <tr>
        <td>jax-rs-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /></td>
    </tr>
    <tr>
        <td>dropwizard-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /><br />pac4j components are defined in a custom <code class="highlighter-rouge">ConfigFactory</code></td>
        <td><img src="/img/supported.svg" alt="Supported" /><br />using a custom <code class="highlighter-rouge">ConfigFactory</code></td>
    </tr>
    <tr>
        <td>http4s-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /></td>
    </tr>
    <tr>
        <td>Knox</td>
        <td><img src="/img/supported.svg" alt="Supported" /></td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
    </tr>
    <tr>
        <td>jooby-pac4j</td>
        <td><img src="/img/unsupported.svg" alt="Not supported" /></td>
        <td><img src="/img/supported.svg" alt="Supported" /></td>
    </tr>
</table>
