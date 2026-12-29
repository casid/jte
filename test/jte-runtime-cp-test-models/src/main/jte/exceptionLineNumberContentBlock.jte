@import test.Model

@param Model model

@template.layout(content = @`
    ${model.getThatThrows()}
`)
