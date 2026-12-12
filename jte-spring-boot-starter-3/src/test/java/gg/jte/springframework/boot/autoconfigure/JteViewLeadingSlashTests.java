package gg.jte.springframework.boot.autoconfigure;

import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JteViewLeadingSlashTests {

    @TempDir
    Path templateDirectory;

    @TempDir
    Path classDirectory;

    TemplateEngine templateEngine;

    @BeforeEach
    void setUp() throws IOException {
        Files.writeString(templateDirectory.resolve("hello.jte"), "Hello");
        templateEngine = TemplateEngine.create(new DirectoryCodeResolver(templateDirectory), classDirectory, ContentType.Plain);
    }

    @Test
    void servletViewFindsTemplateWithLeadingSlash() {
        JteView view = new JteView(templateEngine);
        view.setUrl("/hello.jte");

        assertThat(view.checkResource(Locale.ROOT)).isTrue();
    }

    @Test
    void servletViewRendersTemplateWithLeadingSlash() throws Exception {
        JteView view = new JteView(templateEngine);
        view.setUrl("/hello.jte");
        HttpServletResponse response = mock(HttpServletResponse.class);
        StringWriter body = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(body));

        view.renderMergedTemplateModel(Map.of(), mock(HttpServletRequest.class), response);

        assertThat(body).hasToString("Hello");
    }

    @Test
    void servletViewStillReportsMissingTemplateWithLeadingSlash() {
        JteView view = new JteView(templateEngine);
        view.setUrl("/does-not-exist.jte");

        assertThat(view.checkResource(Locale.ROOT)).isFalse();
    }

    @Test
    void reactiveViewFindsTemplateWithLeadingSlash() {
        ReactiveJteView view = new ReactiveJteView(templateEngine);
        view.setUrl("/hello.jte");

        assertThat(view.checkResourceExists(Locale.ROOT)).isTrue();
    }

    @Test
    void servletViewStripsOnlyOneLeadingSlash() {
        JteView view = new JteView(templateEngine);
        view.setUrl("//hello.jte");

        assertThat(view.checkResource(Locale.ROOT)).isFalse();
    }
}
