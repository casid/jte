package gg.jte.compiler;

import gg.jte.ContentType;
import gg.jte.TemplateConfig;
import gg.jte.html.HtmlPolicy;
import gg.jte.html.HtmlPolicyException;
import gg.jte.runtime.StringUtils;

import java.util.*;
import java.util.regex.Pattern;

public final class TemplateParser {
    private final String templateCode;
    private final TemplateType type;
    private final TemplateParserVisitor visitor;
    private final TemplateConfig config;
    private final ContentType contentType;
    private final HtmlPolicy htmlPolicy;
    private final String[] htmlTags;
    private final boolean trimControlStructures;
    private final boolean htmlCommentsPreserved;

    private final Deque<Mode> stack = new ArrayDeque<>();
    private final Deque<Indent> indentStack = new ArrayDeque<>();
    private final Deque<HtmlTag> htmlStack = new ArrayDeque<>();

    private Mode currentMode;
    private Mode previousControlStructureTrimmed;
    private List<Mode> initialModes;
    private HtmlTag currentHtmlTag;
    private int depth;
    private boolean paramsComplete;
    private boolean outputPrevented;
    private boolean tagClosed;
    private int i;
    private int startIndex;
    private int endIndex;

    private int lastIndex = 0;
    private int lastLineIndex = 0;
    private int lastTrimmedIndex = -1;
    private int htmlCommentLineEnd = -1;

    private char currentChar;

    public TemplateParser(String templateCode, TemplateType type, TemplateParserVisitor visitor, TemplateConfig config) {
        this.templateCode = templateCode;
        this.type = type;
        this.visitor = visitor;
        this.config = config;
        this.contentType = config.contentType;
        this.htmlPolicy = config.htmlPolicy;
        this.htmlTags = config.htmlTags;
        this.trimControlStructures = config.trimControlStructures;
        this.htmlCommentsPreserved = config.htmlCommentsPreserved;

        this.startIndex = 0;
        this.endIndex = templateCode.length();

    }

    public void setStartIndex(int startIndex) {
        this.startIndex = startIndex;
        this.lastIndex = startIndex;
        this.lastLineIndex = startIndex;
    }

    public void setEndIndex(int endIndex) {
        this.endIndex = endIndex;
    }

    public void setInitialModes(List<Mode> initialModes) {
        this.initialModes = initialModes;
    }

    public void setParamsComplete(boolean paramsComplete) {
        this.paramsComplete = paramsComplete;
    }

    public void parse() {
        parse(0);
    }

    public void parse(int startingDepth) {
        try {
            doParse(startingDepth);
        } catch (HtmlPolicyException e) {
            visitor.onError(e.getMessage());
        }
    }

