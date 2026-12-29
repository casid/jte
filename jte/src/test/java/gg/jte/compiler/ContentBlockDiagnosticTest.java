package gg.jte.compiler;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ContentBlockDiagnosticTest {
    @Test
    void matchesLocalizedCompilerMessages() {
        assertThat(ContentBlockDiagnostic.matches("エラー: writeScalarValueに適切なメソッドが見つかりません(Content)")).isTrue();
        assertThat(ContentBlockDiagnostic.matches("fun writeScalarValue(p0: String!): Unit:\n  型の不一致: 'HtmlContent'")).isTrue();
    }

    @Test
    void ignoresOtherMethodsAndTypes() {
        assertThat(ContentBlockDiagnostic.matches("otherMethod(Content)")).isFalse();
        assertThat(ContentBlockDiagnostic.matches("writeScalarValue(OtherContent)")).isFalse();
    }
}
