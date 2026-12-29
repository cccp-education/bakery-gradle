package bakery.i18n.client

/**
 * CHE-SITE-MODELS US-9e — one language whose nested catalogue block diverges from
 * the reference shape (`missing-catalogue-language`, a missing training, a
 * missing scalar field, a list of the wrong size, a module without `title`/`desc`).
 */
public data class MissingCatalogEntry(
    val language: String,
    val issue: String,
)

/**
 * CHE-SITE-MODELS US-9e — the shape guard of a **nested** client catalogue.
 *
 * A client site can ship two dictionaries: the flat chrome dictionary (covered by
 * [I18nCoverageAudit]) and a nested content catalogue (`TALARIA.I18N.CATALOG`)
 * whose per-language block mirrors a tree of records. The flat key parser cannot
 * see the nested block, so a language present in the chrome dictionary could be
 * **absent** from the catalogue and silently fall back to English.
 *
 * The shape rules are site data: the catalogue marker, the list fields
 * (`objectives`, `modules`) and the module fields (`title`, `desc`) are passed in.
 * The reference language's block defines the required shape.
 *
 * Pure function: source text in, violations out. No I/O, no Gradle, no LLM.
 */
public object CatalogShapeAudit {
    public const val MISSING_CATALOGUE: String = "<catalogue-block-missing>"
    public const val MISSING_REFERENCE: String = "<reference-language-missing>"
    public const val MISSING_LANGUAGE: String = "missing-catalogue-language"
    public const val MISSING_TRAINING: String = "missing-training"

    public fun audit(
        source: String,
        supportedLanguages: List<String>,
        referenceLanguage: String,
        marker: Regex,
        listFields: List<String>,
        moduleFields: List<String>,
    ): List<MissingCatalogEntry> {
        val catalogue = extractCatalogue(source, marker)
        if (catalogue.isBlank()) {
            return listOf(MissingCatalogEntry(referenceLanguage, MISSING_CATALOGUE))
        }
        val reference =
            languageBody(catalogue, referenceLanguage)
                ?: return listOf(MissingCatalogEntry(referenceLanguage, MISSING_REFERENCE))

        return supportedLanguages
            .filter { it != referenceLanguage }
            .flatMap { language ->
                val body =
                    languageBody(catalogue, language)
                        ?: return@flatMap listOf(MissingCatalogEntry(language, MISSING_LANGUAGE))
                shapeViolations(reference, body, language, listFields, moduleFields)
            }
    }

    private fun shapeViolations(
        reference: String,
        body: String,
        language: String,
        listFields: List<String>,
        moduleFields: List<String>,
    ): List<MissingCatalogEntry> {
        val referenceTrainings = trainings(reference)
        val bodyTrainings = trainings(body)
        val violations = mutableListOf<MissingCatalogEntry>()

        referenceTrainings.forEach { (training, refBlock) ->
            val translated = bodyTrainings[training]
            if (translated == null) {
                violations += MissingCatalogEntry(language, "$training: $MISSING_TRAINING")
                return@forEach
            }
            scalarNames(refBlock)
                .filterNot { it in scalarNames(translated) }
                .forEach { violations += MissingCatalogEntry(language, "$training.$it") }

            listFields.forEach { field ->
                val expected = listSize(refBlock, field)
                val actual = listSize(translated, field)
                if (expected != actual) {
                    violations += MissingCatalogEntry(language, "$training.$field($actual/$expected)")
                }
            }

            if (!translated.containsModuleFields(moduleFields)) {
                violations +=
                    MissingCatalogEntry(language, "$training.modules[].${moduleFields.joinToString("/")}")
            }
        }
        return violations
    }

    /** Maps each 6-space indented record block (`key: { ... }`) to its body. */
    private fun trainings(body: String): Map<String, String> =
        TRAINING_BLOCK.findAll(body).associate { match ->
            match.groupValues[1] to bodyFromBrace(body, match.range.last)
        }

    /** Scalar field names of a record block (`title:`/`tagline:`/…). */
    private fun scalarNames(body: String): Set<String> = SCALAR_KEY.findAll(body).map { it.groupValues[1] }.toSet()

    private fun String.containsModuleFields(moduleFields: List<String>): Boolean =
        moduleFields.all { field -> Regex("""(?m)\b$field:\s*""").containsMatchIn(this) }

    /** Counts the items of a top-level list field (`objectives`/`modules`). */
    private fun listSize(
        body: String,
        field: String,
    ): Int {
        val marker = Regex("""(?m)^\s*$field:\s*\[""").find(body) ?: return 0
        val openBracket = body.indexOf('[', marker.range.last)
        if (openBracket < 0) return 0
        val closeBracket = matching(body, openBracket, '[', ']') ?: return 0
        val list = body.substring(openBracket + 1, closeBracket)
        return list.lines().count { line ->
            line.trimStart().let { it.startsWith("\"") || it.startsWith("{") }
        }
    }

    private fun extractCatalogue(
        source: String,
        marker: Regex,
    ): String {
        val match = marker.find(source) ?: return ""
        return bodyFromBrace(source, match.range.last)
    }

    private fun languageBody(
        catalogue: String,
        language: String,
    ): String? {
        val match = Regex("""(?m)^\s{4}$language:\s*\{""").find(catalogue) ?: return null
        return bodyFromBrace(catalogue, match.range.last)
    }

    /** Returns the body delimited by the `{` at [openBrace] and its match. */
    private fun bodyFromBrace(
        source: String,
        openBrace: Int,
    ): String {
        val close = matching(source, openBrace, '{', '}') ?: return ""
        return source.substring(openBrace + 1, close)
    }

    private fun matching(
        source: String,
        open: Int,
        left: Char,
        right: Char,
    ): Int? {
        var depth = 0
        for (i in open until source.length) {
            when (source[i]) {
                left -> depth++
                right -> {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return null
    }

    private val TRAINING_BLOCK = Regex("""(?m)^\s{6}([a-z][a-z0-9_-]*):\s*\{""")

    private val SCALAR_KEY = Regex("""(?m)^\s*([a-z][a-zA-Z0-9]*):\s*"(?:[^"\\]|\\.)*"""")
}
