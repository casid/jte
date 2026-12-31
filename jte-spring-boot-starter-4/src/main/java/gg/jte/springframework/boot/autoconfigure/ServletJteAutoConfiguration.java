package gg.jte.springframework.boot.autoconfigure;

import gg.jte.TemplateEngine;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingFilterBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.autoconfigure.web.ConditionalOnEnabledResourceChain;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.webmvc.autoconfigure.error.DefaultErrorViewResolver;
import org.springframework.boot.webmvc.autoconfigure.error.ErrorViewResolver;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.resource.ResourceUrlEncodingFilter;
import org.springframework.web.servlet.view.AbstractTemplateViewResolver;

@AutoConfiguration(beforeName = "org.springframework.boot.webmvc.autoconfigure.error.ErrorMvcAutoConfiguration")
@ConditionalOnClass({TemplateEngine.class, AbstractTemplateViewResolver.class})
@ConditionalOnWebApplication(type = Type.SERVLET)
@EnableConfigurationProperties(JteProperties.class)
public class ServletJteAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(JteViewResolver.class)
    public JteViewResolver jteViewResolver(TemplateEngine templateEngine, JteProperties jteProperties) {
        return new JteViewResolver(templateEngine, jteProperties);
    }

    /**
     * Makes {@code response.encodeURL()} return versioned static resource URLs, as Spring Boot does for FreeMarker
     * and Thymeleaf.
     */
    @Bean
    @ConditionalOnEnabledResourceChain
    @ConditionalOnMissingFilterBean
    public FilterRegistrationBean<ResourceUrlEncodingFilter> resourceUrlEncodingFilter() {
        FilterRegistrationBean<ResourceUrlEncodingFilter> registration = new FilterRegistrationBean<>(new ResourceUrlEncodingFilter());
        registration.setDispatcherTypes(DispatcherType.REQUEST, DispatcherType.ERROR);
        return registration;
    }

    /**
     * Registering an {@link ErrorViewResolver} makes Spring Boot back off from its own one, which would drop
     * static error pages. Therefore the default resolver is used as fallback.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({ErrorViewResolver.class, WebProperties.class})
    static class ErrorViewConfiguration {

        @Bean
        @ConditionalOnMissingBean(ErrorViewResolver.class)
        public JteErrorViewResolver jteErrorViewResolver(TemplateEngine templateEngine, JteProperties jteProperties,
                                                         ApplicationContext applicationContext, ObjectProvider<WebProperties> webProperties) {
            return new JteErrorViewResolver(templateEngine, jteProperties,
                    new DefaultErrorViewResolver(applicationContext, webProperties.getIfAvailable(WebProperties::new).getResources()));
        }
    }
}
