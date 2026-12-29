package gg.jte.compiler;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

public final class ContentBlockDiagnostic {
    private static final Pattern CONTEXT = Pattern.compile("jteOutput\\.setContext\\(\"([^\"]+)\", null\\);?");

    // javac prints argument types in parentheses. Kotlin quotes the actual type.
    private static final Pattern CONTENT_TYPE = Pattern.compile("\\((?:Html)?Content\\)|\\(<anonymous HtmlContent>\\)|'(?:Html)?Content[?!]?'");

    private ContentBlockDiagnostic() {
    }

    public static boolean matches(String diagnostic) {
        return diagnostic != null && diagnostic.contains("writeScalarValue") && CONTENT_TYPE.matcher(diagnostic).find();
    }

    public static String format(Path source, int line, String fallback) {
        // Both generators emit the enclosing tag's context just before the scalar write.
        if (line < 2) {
            return fallback;
        }
        try (var lines = Files.lines(source)) {
            var code = lines.skip(line - 2L).limit(2).map(String::trim).toList();
            if (code.size() != 2 || !code.get(1).startsWith("jteOutput.writeScalarValue(")) {
                return fallback;
            }
            var matcher = CONTEXT.matcher(code.get(0));
            if (matcher.matches()) {
                String tag = matcher.group(1);
                String message = "Content blocks are not allowed inside <" + tag + "> tags.";
                if ("script".equalsIgnoreCase(tag)) {
                    message += " Write JavaScript directly inside the <script> tag instead.";
                }
                return message;
            }
        } catch (IOException | UncheckedIOException ignored) {
            // Keep the original compiler diagnostic if the generated source is unavailable.
        }
        return fallback;
    }
}
