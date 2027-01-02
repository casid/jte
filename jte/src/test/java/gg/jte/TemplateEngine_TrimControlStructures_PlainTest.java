package gg.jte;

import gg.jte.output.StringOutput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for mode {@link TemplateEngine#setTrimControlStructures(boolean)}, with {@link ContentType#Plain}
 */
@SuppressWarnings("SameParameterValue")
public class TemplateEngine_TrimControlStructures_PlainTest {
    String templateName = "test/template.jte";

    DummyCodeResolver dummyCodeResolver = new DummyCodeResolver();
    TemplateEngine templateEngine = TemplateEngine.create(dummyCodeResolver, ContentType.Plain);
    Map<String, Object> params = new HashMap<>();

    @BeforeEach
    void setUp() {
        templateEngine.setTrimControlStructures(true);
    }

    @Test
    void whitespacesAtTemplateBegin() {
        params.put("name", "klaus");
        givenTemplate("\n\n@import java.lang.String\n\n\n@param String name\nHello ${name}!");
        thenOutputIs("Hello klaus!");
    }

    @Test
    void ifStatement() {
        givenTemplate(
                """
                        @if(true)
                            Yay,
                            it's true!
                        @endif
                        """);
        thenOutputIs("Yay,\nit's true!\n");
    }

    @Test
    void ifStatement_oneLineWithSpace() {
        givenTemplate("@if(true) @endifYay");
        thenOutputIs(" Yay");
    }

    @Test
    void ifStatement_varyingIndentations1() {
        givenTemplate(
                """
                        @if(true)
                            Yay,
                          it's true!
                        @endif
                        """);
        thenOutputIs("Yay,\nit's true!\n");
    }

    @Test
    void ifStatement_varyingIndentations2() {
        givenTemplate(
                """
                        @if(true)
                          Yay,
                            it's true!
                        @endif
                        """);
        thenOutputIs("Yay,\n  it's true!\n");
    }

    @Test
    void ifStatementNested() {
        givenTemplate(
                """
                        @if(true)
                            @if(true)
                                Yay,
                                it's double true!
                            @endif
                        @endif
                        """);
        thenOutputIs("Yay,\nit's double true!\n");
    }

    @Test
    void ifStatementNestedDiv() {
        givenTemplate(
                """
                        <div>
                            @if(true)
                                @if(true)
                                    Yay,
                                    it's double true!
                                @endif
                            @endif
                        </div>
                        """);

        thenOutputIs(
                """
                        <div>
                            Yay,
                            it's double true!
                        </div>
                        """);
    }

    @Test
    void comment() {
        givenTemplate("@param String hello = \"hello\"\n${hello}\n<%-- comment --%>\nworld!");
        thenOutputIs("hello\nworld!");
    }

    @Test
    void raw() {
        givenTemplate("""
                @if(true)
                  @raw
                    @template(foo, bar) => ${something}
                  @endraw
                @endif""");
        thenOutputIs("@template(foo, bar) => ${something}\n");
    }

    @Test
    void raw_oneLine() {
        givenTemplate("@rawfoo@endraw");
        thenOutputIs("foo");
    }

    @Test
    void variable() {
        givenTemplate(
                """
                        !{int x = 1;}
                        !{int y = 2;}
                        ${x + y}
                        done..
                        """
        );
        thenOutputIs("3\ndone..\n");
    }

    @Test
    void template() {
        givenTag("my.jte", "hello..");
        givenTemplate(
                """
                        @if(true)
                            @template.tag.my()
                        @endif
                        Next line""");
        thenOutputIs("hello..\nNext line");
    }

    @Test
    void emptyLineAfterControlStructure_for() {
        givenTemplate("""
                | name |
                |------|
                @for(var name : java.util.List.of("a", "b"))
                | ${name} |
                @endfor

                Some text
                """);
        thenOutputIs("""
                | name |
                |------|
                | a |
                | b |

                Some text
                """);
    }

    @Test
    void emptyLineAfterControlStructure_forBody() {
        givenTemplate("@for(int i = 0; i < 2; ++i)\n\n${i}\n@endfor\nend");
        thenOutputIs("\n0\n\n1\nend");
    }

    @Test
    void emptyLineAfterControlStructure_ifElse() {
        givenTemplate("@for(int i = 0; i < 3; ++i)\n@if(i == 0)\n\nfoo\n@elseif(i == 1)\n\nbar\n@else\n\nbaz\n@endif\n@endfor\nend");
        thenOutputIs("\nfoo\n\nbar\n\nbaz\nend");
    }

    @Test
    void emptyLineAfterControlStructure_raw() {
        givenTemplate("@raw\n\n@if\n@endraw\n\nend");
        thenOutputIs("\n@if\n\nend");
    }

    @Test
    void emptyLineAfterControlStructure_variable() {
        givenTemplate("start\n!{var x = 1;}\n\n${x}");
        thenOutputIs("start\n\n1");
    }

    @Test
    void emptyLineAfterControlStructure_multiLineVariable() {
        givenTemplate("start\n!{\n    var x = 1;\n}\n\n${x}");
        thenOutputIs("start\n\n1");
    }

    @Test
    void emptyLineAfterControlStructure_comment() {
        givenTemplate("start\n<%-- comment --%>\n\nend");
        thenOutputIs("start\n\nend");
    }

    @Test
    void emptyLineAfterControlStructure_severalEmptyLines() {
        givenTemplate("@if(true)\nfoo\n@endif\n\n\nend");
        thenOutputIs("foo\n\n\nend");
    }

    @Test
    void emptyLineAfterControlStructure_nested() {
        givenTemplate("@if(true)\n    @if(true)\n        foo\n    @endif\n\n    bar\n@endif\n");
        thenOutputIs("foo\n\nbar\n");
    }

    @Test
    void emptyLineAfterControlStructure_nestedWithWhitespace() {
        givenTemplate("@if(true)\n    @if(true)\n        foo\n    @endif\n    \n    bar\n@endif\n");
        thenOutputIs("foo\n\nbar\n");
    }

    @Test
    void emptyLineAfterControlStructure_betweenBlocks() {
        givenTemplate("@if(true)\nfoo\n@endif\n\n@if(true)\nbar\n@endif\n");
        thenOutputIs("foo\n\nbar\n");
    }

    @Test
    void emptyLineAfterControlStructure_windowsLineEndings() {
        givenTemplate("@if(true)\r\nfoo\r\n@endif\r\n\r\nend");
        thenOutputIs("foo\r\n\r\nend");
    }

    private void givenTag(String name, String code) {
        dummyCodeResolver.givenCode("tag/" + name, code);
    }

    private void givenTemplate(String template) {
        dummyCodeResolver.givenCode(templateName, template);
    }

    private void thenOutputIs(String expected) {
        StringOutput output = new StringOutput();
        templateEngine.render(templateName, params, output);

        assertThat(output.toString()).isEqualTo(expected);
    }
}