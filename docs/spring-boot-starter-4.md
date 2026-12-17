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
