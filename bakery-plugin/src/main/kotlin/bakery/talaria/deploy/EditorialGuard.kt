package bakery.talaria.deploy

import java.io.File

data class MissingEditorialSection(
    val page: String,
    val section: String,
    val key: String,
)

data class EditorialReport(
    val missing: List<MissingEditorialSection>,
) {
    val isSuccess: Boolean get() = missing.isEmpty()
}

/**
 * Guards the editorial substance of the talaria vitrine pages.
 *
 * talaria.school is a *training seller* whose storefront must say what it sells,
 * to whom, and on what terms. A page reduced to a bare hero (the S-031 state)
 * reads like a placeholder and undermines the credibility of the paid offer.
 *
 * This guard locks the editorial sections of the three vitrine pages
 * (`index`, `about`, `catalogue`): each required section must be present both
 * as a `data-i18n` key in the template *source* and in the reference
 * dictionary — so the copy cannot silently disappear from either side.
 */
class EditorialGuard(
    private val sections: Map<String, List<String>> = DEFAULT_SECTIONS,
) {
    fun vitrinePages(): List<String> = sections.keys.sorted()

    fun requiredKeys(page: String): List<String> = sections[page].orEmpty()

    fun verify(
        templatesDir: File,
        dictionary: File,
    ): EditorialReport {
        if (!templatesDir.exists() || !templatesDir.isDirectory) {
            return EditorialReport(
                listOf(MissingEditorialSection(MISSING_DIRECTORY, "", MISSING_DIRECTORY)),
            )
        }
        val defined = referenceKeys(dictionary)
        val missing =
            vitrinePages().flatMap { page ->
                val source = File(templatesDir, page).takeIf { it.isFile }?.readText().orEmpty()
                requiredKeys(page)
                    .filterNot { key -> source.contains(key) && key in defined }
                    .map { key -> MissingEditorialSection(page, sectionOf(key), key) }
            }
        return EditorialReport(missing)
    }

    private fun referenceKeys(dictionary: File): Set<String> {
        if (!dictionary.isFile) return emptySet()
        val source = dictionary.readText()
        return REFERENCE_LANGUAGES
            .flatMap { language -> languageKeys(source, language) }
            .toSet()
    }

    private fun languageKeys(
        source: String,
        language: String,
    ): List<String> {
        val start = Regex("""(?m)^\s{4}$language:\s*\{""").find(source)?.range?.last ?: return emptyList()
        val end = matchingBrace(source, start) ?: return emptyList()
        val body = source.substring(start + 1, end)
        return KEY_PATTERN.findAll(body).map { it.groupValues[1] }.toList()
    }

    private fun matchingBrace(
        source: String,
        openBrace: Int,
    ): Int? {
        var depth = 0
        for (i in openBrace until source.length) {
            when (source[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return null
    }

    private fun sectionOf(key: String): String = key.split('.').getOrElse(1) { key }

    companion object {
        const val MISSING_DIRECTORY = "<templates-directory-missing>"

        private val REFERENCE_LANGUAGES = listOf("fr", "en")

        private val KEY_PATTERN = Regex("""^\s*"([a-zA-Z][a-zA-Z0-9._-]*)":""", RegexOption.MULTILINE)

        /**
         * Vitrine pages → editorial sections required on each. The section name is
         * derived from the second segment of the key (`index.promise.title` → `promise`).
         */
        private val DEFAULT_SECTIONS: Map<String, List<String>> =
            linkedMapOf(
                "index.thyme" to
                    listOf(
                        "index.promise.title",
                        "index.promise.lead",
                        "index.audience.title",
                        "index.audience.lead",
                        "index.outcomes.title",
                        "index.outcomes.lead",
                    ),
                "about.thyme" to
                    listOf(
                        "about.mission.title",
                        "about.mission.lead",
                        "about.positioning.title",
                        "about.positioning.lead",
                        "about.legal.title",
                        "about.legal.lead",
                    ),
                "catalogue.thyme" to
                    listOf(
                        "formations.financing.title",
                        "formations.financing.lead",
                        "formations.path.title",
                        "formations.path.lead",
                    ),
            )
    }
}