    private void doParse(int startingDepth) {
        currentMode = Mode.Text;
        stack.push(currentMode);

        if (initialModes != null) {
            for (Mode initialMode : initialModes) {
                push(initialMode);
            }
        }

        depth = startingDepth;

        for (i = startIndex; i < endIndex; ++i) {
            currentChar = templateCode.charAt(i);

            if (!currentMode.isComment() && regionMatches("@import") && isParamOrImportAllowed()) {
                push(Mode.Import);
                lastIndex = i + 1;
            } else if (currentMode == Mode.Import && currentChar == '\n') {
                extract(templateCode, lastIndex, i, (depth, content) -> visitor.onImport(content.trim()));
                pop();
                lastIndex = i + 1;
            } else if (!currentMode.isComment() && regionMatches("@param") && isParamOrImportAllowed()) {
                push(Mode.Param);
                lastIndex = i + 1;
            } else if (currentMode == Mode.Param && currentChar == '\n') {
                extract(templateCode, lastIndex, i, (depth, content) -> visitor.onParam(content.trim()));
                pop();
                lastIndex = i + 1;
            } else if (currentMode == Mode.Text && regionMatches("@raw")) {
                extractTextPart(i - 3, Mode.Raw);
                lastIndex = i + 1;
                push(Mode.Raw);

                visitor.onRawStart(depth);
            } else if (currentMode == Mode.Content && regionMatches("@raw")) {
                push(Mode.Raw);
            } else if (currentMode == Mode.Raw && regionMatches("@endraw")) {
                pop();

                if (currentMode == Mode.Text) {
                    extractTextPart(i - 6, Mode.RawEnd);
                    lastIndex = i + 1;

                    visitor.onRawEnd(depth);
                }
            } else if (isCommentAllowed() && lookAheadRegionMatches("<%--")) {
                extractComment(Mode.Comment, i);
            } else if (isCommentAllowed() && lookAheadRegionMatches("<!--") && isHtmlCommentAllowed()) {
                extractComment(Mode.HtmlComment, i);
            } else if (isCommentAllowed() && lookAheadRegionMatches("/*") && isCssCommentAllowed()) {
                extractComment(Mode.CssComment, i);
            } else if (isCommentAllowed() && lookAheadRegionMatches("//") && isJsCommentAllowed()) {
                extractComment(Mode.JsComment, i);
            } else if (isCommentAllowed() && lookAheadRegionMatches("/*") && isJsCommentAllowed()) {
                extractComment(Mode.JsBlockComment, i);
            } else if (currentMode == Mode.Comment) {
                if (regionMatches("--%>")) {
                    pop();
                    lastIndex = i + 1;
                }
            } else if (currentMode == Mode.HtmlComment) {
                if (regionMatches("-->")) {
                    pop();
                    lastIndex = htmlCommentLineEnd == -1 ? i + 1 : htmlCommentLineEnd;
                    htmlCommentLineEnd = -1;
                }
            } else if (currentMode == Mode.CssComment || currentMode == Mode.JsBlockComment) {
                if (regionMatches("*/")) {
                    pop();
                    lastIndex = i + 1;
                }
            } else if (currentMode == Mode.JsComment) {
                if (currentChar == '\n') {
                    pop();
                    lastIndex = i;
                } else if (lookAheadRegionMatches("</script>")) {
                    pop();
                    lastIndex = i;
                }
            } else if (currentMode == Mode.Text && regionMatches("${")) {
                if (!outputPrevented) {
                    extractTextPart(i - 1, Mode.Code);
                    lastIndex = i + 1;
                }
                push(Mode.Code);
            } else if (currentMode == Mode.Text && regionMatches("$unsafe{")) {
                extractTextPart(i - 7, Mode.UnsafeCode);
                lastIndex = i + 1;
                push(Mode.UnsafeCode);
            } else if (currentMode == Mode.Text && regionMatches("!{")) {
                extractTextPart(i - 1, Mode.CodeStatement);
                lastIndex = i + 1;
                push(Mode.CodeStatement);
            } else if (currentChar == '}' && currentMode == Mode.CodeStatement) {
                pop();
                if (currentMode == Mode.Text) {
                    extract(templateCode, lastIndex, i, visitor::onCodeStatement);
                    lastIndex = i + 1;
                }
            } else if (currentChar == '\'' && currentMode.isTrackStrings()) {
                i = getCharacterLiteralEndIndex(i);
            } else if (currentChar == '"' && currentMode.isTrackStrings()) {
                push(Mode.JavaCodeString);
            } else if (currentChar == '"' && currentMode == Mode.JavaCodeString && (countBefore('\\') % 2 == 0)) {
                pop();
            } else if (currentChar == '}' && currentMode == Mode.Code) {
                pop();
                if (currentMode == Mode.Text && !outputPrevented) {
                    extractCodePart();
                }
            } else if (currentChar == '}' && currentMode == Mode.UnsafeCode) {
                pop();
                if (currentMode == Mode.Text) {
                    extract(templateCode, lastIndex, i, visitor::onUnsafeCodePart);
                    lastIndex = i + 1;
                }
            } else if (currentMode == Mode.Text && regionMatches("@if") && (nextChar() == '(' || Character.isWhitespace(nextChar()))) {
                extractTextPart(i - 2, Mode.Condition);
                lastIndex = i + 1;
                push(Mode.Condition);
            } else if (currentChar == '(' && (currentMode == Mode.Condition || currentMode == Mode.ConditionElse || currentMode == Mode.ForLoop)) {
                lastIndex = i + 1;
                push(new JavaCodeMode(currentChar, getCurrentTemplateLine()));
            } else if (currentMode.isTrackBraces() && (currentChar == '(' || currentChar == '{')) {
                push(new JavaCodeMode(currentChar, getCurrentTemplateLine()));
            } else if (currentMode.isTrackBraces() && (currentChar == ')' || currentChar == '}')) {
                if (currentMode == Mode.JavaCodeParam) {
                    TemplateCallMode previousMode = getPreviousMode(TemplateCallMode.class);
                    extract(templateCode, lastIndex, i, (d, c) -> {
                        if (!StringUtils.isBlank(c)) {
                            previousMode.addParam(c, getCurrentTemplateLine());
                        }
                    });
                } else if (currentMode instanceof JavaCodeMode javaCodeMode) {
                    char closingBrace = javaCodeMode.getClosingBrace();
                    if (currentChar != closingBrace) {
                        visitor.onError("Unexpected closing brace " + currentChar + ", expected " + closingBrace);
                    }
                }

                pop();

                if (currentMode == Mode.Text) {
                    visitor.onError("Unexpected closing brace " + currentChar);
                } else if (currentMode == Mode.Condition) {
                    extract(templateCode, lastIndex, i, visitor::onConditionStart);
                    lastIndex = i + 1;
                    push(Mode.Text);
                } else if (currentMode == Mode.ConditionElse) {
                    extract(templateCode, lastIndex, i, visitor::onConditionElse);
                    lastIndex = i + 1;
                    push(Mode.Text);
                } else if (currentMode == Mode.ForLoop) {
                    extract(templateCode, lastIndex, i, visitor::onForLoopStart);
                    lastIndex = i + 1;
                    push(Mode.Text);
                } else if (currentMode instanceof TemplateCallMode templateCallMode) {
                    if (contentType == ContentType.Html && currentHtmlTag != null) {
                        if (currentHtmlTag.innerTagsIgnored) {
                            visitor.onError("Template calls in <" + currentHtmlTag.name + "> blocks are not allowed.");
                        } else if (currentHtmlTag.isInAttributeString()) {
                            // A separately compiled template cannot inherit the caller's attribute escaping context.
                            visitor.onError("Template calls in HTML attribute values are not allowed.");
                        }
                    }

                    extract(templateCode, lastIndex, i, (d, c) -> visitor.onTemplateCall(d, templateCallMode.name.toString(), templateCallMode.params));
                    lastIndex = i + 1;
                    pop();
                }
            } else if (regionMatches("@`") && isContentExpressionAllowed()) {
                push(Mode.Content);
            } else if (currentChar == '`' && currentMode == Mode.Content) {
                pop();
            } else if (currentChar == ',' && currentMode == Mode.JavaCodeParam) {
                TemplateCallMode previousMode = getPreviousMode(TemplateCallMode.class);
                extract(templateCode, lastIndex, i, (d, c) -> {
                    if (!StringUtils.isBlank(c)) {
                        previousMode.addParam(c, getCurrentTemplateLine());
                    }
                });
                lastIndex = i + 1;
            } else if (currentMode == Mode.Text && regionMatches("@else") && !templateCode.startsWith("if", i + 1)) {
                extractTextPart(i - 4, Mode.ConditionElse);
                lastIndex = i + 1;

                pop();

                if (currentMode == Mode.ForLoop) {
                    visitor.onForLoopElse(depth);
                } else {
                    visitor.onConditionElse(depth);
                }
                push(Mode.Text);
            } else if (currentMode == Mode.Text && regionMatches("@elseif")) {
                extractTextPart(i - 6, Mode.ConditionElse);
                lastIndex = i + 1;

                pop();

                if (currentMode == Mode.Condition || currentMode == Mode.ConditionElse) {
                    pop();
                }

                push(Mode.ConditionElse);

            } else if (currentMode == Mode.Text && regionMatches("@endif")) {
                extractTextPart(i - 5, Mode.ConditionEnd);
                lastIndex = i + 1;

                pop();

                if (currentMode == Mode.Condition || currentMode == Mode.ConditionElse) {
                    visitor.onConditionEnd(depth);
                    pop();
                }
            } else if (currentMode == Mode.Text && regionMatches("@for") && (nextChar() == '(' || Character.isWhitespace(nextChar()))) {
                extractTextPart(i - 3, Mode.ForLoop);
                lastIndex = i + 1;
                push(Mode.ForLoop);
            } else if (currentMode == Mode.Text && regionMatches("@endfor")) {
                extractTextPart(i - 6, Mode.ForLoopEnd);
                lastIndex = i + 1;

                pop();

                if (currentMode == Mode.ForLoop) {
                    visitor.onForLoopEnd(depth);
                    pop();
                }
            } else if (currentMode == Mode.Text && regionMatches("@template.")) {
                TemplateCallMode mode = new TemplateCallMode();
                extractTextPart(i - 9, mode);
                lastIndex = i + 1;

                push(mode);
                push(Mode.TemplateCallName);
            } else if (currentMode == Mode.Text && (regionMatches("@tag.") || regionMatches("@layout."))) {
                String rootDirectory = "jte-root-directory";

                visitor.onError("@tag and @layout have been replaced with @template since jte 2.\nYour templates must be migrated. You can do this automatically by running the following Java code in your project:\n\n" +
                        "public class Migration {\n" +
                        "    public static void main(String[] args) {\n" +
                        "        gg.jte.migrate.MigrateV1To2.migrateTemplates(java.nio.file.Paths.get(\"" + rootDirectory + "\"));\n" +
                        "    }\n" +
                        "}");
            } else if (currentMode == Mode.TemplateCallName) {
                if (currentChar == '(') {
                    pop();
                    push(Mode.JavaCodeParam);
                    lastIndex = i + 1;
                } else if (currentChar != ' ') {
                    getPreviousMode(TemplateCallMode.class).name.append(currentChar);
                }
            } else if (currentMode == Mode.Text && contentType == ContentType.Html) {
                interceptHtmlTags();
            }

            if (currentChar == '\n') {
                visitor.onLineFinished();
                lastLineIndex = i + 1;
            }
        }

        if (stack.size() > 1) {
            handleUnclosedKeywords();
        }

        if (contentType == ContentType.Html && type == TemplateType.Template && !htmlStack.isEmpty()) {
            visitor.onError("Unclosed tag <" + htmlStack.peek().name + ">. Maybe you want to use gg.jte.Content? More information: https://github.com/casid/jte/releases/tag/3.0.0#user-content-html-tags-must-be-properly-closed");
        }

        if (lastIndex < endIndex) {
            extractTextPart(endIndex, null);
        }

        if (type != TemplateType.Content) {
            completeParamsIfRequired();
            visitor.onComplete();
        }
    }

