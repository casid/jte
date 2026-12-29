package gg.jte.springframework.boot.autoconfigure;

import gg.jte.TemplateEngine;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.webmvc.autoconfigure.error.ErrorViewResolver;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.ModelAndView;

import java.util.Map;

/**
 * Resolves error pages from jte templates, following the convention of Spring Boot:
 * {@code error/<status>} (e.g. {@code error/404}), then {@code error/4xx} or {@code error/5xx}.
 * If there is no such template, the lookup is delegated to the given fallback resolver.
 */
public class JteErrorViewResolver implements ErrorViewResolver {

    private final TemplateEngine templateEngine;
    private final String suffix;
    private final ErrorViewResolver fallback;

    public JteErrorViewResolver(TemplateEngine templateEngine, JteProperties jteProperties, ErrorViewResolver fallback) {
        this.templateEngine = templateEngine;
        this.suffix = jteProperties.getTemplateSuffix();
        this.fallback = fallback;
    }

    @Override
    public ModelAndView resolveErrorView(HttpServletRequest request, HttpStatus status, Map<String, Object> model) {
        ModelAndView result = resolve("error/" + status.value(), status, model);
        if (result == null) {
            String series = status.is4xxClientError() ? "error/4xx" : status.is5xxServerError() ? "error/5xx" : null;
            if (series != null) {
                result = resolve(series, status, model);
            }
        }
        if (result == null && fallback != null) {
            result = fallback.resolveErrorView(request, status, model);
        }
        return result;
    }

    private ModelAndView resolve(String viewName, HttpStatus status, Map<String, Object> model) {
        return templateEngine.hasTemplate(viewName + suffix) ? new ModelAndView(viewName, model, status) : null;
    }
}
