package bakery.i18n.repair

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — deterministic repair of the variant head
 * chrome.
 *
 * `translateTemplates` localises the visible `<title>` body but not the Thymeleaf
 * expression fallbacks, the JSON-LD `name`/`jobTitle`/`inLanguage` block, the
 * default `pageDesc`, the article-breadcrumb home label or a residual
 * parenthetical in the hero `alt`. Measured on a real site: the homepage title,
 * the meta description and the structured data stayed in the reference language
 * in all 21 variants.
 *
 * These are **interface** strings, not prose: the native title already exists in
 * the same template (the `<title>` body), so it is the source of truth for the
 * brand and the job title. The description, home label and hero card title come
 * from the caller (frozen interface catalogs). No LLM call, no translation
 * logic.
 *
 * The reference markers are **site data** ([HeaderChromeMarkers]), never a rule
 * of the engine: `policy in data`.
 *
 * Pure function: text in, text out. No I/O, no Gradle, no LLM.
 */
public class HeaderChromeRepair(
    private val markers: HeaderChromeMarkers,
) {
    private val brandPrefix = Regex("""^${Regex.escape(markers.brand)}\s*[-–—]\s*""")
    private val frenchParenthetical =
        Regex(
            """\s*\([^)]*(?:${markers.frenchHints.joinToString("|") { Regex.escape(it) }})[^)]*\)""",
            RegexOption.IGNORE_CASE,
        )
    private val frenchHeroAlt =
        Regex(
            """alt="[^"]*(?:${markers.frenchHints.joinToString("|") { Regex.escape(it) }})[^"]*"""",
        )
    private val frenchInLanguage = "\"inLanguage\": \"${markers.frenchLanguageCode}\""
    private val frenchBreadcrumb = "\"name\": \"${markers.frenchHomeLabel}\""

    public fun repair(
        template: String,
        language: String,
        description: String,
        homeLabel: String,
        heroCardTitle: String,
    ): HeaderChromeRepairResult {
        if (template.isBlank()) return HeaderChromeRepairResult(template, emptyList())

        var output = template
        val changed = mutableListOf<String>()

        val titleBody =
            TITLE_BODY
                .find(template)
                ?.groupValues
                ?.get(2)
                ?.trim()
        val brandTitle = titleBody?.let(::cleanBrandTitle)?.takeIf { it.isNotBlank() }
        if (brandTitle != null) {
            if (titleBody != brandTitle) {
                output = TITLE_BODY.replace(output) { match -> match.groupValues[1] + brandTitle + match.groupValues[3] }
                changed += "title"
            }
            val jobTitle = stripBrandPrefix(brandTitle)
            if (markers.frenchBrand in output) {
                output = output.replace(markers.frenchBrand, brandTitle)
                changed += "brand"
            }
            if (markers.frenchJobTitle in output) {
                output = output.replace(markers.frenchJobTitle, jobTitle)
                changed += "jobTitle"
            }
        }

        if (markers.frenchDescription in output) {
            output = output.replace(markers.frenchDescription, description)
            changed += "description"
        }
        if (frenchInLanguage in output) {
            output = output.replace(frenchInLanguage, "\"inLanguage\": \"$language\"")
            changed += "inLanguage"
        }
        if (frenchBreadcrumb in output) {
            output = output.replace(frenchBreadcrumb, "\"name\": \"$homeLabel\"")
            changed += "breadcrumb"
        }
        if (frenchHeroAlt.containsMatchIn(output)) {
            output = output.replace(frenchHeroAlt, "alt=\"$heroCardTitle\"")
            changed += "heroAlt"
        }
        if (frenchParenthetical.containsMatchIn(output)) {
            output = frenchParenthetical.replace(output, "")
            changed += "frenchParenthetical"
        }

        return HeaderChromeRepairResult(output, changed.distinct())
    }

    private fun cleanBrandTitle(title: String): String = frenchParenthetical.replace(title, "").trim()

    private fun stripBrandPrefix(brandTitle: String): String = brandPrefix.replace(brandTitle, "").trim()

    private companion object {
        val TITLE_BODY = Regex("""(<title[^>]*>)(.*?)(</title>)""", RegexOption.DOT_MATCHES_ALL)
    }
}

/**
 * The reference-language markers a site's head chrome carries — site data, not an
 * engine rule. [brand] is the brand prefix stripped from the localized title;
 * [frenchHints] are the unmistakable reference-language words used to spot a
 * residual parenthetical or a hero `alt`.
 */
public data class HeaderChromeMarkers(
    val brand: String,
    val frenchBrand: String,
    val frenchJobTitle: String,
    val frenchDescription: String,
    val frenchHomeLabel: String,
    val frenchLanguageCode: String,
    val frenchHints: List<String>,
)

/**
 * The outcome of one head-chrome repair: the rewritten template and the slots
 * that actually changed. An empty [changedSlots] is the idempotent no-op.
 */
public data class HeaderChromeRepairResult(
    val output: String,
    val changedSlots: List<String>,
)