    @SuppressWarnings("SameParameterValue")
    private int countBefore(char c) {
        int count = 0;
        for (int j = i - 1; j >= 0; --j) {
            if (templateCode.charAt(j) == c) {
                ++count;
            } else {
                break;
            }
        }
        return count;
    }

    /**
     * Finds the end of a character literal, so that the quote in '"' does not start a string and the brace in '}' does not close a block.
     * Any other single quote, for instance in a comment, is left alone.
     */
    private int getCharacterLiteralEndIndex(int index) {
        int j = index + 1;
        if (j >= endIndex || "'\r\n".indexOf(templateCode.charAt(j)) != -1) {
            return index;
        }

        if (templateCode.charAt(j) == '\\') {
            // Skip the escaped character, and the digits of unicode and octal escapes
            j += 2;
            while (j < endIndex && Character.isLetterOrDigit(templateCode.charAt(j))) {
                ++j;
            }
        } else {
            ++j;
        }

        return j < endIndex && templateCode.charAt(j) == '\'' ? j : index;
    }

    private char nextChar() {
        if (i + 1 >= templateCode.length()) {
            return 0;
        }

        return templateCode.charAt(i + 1);
    }

    private boolean regionMatches(String s) {
        return templateCode.regionMatches(i - s.length() + 1, s, 0, s.length());
    }

    private boolean lookAheadRegionMatches( @SuppressWarnings("SameParameterValue") String s) {
        return templateCode.regionMatches(i, s, 0, s.length());
    }

