package gg.jte.springframework.boot.autoconfigure;

import gg.jte.TemplateEngine;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.web.servlet.resource.ResourceUrlEncodingFilter;
import org.springframework.web.servlet.view.AbstractTemplateViewResolver;

import static org.assertj.core.api.Assertions.assertThat;

public class ServletJteAutoConfigurationTests {

    private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(JteAutoConfiguration.class, ServletJteAutoConfiguration.class, ReactiveJteAutoConfiguration.class))
            .withPropertyValues("gg.jte.developmentMode:true");

    @Test
    void autoConfigurationBackOffWithoutJte() {
        this.contextRunner.withClassLoader(new FilteredClassLoader("gg.jte"))
                .run((context) -> assertThat(context)
                        .hasNotFailed()
                        .doesNotHaveBean(TemplateEngine.class));
    }

    @Test
    void templateEngineIsAvailable() {
        this.contextRunner.run((context) -> assertThat(context)
                .hasNotFailed()
                .hasSingleBean(TemplateEngine.class));
    }

    @Test
    void jteViewResolverIsAvailable() {
        this.contextRunner.run((context) -> assertThat(context)
                .hasNotFailed()
                .hasSingleBean(JteViewResolver.class)
                .doesNotHaveBean(ReactiveJteViewResolver.class));
    }

    @Test
    void missingAbstractTemplateViewResolver() {
        this.contextRunner.withClassLoader(new FilteredClassLoader(AbstractTemplateViewResolver.class))
                .run((context) -> assertThat(context)
                        .hasNotFailed()
                        .hasSingleBean(TemplateEngine.class)
                        .doesNotHaveBean(JteViewResolver.class));
    }

    @Test
    void resourceUrlEncodingFilterIsRegisteredWithResourceChain() {
        this.contextRunner.withPropertyValues("spring.web.resources.chain.strategy.content.enabled=true")
                .run((context) -> assertThat(context)
                        .hasNotFailed()
                        .getBean("resourceUrlEncodingFilter", FilterRegistrationBean.class)
                        .satisfies(registration -> assertThat(registration.getFilter()).isInstanceOf(ResourceUrlEncodingFilter.class)));
    }

    @Test
    void resourceUrlEncodingFilterIsNotRegisteredWithoutResourceChain() {
        this.contextRunner.withPropertyValues("spring.web.resources.chain.enabled=false")
                .run((context) -> assertThat(context)
                        .hasNotFailed()
                        .doesNotHaveBean(FilterRegistrationBean.class));
    }

    @Test
    void resourceUrlEncodingFilterBacksOffForExistingFilter() {
        this.contextRunner.withPropertyValues("spring.web.resources.chain.strategy.content.enabled=true")
                .withBean("customFilter", ResourceUrlEncodingFilter.class, ResourceUrlEncodingFilter::new)
                .run((context) -> assertThat(context)
                        .hasNotFailed()
                        .hasSingleBean(ResourceUrlEncodingFilter.class)
                        .doesNotHaveBean(FilterRegistrationBean.class));
    }
}
