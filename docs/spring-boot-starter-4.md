---
title: jte Spring Boot 4 Starter
description: A Spring Boot 4 Starter to swiftly integrate jte
---

# Spring Boot Starter

This [starter](https://docs.spring.io/spring-boot/4.0/reference/using/build-systems.html#using.build-systems.starters) is compatible with Spring Boot 4.x!

## Add required dependencies

=== "Maven"

    ```xml linenums="1"
    <dependency>
        <groupId>gg.jte</groupId>
        <artifactId>jte-spring-boot-starter-4</artifactId>
        <version>{{ latest-git-tag }}</version>
    </dependency>
    ```

=== "Gradle"

    ```groovy linenums="1"
    implementation "gg.jte:jte-spring-boot-starter-4:{{ latest-git-tag }}"
    ```

## Usage

The starter configures a `org.springframework.web.servlet.ViewResolver` and a jte Template engine. Now you can return a string, pointing to template file name and the resolver will take care to instantiate the view and render the template.

!!! info

    By default, the templates are expected at `src/main/jte`.

```html linenums="1"
@import com.example.demo.DemoModel

@param DemoModel model

Hello ${model.text}!
```

```java linenums="1"
@GetMapping("/") 
public String view(Model model, HttpServletResponse response) {
    model.addAttribute("model", new DemoModel("Hello World"));
    return "demo";
}
```

You can use it with Spring WebMVC as well as with Spring WebFlux.

### Error pages

With Spring WebMVC, the starter resolves error pages from jte templates, following the convention of Spring Boot. For an error with the status `404`, the first of these templates that exists is rendered:

1. `error/404.jte`
2. `error/4xx.jte` (`error/5xx.jte` for server errors)

The response keeps the status of the error. The model contains the error attributes of Spring Boot, for example `status`, `error` and `path`, so you can declare them as parameters:

```html title="src/main/jte/error/404.jte" linenums="1"
@param int status
@param String path

<h1>Error ${status}</h1>
<p>Nothing found at ${path}</p>
```

If there is no matching template, Spring Boot looks for a static error page (for example `error/404.html` in `static`), as it does without jte.

!!! info

    The file suffix and the template location are the ones of the [configuration](#configuration). Error pages are not resolved from jte templates with Spring WebFlux. If you define your own `ErrorViewResolver` bean, the starter does not register its resolver.

### Versioned static resources

Spring Boot can serve static resources under versioned URLs, for example with a hash of their content:

```properties linenums="1"
spring.web.resources.chain.strategy.content.enabled=true
spring.web.resources.chain.strategy.content.paths=/**
```

With Spring WebMVC and such a version strategy, the starter registers Spring's `ResourceUrlEncodingFilter`, unless your application already has one. `HttpServletResponse.encodeURL()` then returns the versioned URL of a static resource. URLs written literally in a template are not changed.

To use it, pass the response to your templates:

```java linenums="1"
@ControllerAdvice
public class ResponseAdvice {
    @ModelAttribute("response")
    public HttpServletResponse response(HttpServletResponse response) {
        return response;
    }
}
```

```html linenums="1"
@param jakarta.servlet.http.HttpServletResponse response

<link href="${response.encodeURL("/css/bundle.css")}" rel="stylesheet" />
```

This renders a URL like `/css/bundle-<md5>.css`. If there is no such resource, the URL is not versioned.

If you don't want to pass the response through layouts and nested templates, use a static helper instead:

```java linenums="1"
package com.example.demo;

public class StaticResources {
    public static String resourceUrl(String path) {
        var attributes = (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
        return attributes.getResponse().encodeURL(attributes.getRequest().getContextPath() + path);
    }
}
```

```html linenums="1"
@import static com.example.demo.StaticResources.resourceUrl

<link href="${resourceUrl("/css/bundle.css")}" rel="stylesheet" />
```

!!! warning

    - `encodeURL()` expects the full path. If your application has a context path (`server.servlet.context-path`) or a servlet path (`spring.mvc.servlet.path`), the URL must start with it, otherwise it is not versioned. The static helper above adds the context path.
    - `encodeURL()` is also used for session tracking. The servlet container may append the session ID to the URL (`;jsessionid=...`) on the request that creates the session. Set `server.servlet.session.tracking-modes=cookie` to prevent this. With the default configuration of Spring Security, the session ID is not appended.

## Configuration 

By default, the template files are expected in `src/main/jte`, You can also set the templateSuffix of your jte templates

````properties linenums="1"
gg.jte.templateLocation=src/main/jte
gg.jte.templateSuffix=.jte
````

### Development 

If you set `developmentMode = true` the jte [file watcher](hot-reloading.md) will watch for changes in templates and recompile them.

!!! warning

    This only works with a JDK!

```properties linenums="1"
gg.jte.developmentMode=true
```

Runtime-compiled templates are written to `jte-classes` relative to the application's working directory by default.
In the Spring Boot 4 starters, you can set `gg.jte.class-directory` to an absolute or relative path:

```properties linenums="1"
gg.jte.class-directory=target/jte-classes
```

This setting applies to both `jte-spring-boot-starter-4` and `jte-spring-boot-starter-4-core`, including Spring WebMVC and WebFlux. It does not configure the Maven or Gradle plugin's precompiled output.

In development mode, you can also set `trimControlStructures = true` which will trim control structures.

```properties linenums="1"
gg.jte.trimControlStructures=true
```

### Production

To use [precompiled Templates](pre-compiling.md) in production, for use with a JRE environment, you need to configure the Maven/Gradle Plugin to precompile your templates:

````properties linenums="1"
gg.jte.usePrecompiledTemplates=true
````

The `jte-spring-boot-starter-4` package includes auto-configuration for both a `org.springframework.web.servlet.ViewResolver` and the jte `TemplateEngine`.
If you only need the `TemplateEngine`, use `jte-spring-boot-starter-4-core` instead, which provides the same `TemplateEngine` auto-configuration without registering a `ViewResolver`.

=== "Maven"

    ```xml linenums="1"
    <dependency>
        <groupId>gg.jte</groupId>
        <artifactId>jte-spring-boot-starter-4-core</artifactId>
        <version>{{ latest-git-tag }}</version>
    </dependency>
    ```

=== "Gradle"

    ```groovy linenums="1"
    implementation "gg.jte:jte-spring-boot-starter-4-core:{{ latest-git-tag }}"
    ```