    private void handleUnclosedKeywords() {
        while (currentMode == Mode.Text) {
            pop();
        }

        if (currentMode instanceof JavaCodeMode mode) {
            visitor.onError("Missing closing brace " + mode.getClosingBrace(), mode.getTemplateLine());
        } else if (currentMode == Mode.Condition || currentMode == Mode.ConditionElse) {
            visitor.onError("Missing @endif");
        } else if (currentMode == Mode.ForLoop) {
            visitor.onError("Missing @endfor");
        }
    }

    private int getCurrentTemplateLine() {
        if (visitor instanceof CodeGenerator generator) {
            return generator.getCurrentTemplateLine();
        }

        return 0;
    }

    private boolean isCommentAllowed() {
        return currentMode == Mode.Text;
    }

    private boolean isParamOrImportAllowed() {
        if (paramsComplete) {
            return false;
        }

        int endIndex = templateCode.lastIndexOf('@', this.i);
        for (int j = lastIndex; j < endIndex; j++) {
            char currentChar = templateCode.charAt(j);
            if (!Character.isWhitespace(currentChar)) {
                return false;
            }
        }
        return true;
    }

    private boolean areParamsComplete(int startIndex) {
        if (visitor instanceof TemplateParametersCompleteVisitor) {
            return false;
        }

        try {
            TemplateParser templateParser = new TemplateParser(templateCode, type, new TemplateParametersCompleteVisitor(), config);
            templateParser.setStartIndex(startIndex);
            templateParser.parse();
        } catch (TemplateParametersCompleteVisitor.Result result) {
            return result.complete;
        }

        // The parser stopped at something else, for instance at a < in a script, that it takes for a tag without the text before. No params can follow.
        return true;
    }

    private boolean isContentExpressionAllowed() {
        return currentMode == Mode.Content || currentMode == Mode.JavaCodeParam || currentMode == Mode.Code || currentMode == Mode.CodeStatement || currentMode == Mode.Param;
    }

    private void extractTextPart(int endIndex, Mode mode) {
        if (currentMode != Mode.Text) {
            visitor.onError("Unexpected end of template expression");
        }

        if (trimControlStructures) {
            extractTextPartAndTrimControlStructures(endIndex, mode);
        } else {
            extract(templateCode, lastIndex, endIndex, visitor::onTextPart);
        }
    }

    private void extractTextPartAndTrimControlStructures(int endIndex, Mode mode) {
        completeParamsIfRequired();

        int startIndex = lastIndex;
        if (lastTrimmedIndex != -1) {
            if (lastTrimmedIndex > lastIndex) {
                startIndex = lastTrimmedIndex;
            }
            lastTrimmedIndex = -1;
        }

        if (startIndex < 0) {
            return;
        }
        if (endIndex < startIndex) {
            return;
        }

        if (LineInfo.isSingleControlStructure(templateCode, endIndex, this.endIndex, lastLineIndex, mode)) {
            lastTrimmedIndex = templateCode.indexOf('\n', endIndex) + 1;
            extractTrimmed(startIndex, lastLineIndex);
            previousControlStructureTrimmed = mode;
        } else {
            extractTrimmed(startIndex, endIndex);
            previousControlStructureTrimmed = null;
        }

        if (mode == Mode.Condition || mode == Mode.ForLoop || mode == Mode.Raw) {
            pushIndent(endIndex, mode);
        } else if (mode == Mode.ConditionEnd || mode == Mode.ForLoopEnd || mode == Mode.RawEnd) {
            popIndent();
        }
    }

    private void extractTrimmed(int startIndex, int endIndex) {
        int indentationsToSkip = getIndentationsToSkip();
        visitor.onTextPart(depth, trimIndentations(startIndex, endIndex, indentationsToSkip));
    }

    private String trimIndentations(int startIndex, int endIndex, int indentationsToSkip) {
        StringBuilder resultText = new StringBuilder(endIndex - startIndex);

        int indentation = 0;
        int line = 0;
        boolean writeLine = false;
        boolean firstNonWhitespaceReached = false;
        if (previousControlStructureTrimmed == null) {
            firstNonWhitespaceReached = true;
            writeLine = true;
        }

        for (int j = startIndex; j < endIndex; ++j) {
            char currentChar = templateCode.charAt(j);

            if ((line > 0 || firstNonWhitespaceReached) && (currentChar == '\r' || currentChar == '\n')) {
                resultText.append(currentChar);
            }

            if (currentChar == '\r') {
                continue;
            }

            if (currentChar == '\n') {
                ++line;
                indentation = 0;
                writeLine = false;
                continue;
            }

            if (!firstNonWhitespaceReached && !Character.isWhitespace(currentChar)) {
                firstNonWhitespaceReached = true;
            }

            if (!writeLine && isIndentationCharacter(currentChar) && indentation < indentationsToSkip) {
                ++indentation;
            } else {
                writeLine = true;
            }

            if (writeLine) {
                resultText.append(currentChar);
            }
        }

        return resultText.toString();
    }

    private void pushIndent(int endIndex, Mode mode) {
        int currentLineIndentation = 0;
        for (int j = endIndex - 1; j >= lastIndex; --j) {
            char currentChar = templateCode.charAt(j);
            if (isIndentationCharacter(currentChar)) {
                ++currentLineIndentation;
            } else {
                break;
            }
        }

        int nextLineIndentation = 0;
        int nextIndex = templateCode.indexOf('\n', endIndex);
        if (nextIndex > 0) {
            for (int j = nextIndex + 1; j < this.endIndex; ++j) {
                char currentChar = templateCode.charAt(j);
                if (isIndentationCharacter(currentChar)) {
                    ++nextLineIndentation;
                } else {
                    break;
                }
            }
        }

        int amount = Math.max(nextLineIndentation - currentLineIndentation, 0);

        indentStack.push(new Indent(mode, amount));
    }

