package gg.jte.html.policy;

import gg.jte.html.HtmlAttribute;
import gg.jte.html.HtmlPolicy;
import gg.jte.html.HtmlTag;

public class PreventContentInScriptTags implements HtmlPolicy {
    @Override
    public boolean allowsContent(String tagName) {
        return !"script".equalsIgnoreCase(tagName);
    }

    @Override
    public void validateHtmlTag(HtmlTag htmlTag) {
        // Unused
    }

    @Override
    public void validateHtmlAttribute(HtmlTag htmlTag, HtmlAttribute htmlAttribute) {
        // Unused
    }
}
