package gg.jte.html;

public interface HtmlPolicy {
    void validateHtmlTag(HtmlTag htmlTag) throws HtmlPolicyException;
    void validateHtmlAttribute(HtmlTag htmlTag, HtmlAttribute htmlAttribute) throws HtmlPolicyException;

    /**
     * Whether expressions in this tag's body may output {@link gg.jte.Content}.
     * Returning false restricts expressions to scalar values at template compilation.
     */
    default boolean allowsContent(String tagName) {
        return true;
    }
}