    private void popIndent() {
        if (!indentStack.isEmpty()) {
            indentStack.pop();
        }
    }

    private boolean isIndentationCharacter(char c) {
        return c == ' ' || c == '\t';
    }

    private int getIndentationsToSkip() {
        int amount = 0;
        for (Indent indent : indentStack) {
            amount += indent.amount;
        }
        return amount;
    }

    private void extractCodePart() {
        if (contentType == ContentType.Html) {
            extractHtmlCodePart();
        } else {
            extractPlainCodePart();
        }
        lastIndex = i + 1;
    }

    private void extractPlainCodePart() {
        extract(templateCode, lastIndex, i, visitor::onCodePart);
    }

    private void extractHtmlCodePart() {
        if (currentHtmlTag != null) {
            if (currentHtmlTag.attributesProcessed) {
                extract(templateCode, lastIndex, i, (depth, codePart) -> visitor.onHtmlTagBodyCodePart(depth, codePart, currentHtmlTag.name));
                return;
            }

            HtmlAttribute currentAttribute = currentHtmlTag.getCurrentAttribute();
            if (currentAttribute != null && currentAttribute.quoteCount < 2) {
                extract(templateCode, lastIndex, i, (depth, codePart) -> visitor.onHtmlTagAttributeCodePart(depth, codePart, currentHtmlTag.name, currentAttribute.name));
                return;
            }
        }

        extract(templateCode, lastIndex, i, (depth, codePart) -> visitor.onHtmlTagBodyCodePart(depth, codePart, "html"));
    }

    private void extractComment(Mode mode, int startIndex) {
        if (mode == Mode.HtmlComment) {
            int commentEnd = templateCode.indexOf("-->", startIndex);
            if (commentEnd != -1 && commentEnd + 3 <= endIndex) {
                int lineEnd = templateCode.indexOf('\n', commentEnd + 3);
                if (lineEnd == -1 || lineEnd >= endIndex) {
                    lineEnd = endIndex;
                }
                int commentLineEnd = templateCode.indexOf('\n', startIndex);
                if ((commentLineEnd == -1 || commentLineEnd > commentEnd)
                        && templateCode.substring(lastLineIndex, startIndex).isBlank()
                        && templateCode.substring(commentEnd + 3, lineEnd).isBlank()) {
                    htmlCommentLineEnd = lineEnd == endIndex ? lineEnd : lineEnd + 1;
                }
            }
        }
        if (paramsComplete || areParamsComplete(startIndex)) {
            extractTextPart(htmlCommentLineEnd == -1 ? startIndex : lastLineIndex, mode);
        }
        push(mode);
    }

    private boolean isHtmlCommentAllowed() {
        if (contentType != ContentType.Html) {
            return false;
        }

        if (htmlCommentsPreserved) {
            return false;
        }

        if (currentHtmlTag == null) {
            return true;
        }

        return !currentHtmlTag.isScript && !currentHtmlTag.isStyle && !currentHtmlTag.isInAttribute();
    }

    private boolean isCssCommentAllowed() {
        if (contentType != ContentType.Html) {
            return false;
        }

        if (htmlCommentsPreserved) {
            return false;
        }

        if (currentHtmlTag == null) {
            return false;
        }

        return currentHtmlTag.isStyle && !currentHtmlTag.isInStringLiteral() && !currentHtmlTag.isInAttribute();
    }

    private boolean isJsCommentAllowed() {
        if (contentType != ContentType.Html) {
            return false;
        }

        if (htmlCommentsPreserved) {
            return false;
        }

        if (currentHtmlTag == null) {
            return false;
        }

        // An escaped slash belongs to a regular expression like /^https?:\/\//
        return currentHtmlTag.isScript && !currentHtmlTag.isInStringLiteral() && !currentHtmlTag.isInAttribute() && countBefore('\\') % 2 == 0;
    }

