package gg.jte.springframework.boot.autoconfigure;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.MappingMatch;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockHttpServletMapping;
import org.springframework.stereotype.Controller;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.ui.Model;
import org.springframework.util.DigestUtils;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Renders static resource URLs with {@code response.encodeURL()}, using the filter registered by the starter.
 */
public class ResourceUrlEncodingTests {

    private static final String JTE = "gg.jte.development-mode=true";
    private static final String TEMPLATES = "gg.jte.template-location=src/test/jte";
    private static final String SERVLET = "spring.main.web-application-type=servlet";
    private static final String CONTENT = "spring.web.resources.chain.strategy.content.enabled=true";

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import({EncodeUrlController.class, ResponseAdvice.class})
    static class Application {
    }

    @Controller
    static class EncodeUrlController {
        @GetMapping("/encode")
        String encode(@RequestParam("path") String path, Model model) {
            model.addAttribute("path", path);
            return "encodeUrl";
        }
    }

    @ControllerAdvice
    static class ResponseAdvice {
        @ModelAttribute("response")
        HttpServletResponse response(HttpServletResponse response) {
            return response;
        }
    }

    /** The helper from the documentation, used by error/404.jte. */
    public static class StaticResources {
        public static String resourceUrl(String path) {
            var attributes = (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
            return attributes.getResponse().encodeURL(attributes.getRequest().getContextPath() + path);
        }
    }

    @Nested
    @SpringBootTest(classes = Application.class, properties = {JTE, TEMPLATES, SERVLET, CONTENT})
    @AutoConfigureMockMvc
    class ContentVersioning {

        @Autowired
        MockMvc mvc;

        @Test
        void versionedUrlIsRenderedAndServed() throws Exception {
            assertThat(render(mvc, "/css/bundle.css")).contains("href=\"" + versionedCss() + "\"");
            mvc.perform(get(versionedCss())).andExpect(status().isOk()).andExpect(content().bytes(css()));
        }

        @Test
        void queryAndFragmentArePreservedAndEscaped() throws Exception {
            assertThat(render(mvc, "/css/bundle.css?theme=dark&lang=en#style"))
                    .contains("href=\"" + versionedCss() + "?theme=dark&amp;lang=en#style\"");
        }

        @ParameterizedTest
        @ValueSource(strings = {"https://example.com/a.css", "//cdn.example.com/a.css", "#fragment", "relative/a.css", "/css/missing.css"})
        void otherUrlsAreUnchanged(String url) throws Exception {
            assertThat(render(mvc, url)).contains("href=\"" + url + "\"");
        }

        @Test
        void contextPathMustBePartOfTheUrl() throws Exception {
            assertThat(renderWithContextPath("/app/css/bundle.css")).contains("href=\"/app" + versionedCss() + "\"");
            assertThat(renderWithContextPath("/css/bundle.css")).contains("href=\"/css/bundle.css\"");
        }

        @Test
        void servletPathMustBePartOfTheUrl() throws Exception {
            var mapping = new MockHttpServletMapping("encode", "/mvc/*", "dispatcherServlet", MappingMatch.PATH);
            String html = mvc.perform(get("/app/mvc/encode").contextPath("/app").servletPath("/mvc").pathInfo("/encode")
                            .with(request -> {
                                request.setHttpServletMapping(mapping);
                                return request;
                            })
                            .param("path", "/app/mvc/css/bundle.css"))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

            assertThat(html).contains("href=\"/app/mvc" + versionedCss() + "\"");
        }

        private String renderWithContextPath(String path) throws Exception {
            return mvc.perform(get("/app/encode").contextPath("/app").param("path", path))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        }
    }

    @Nested
    @SpringBootTest(classes = Application.class, properties = {JTE, TEMPLATES, SERVLET,
            "spring.web.resources.chain.strategy.fixed.enabled=true",
            "spring.web.resources.chain.strategy.fixed.version=v42"})
    @AutoConfigureMockMvc
    class FixedVersioning {
        @Test
        void versionedUrlIsRendered(@Autowired MockMvc mvc) throws Exception {
            assertThat(render(mvc, "/css/bundle.css")).contains("href=\"/v42/css/bundle.css\"");
        }
    }

    @Nested
    @SpringBootTest(classes = Application.class, properties = {JTE, TEMPLATES, SERVLET})
    @AutoConfigureMockMvc
    class WithoutVersioning {
        @Test
        void urlIsUnchanged(@Autowired MockMvc mvc) throws Exception {
            assertThat(render(mvc, "/css/bundle.css")).contains("href=\"/css/bundle.css\"");
        }
    }

    /** MockMvc has no error dispatch, so this needs a real servlet container. */
    @Nested
    @SpringBootTest(classes = Application.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
            properties = {JTE, TEMPLATES, SERVLET, CONTENT, "server.servlet.context-path=/app"})
    class ErrorDispatch {
        @Test
        void versionedUrlIsRenderedOnErrorPage(@LocalServerPort int port) throws Exception {
            var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/app/missing"))
                    .header("Accept", "text/html").build();
            HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());

            assertThat(response.statusCode()).isEqualTo(404);
            assertThat(response.body()).contains("href=\"/app" + versionedCss() + "\"");
        }
    }

    private static String render(MockMvc mvc, String path) throws Exception {
        return mvc.perform(get("/encode").param("path", path))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static byte[] css() throws IOException {
        return new ClassPathResource("static/css/bundle.css").getContentAsByteArray();
    }

    private static String versionedCss() throws IOException {
        return "/css/bundle-" + DigestUtils.md5DigestAsHex(css()) + ".css";
    }
}
