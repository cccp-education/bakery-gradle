package bakery.langswitch

/**
 * CHE-BAKERY-EXTRACT US-5 — one entry of a language switcher menu.
 *
 * Pure value object: a two-letter code, the language's own name (a speaker must
 * recognise their language written in their own script, never as a raw code),
 * its flag glyph, and the *native* accessible label of the switcher button
 * (`aria-label`). The label is part of the value object because the renderer
 * injects it into every variant: hardcoding an English label there shipped an
 * English `aria-label` inside a `lang="zh"` page (WCAG 3.1.1) and could never be
 * repaired by the translation delta. No Gradle, no network.
 */
public data class LangSwitchOption(
    val code: String,
    val nativeName: String,
    val flag: String,
    val switcherLabel: String = "Select language",
) {
    init {
        require(code.length == 2 && code.all { it in 'a'..'z' }) {
            "code must be a two-letter lowercase ISO code, was '$code'"
        }
        require(nativeName.isNotBlank()) { "nativeName must not be blank for '$code'" }
        require(flag.isNotBlank()) { "flag must not be blank for '$code'" }
        require(switcherLabel.isNotBlank()) { "switcherLabel must not be blank for '$code'" }
    }
}