    private void interceptHtmlTags() {
        if ( isOpeningHtmlTag() ) {
            String name = parseHtmlTagName(i + 1);
            if (!name.isEmpty()) {
                HtmlTag htmlTag = new HtmlTag(name, isHtmlTagIntercepted(name), i + name.length());
                htmlPolicy.validateHtmlTag(htmlTag);
                pushHtmlTag(htmlTag);
                tagClosed = false;
            }
        } else if (currentHtmlTag != null && i > currentHtmlTag.attributeStartIndex) {
            if (!currentHtmlTag.attributesProcessed && currentHtmlTag.isCurrentAttributeQuote(currentChar)) {
                HtmlAttribute currentAttribute = currentHtmlTag.getCurrentAttribute();
                currentAttribute.quoteCount++;
                if (currentAttribute.quoteCount == 1) {
                    currentAttribute.valueStartIndex = i + 1;
                } else if (currentAttribute.quoteCount == 2) {
                    currentAttribute.value = templateCode.substring(currentAttribute.valueStartIndex, i);

                    if (currentAttribute.isSmartAttribute()) {
                        extractTextPart(currentAttribute.startIndex - 1, Mode.Text);
                        lastIndex = i + 1;

                        visitor.onHtmlAttributeOutput(depth, currentHtmlTag, currentAttribute);

                        outputPrevented = false;
                    }
                }
            } else if (!currentHtmlTag.attributesProcessed && !currentHtmlTag.isInAttributeString() && regionMatches("/>")) {
                if (currentHtmlTag.intercepted) {
                    extractTextPart(i - 1, null);
                    lastIndex = i - 1;
                    visitor.onInterceptHtmlTagOpened(depth, currentHtmlTag);
                }
                currentHtmlTag.attributesProcessed = true;

                popHtmlTag();
            } else if (!currentHtmlTag.attributesProcessed && !currentHtmlTag.isInAttributeString() && currentChar == '>') {
                if (tagClosed) {
                    tagClosed = false;
                } else {
                    if (currentHtmlTag.intercepted) {
                        extractTextPart(i, null);
                        lastIndex = i;
                        visitor.onInterceptHtmlTagOpened(depth, currentHtmlTag);
                    }
                    currentHtmlTag.attributesProcessed = true;

                    if (currentHtmlTag.bodyIgnored) {
                        popHtmlTag();
                    }
                }
            } else if (currentHtmlTag.attributesProcessed && regionMatches("</")) {
                if (matchesClosingTag(currentHtmlTag.name, i + 1)) {
                    if (!currentHtmlTag.bodyIgnored) {
                        if (currentHtmlTag.intercepted) {
                            extractTextPart(i - 1, null);
                            lastIndex = i - 1;
                            visitor.onInterceptHtmlTagClosed(depth, currentHtmlTag);
                        }

                        popHtmlTag();
                    }
                } else if (!currentHtmlTag.innerTagsIgnored) {
                    String tagName = parseHtmlTagName(i + 1);
                    visitor.onError("Unclosed tag <" + currentHtmlTag.name + ">, expected " + "</" + currentHtmlTag.name + ">, got </" + tagName + ">.");
                }
                tagClosed = true;
            } else if (!currentHtmlTag.attributesProcessed && !Character.isWhitespace(currentChar) && currentChar != '/' && currentHtmlTag.isCurrentAttributeComplete()) {
                HtmlAttribute attribute = parseHtmlAttribute();
                if (attribute != null) {
                    htmlPolicy.validateHtmlAttribute(currentHtmlTag, attribute);

                    if (!attribute.hasValue) {
                        if (attribute.name.startsWith("$unsafe{")) {
                            i += "$unsafe".length() - 1;
                            outputPrevented = false;
                            return;
                        }

                        if (attribute.name.startsWith("${")) {
                            outputPrevented = false;
                            return;
                        }
                    }

                    currentHtmlTag.attributes.add(attribute);

                    if (attribute.isSmartAttribute()) {
                        outputPrevented = true;
                    }

                    if (attribute.quotes == 0) {
                        i += attribute.name.length() - 1;
                        outputPrevented = false;
                    }
                } else {
                    outputPrevented = false;
                }
            } else if (currentHtmlTag.attributesProcessed && (currentHtmlTag.isStyle || currentHtmlTag.isScript)) {
                handleStringLiterals('\'');
                handleStringLiterals('"');
                if (currentHtmlTag.isScript) {
                    handleStringLiterals('`');
                }
            }
        }
    }

    private void handleStringLiterals(char quote) {
        if (currentChar == quote && (currentHtmlTag.stringLiteralQuote == 0 || currentHtmlTag.stringLiteralQuote == quote)) {
            if (currentHtmlTag.stringLiteralQuote == 0) {
                currentHtmlTag.stringLiteralQuote = currentChar;
            } else if (countBefore('\\') % 2 == 0) {
                currentHtmlTag.stringLiteralQuote = 0;
            }
        }
    }

    private boolean isOpeningHtmlTag() {
        if (currentChar != '<') {
            return false;
        }

        if (templateCode.startsWith("<%--", i)) {
            return false;
        }

        if (templateCode.startsWith("<!", i)) {
            return false;
        }

        if (currentHtmlTag == null) {
            return true;
        }

        if (currentHtmlTag.innerTagsIgnored) {
            return false;
        }

        return currentHtmlTag.attributesProcessed;
    }

    private void pushHtmlTag(HtmlTag htmlTag) {
        htmlStack.push(htmlTag);
        currentHtmlTag = htmlTag;
    }

    private void popHtmlTag() {
        htmlStack.pop();
        currentHtmlTag = htmlStack.peek();
    }

    private boolean matchesClosingTag(String name, int index) {
        int afterName = index + name.length();
        if (afterName >= endIndex || !templateCode.startsWith(name, index)) {
            return false;
        }
        // HTML only treats ASCII whitespace, '/' and '>' as end-tag name delimiters.
        return switch (templateCode.charAt(afterName)) {
            case ' ', '\t', '\n', '\f', '\r', '/', '>' -> true;
            default -> false;
        };
    }

    private String parseHtmlTagName(int index) {
        if (templateCode.startsWith("!--", index)) {
            return "!--";
        }

        int startIndex = index;
        while (index < endIndex) {
            char c = templateCode.charAt(index);
            if (Character.isWhitespace(c) || c == '/' || c == '>') {
                break;
            }
            ++index;
        }
        return templateCode.substring(startIndex, index);
    }

    private HtmlAttribute parseHtmlAttribute() {
        int nameEndIndex = -1;
        char quotes = 0;
        boolean hasValue = false;
        for (int j = i; j < endIndex; ++j) {
            char c = templateCode.charAt(j);

            if (c == '=') {
                hasValue = true;
                quotes = parseHtmlAttributeQuotes(j + 1);
            }

            if (nameEndIndex == -1) {
                if (c == '=' || c == '/' || c == '>' || Character.isWhitespace(c)) {
                    nameEndIndex = j;
                }
            } else if (!Character.isWhitespace(c)) {
                break;
            }
        }

        if (nameEndIndex == -1) {
            return null;
        }

        return new HtmlAttribute(templateCode.substring(i, nameEndIndex), quotes, i, isHtmlAttributeSingleOutput(nameEndIndex, quotes), hasValue);
    }

