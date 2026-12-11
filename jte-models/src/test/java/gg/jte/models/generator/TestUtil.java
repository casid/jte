package gg.jte.models.generator;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static gg.jte.extension.api.mocks.MockTemplateDescription.mockTemplateDescription;
import static org.assertj.core.api.Assertions.assertThat;

public class TestUtil {

    @ParameterizedTest
    @CsvSource({
            "hello.jte, hello",
            "pages/user-profile.jte, pagesUserProfile",
            "errors/404.jte, errors404",
            "-foo.jte, Foo",
            "404.jte, _404",
            "404-error.jte, _404Error",
            "500-error.jte, _500Error",
            "-404.jte, _404",
            "2fa.jte, _2fa",
            "2-fa.jte, _2Fa",
    })
    public void methodName(String templateName, String expectedMethodName) {
        assertThat(Util.methodName(mockTemplateDescription().name(templateName))).isEqualTo(expectedMethodName);
    }
}
