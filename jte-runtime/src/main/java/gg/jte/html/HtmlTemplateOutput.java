package gg.jte.html;

import gg.jte.TemplateOutput;

@SuppressWarnings("unused") // By generated template code
public interface HtmlTemplateOutput extends TemplateOutput {

    void setContext(String tagName, String attributeName);

    // Expressions restricted by the HTML policy must resolve to a scalar overload at compile time.
    // Omit Content, which can write arbitrary markup directly to the output.
    default void writeScalarValue(String value) {
        writeUserContent(value);
    }

    default void writeScalarValue(Enum<?> value) {
        writeUserContent(value);
    }

    default void writeScalarValue(boolean value) {
        writeUserContent(value);
    }

    default void writeScalarValue(byte value) {
        writeUserContent(value);
    }

    default void writeScalarValue(short value) {
        writeUserContent(value);
    }

    default void writeScalarValue(int value) {
        writeUserContent(value);
    }

    default void writeScalarValue(long value) {
        writeUserContent(value);
    }

    default void writeScalarValue(float value) {
        writeUserContent(value);
    }

    default void writeScalarValue(double value) {
        writeUserContent(value);
    }

    default void writeScalarValue(char value) {
        writeUserContent(value);
    }

    default void writeScalarValue(Boolean value) {
        writeUserContent(value);
    }

    default void writeScalarValue(Number value) {
        writeUserContent(value);
    }

    default void writeScalarValue(Character value) {
        writeUserContent(value);
    }
}