    private char parseHtmlAttributeQuotes(int index) {
        while (Character.isWhitespace(templateCode.charAt(index))) {
            ++index;
        }

        return templateCode.charAt(index);
    }

    private boolean isHtmlAttributeSingleOutput(int nameEndIndex, char quotes) {
        int openingQuoteIndex = -1;
        int openingOutputIndex = -1;
        int closingOutputIndex = -1;
        for (int j = nameEndIndex + 1; j < endIndex; ++j) {
            char c = templateCode.charAt(j);

            if (openingQuoteIndex == -1) {
                if (c == quotes) {
                    openingQuoteIndex = j;
                }
            } else if (openingOutputIndex == -1) {
                if (templateCode.startsWith("${", j)) {
                    openingOutputIndex = j;
                } else {
                    return false;
                }
            } else if (closingOutputIndex == -1) {
                if (c == '}') {
                    closingOutputIndex = j;
                } else if (c == '\'') {
                    j = getCharacterLiteralEndIndex(j);
                }
            } else {
                return c == quotes;
            }
        }

        return false;
    }

    private boolean isHtmlTagIntercepted(String name) {
        if (htmlTags != null) {
            for (String htmlTag : htmlTags) {
                if (name.equals(htmlTag)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void push(Mode mode) {
        currentMode = mode;
        stack.push(currentMode);
        if (mode == Mode.Text) {
            ++depth;
        }
    }

    private void pop() {
        Mode previousMode = stack.pop();
        if (previousMode == Mode.Text) {
            --depth;
        }

        currentMode = stack.peek();
    }

    @SuppressWarnings({"SameParameterValue", "unchecked"})
    private <T extends Mode> T getPreviousMode(Class<T> modeClass) {
        for (Mode mode : stack) {
            if (modeClass.isAssignableFrom(mode.getClass())) {
                return (T) mode;
            }
        }
        throw new IllegalStateException("Expected mode of type " + modeClass + " on the stack, but found nothing!");
    }

    private void extract(String templateCode, int startIndex, int endIndex, VisitorCallback callback) {
        completeParamsIfRequired();

        if (startIndex < 0) {
            return;
        }
        if (endIndex < startIndex) {
            return;
        }
        callback.accept(depth, templateCode.substring(startIndex, endIndex));
    }

    private void completeParamsIfRequired() {
        if (!paramsComplete && currentMode != Mode.Param && currentMode != Mode.Import && type != TemplateType.Content) {
            visitor.onParamsComplete();
            paramsComplete = true;
        }
    }

    public interface VisitorCallback {
        void accept(int depth, String content);
    }

    public interface Mode {
        Mode Import = new StatelessMode("Import");
        Mode Param = new StatelessMode("Param");
        Mode Text = new StatelessMode("Text");
        Mode Code = new StatelessMode("Code", true, true, false);
        Mode UnsafeCode = new StatelessMode("UnsafeCode", true, true, false);
        Mode CodeStatement = new StatelessMode("CodeStatement", true, true, false);
        Mode Condition = new StatelessMode("Condition");
        Mode JavaCodeParam = new StatelessMode("JavaCodeParam", true, true, false);
        Mode JavaCodeString = new StatelessMode("JavaCodeString");
        Mode ConditionElse = new StatelessMode("ConditionElse");
        Mode ConditionEnd = new StatelessMode("ConditionEnd");
        Mode ForLoop = new StatelessMode("ForLoop");
        Mode ForLoopEnd = new StatelessMode("ForLoopEnd");
        Mode TemplateCallName = new StatelessMode("TemplateCallName");
        Mode Comment = new StatelessMode("Comment");
        Mode HtmlComment = new StatelessMode("HtmlComment", false, false, true);
        Mode CssComment = new StatelessMode("CssComment", false, false, true);
        Mode JsComment = new StatelessMode("JsComment", false, false, true);
        Mode JsBlockComment = new StatelessMode("JsBlockComment", false, false, true);
        Mode Content = new StatelessMode("Content", false, false, true);
        Mode Raw = new StatelessMode("Raw");
        Mode RawEnd = new StatelessMode("RawEnd");

        boolean isTrackStrings();
        boolean isTrackBraces();
        boolean isComment();
    }

    private static class StatelessMode implements Mode {
        private final String debugName;
        private final boolean trackStrings;
        private final boolean trackBraces;
        private final boolean comment;

        private StatelessMode(String debugName) {
            this(debugName, false, false, false);
        }

        private StatelessMode(String debugName, boolean trackStrings, boolean trackBraces, boolean comment) {
            this.debugName = debugName;
            this.trackStrings = trackStrings;
            this.trackBraces = trackBraces;
            this.comment = comment;
        }

        @Override
        public boolean isTrackStrings() {
            return trackStrings;
        }

        @Override
        public boolean isTrackBraces() {
            return trackBraces;
        }

        @Override
        public boolean isComment() {
            return comment;
        }

        @Override
        public String toString() {
            return getClass().getSimpleName() + "[" + debugName + "]";
        }
    }

    private static class TemplateCallMode implements Mode {
        private static final Pattern NAMED_PARAM = Pattern.compile("\\s*[\\w$]+\\s*=(?!=)");
        final StringBuilder name = new StringBuilder();
        final List<TemplateParam> params = new ArrayList<>();

        void addParam(String param, int templateLine) {
            if (!params.isEmpty() && !NAMED_PARAM.matcher(param).lookingAt()) {
                // A comma between type arguments, like in new HashMap<String, String>(), does not end a named param
                String previous = params.get(params.size() - 1).param();
                if (NAMED_PARAM.matcher(previous).lookingAt() && count(previous, '<') > count(previous, '>')) {
                    params.set(params.size() - 1, new TemplateParam(previous + "," + param, templateLine));
                    return;
                }
            }

            params.add(new TemplateParam(param, templateLine));
        }

        private static long count(String s, char c) {
            return s.chars().filter(x -> x == c).count();
        }

        @Override
        public boolean isTrackStrings() {
            return false;
        }

        @Override
        public boolean isTrackBraces() {
            return false;
        }

        @Override
        public boolean isComment() {
            return false;
        }
    }

    public static record TemplateParam(String param, int lineNumber) {}

    private static class JavaCodeMode implements Mode {

        private final char closingBrace;
        private final int templateLine;

        public JavaCodeMode(char openingBrace, int templateLine) {
            this.closingBrace = openingBrace == '(' ? ')' : '}';
            this.templateLine = templateLine;
        }

        @Override
        public boolean isTrackStrings() {
            return true;
        }

        @Override
        public boolean isTrackBraces() {
            return true;
        }

        @Override
        public boolean isComment() {
            return false;
        }

        public char getClosingBrace() {
            return closingBrace;
        }

        public int getTemplateLine() {
            return templateLine;
        }
    }

    private static class Indent {
        public final Mode mode;
        public final int amount;

        public Indent(Mode mode, int amount) {
            this.mode = mode;
            this.amount = amount;
        }
    }

    public static class HtmlTag implements gg.jte.html.HtmlTag {

        // See https://developer.mozilla.org/en-US/docs/Glossary/Void_element
        private static final Set<String> VOID_HTML_TAGS = Set.of("area", "base", "br", "col", "command", "embed", "hr", "img", "input", "keygen", "link", "meta", "param", "source", "track", "wbr");

        public final String name;
        public final boolean intercepted;
        public final int attributeStartIndex;
        public final boolean bodyIgnored;
        public final boolean innerTagsIgnored;
        public final boolean isScript;
        public final boolean isStyle;
        public final List<HtmlAttribute> attributes = new ArrayList<>();
        public boolean attributesProcessed;
        public char stringLiteralQuote;

        public HtmlTag(String name, boolean intercepted, int attributeStartIndex) {
            this.name = name;
            this.intercepted = intercepted;
            this.attributeStartIndex = attributeStartIndex;
            this.bodyIgnored = VOID_HTML_TAGS.contains(name) || name.startsWith("?");
            this.isScript = "script".equals(name);
            this.isStyle = "style".equals(name);
            this.innerTagsIgnored = isScript || isStyle;
        }

        public HtmlAttribute getCurrentAttribute() {
            if (attributes.isEmpty()) {
                return null;
            }
            return attributes.get(attributes.size() - 1);
        }

        public boolean isCurrentAttributeComplete() {
            HtmlAttribute currentAttribute = getCurrentAttribute();
            if (currentAttribute == null) {
                return true;
            }

            if (currentAttribute.quotes == 0) {
                return true;
            }

            return currentAttribute.quoteCount > 1;
        }

        public boolean isCurrentAttributeQuote(char currentChar) {
            HtmlAttribute currentAttribute = getCurrentAttribute();
            if (currentAttribute == null) {
                return false;
            }

            return currentChar == currentAttribute.quotes;
        }

        public boolean isInAttribute() {
            if (attributesProcessed) {
                return false;
            }

            HtmlAttribute currentAttribute = getCurrentAttribute();
            return currentAttribute != null && currentAttribute.quoteCount < 2;
        }

        public boolean isInAttributeString() {
            if (attributesProcessed) {
                return false;
            }

            HtmlAttribute currentAttribute = getCurrentAttribute();
            return currentAttribute != null && currentAttribute.quoteCount == 1;
        }

        public boolean isInStringLiteral() {
            return stringLiteralQuote != 0;
        }

        @Override
        public String getName() {
            return name;
        }
    }

    public static class HtmlAttribute implements gg.jte.html.HtmlAttribute {
        // See https://meiert.com/en/blog/boolean-attributes-of-html/
        @SuppressWarnings("SpellCheckingInspection")
        private static final Set<String> BOOLEAN_HTML_ATTRIBUTES = Set.of("allowfullscreen", "allowpaymentrequest", "async", "autofocus", "autoplay", "checked", "controls", "default", "defer", "disabled", "formnovalidate", "hidden", "inert", "ismap", "itemscope", "loop", "multiple", "muted", "nomodule", "novalidate", "open", "playsinline", "readonly", "required", "reversed", "selected", "truespeed");

        public final String name;
        public final char quotes;
        public final int startIndex;
        public final boolean containsSingleOutput;
        public final boolean bool;
        public final boolean hasValue;
        public String value;
        public String variableName;

        public int quoteCount;
        public int valueStartIndex;

        private HtmlAttribute(String name, char quotes, int startIndex, boolean containsSingleOutput, boolean hasValue) {
            this.name = name;
            this.quotes = quotes;
            this.startIndex = startIndex;
            this.containsSingleOutput = containsSingleOutput;
            this.bool = BOOLEAN_HTML_ATTRIBUTES.contains(name);
            this.hasValue = hasValue;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public boolean isEmpty() {
            return quotes == 0;
        }

        @Override
        public char getQuotes() {
            return quotes;
        }

        @Override
        public boolean isBoolean() {
            return bool;
        }

        public boolean isSmartAttribute() {
            return containsSingleOutput && !name.contains("${") && !name.contains("$unsafe{");
        }
    }
}
