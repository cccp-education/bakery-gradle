package bakery.i18n.audit

import bakery.i18n.variant.VariantLayout

/**
 * CHE-SITE-MODELS US-9d-2 — the article coverage of one language variant.
 *
 * `total` is the number of reference articles, `present` the number mirrored by
 * the variant, `missing` the exact tree-relative paths the variant does not
 * ship. `ratio` is the fraction of the reference the variant carries (1.0 when
 * complete).
 */
public data class LanguageCoverage(
    val language: String,
    val total: Int,
    val present: Int,
    val missing: List<String>,
) {
    init {
        require(language.length == 2) { "language must be a two-letter code, was '$language'" }
        require(total >= 0) { "total must not be negative" }
        require(present in 0..total) { "present must be within 0..total" }
    }

    val isComplete: Boolean get() = missing.isEmpty()

    val ratio: Double get() = if (total == 0) 1.0 else present.toDouble() / total
}

/**
 * CHE-SITE-MODELS US-9d-2 — measures how much of the reference article set each
 * language variant actually mirrors.
 *
 * The deployment contract guards *convergence* (a present article must be
 * translated) but never *completeness*: a variant can silently drop whole
 * articles and still pass every rule. Coverage is per language by design, so a
 * 404 or a missing article points at the exact language and path. The documented
 * backlog (which gap is tolerated) stays site data.
 *
 * Pure domain: the reference set is walked once, then each variant is diffed
 * against it. No Gradle, no LLM, no network.
 */
public object LanguageCoverageAuditor {
    public fun audit(
        layout: VariantLayout,
        supportedLanguages: List<String>,
        referenceLanguage: String,
    ): List<LanguageCoverage> {
        val referenceBlog = layout.referenceContent.resolve(BLOG_DIR)
        if (!referenceBlog.isDirectory) return emptyList()

        val referenceArticles =
            referenceBlog
                .walkTopDown()
                .filter { it.isFile && it.extension == "adoc" }
                .map { it.relativeTo(referenceBlog).path }
                .sorted()
                .toList()

        return supportedLanguages
            .filter { it != referenceLanguage }
            .map { language -> measure(language, referenceArticles, layout.blog(language)) }
    }

    private fun measure(
        language: String,
        referenceArticles: List<String>,
        variantBlog: java.io.File,
    ): LanguageCoverage {
        val missing = referenceArticles.filterNot { variantBlog.resolve(it).isFile }
        return LanguageCoverage(
            language = language,
            total = referenceArticles.size,
            present = referenceArticles.size - missing.size,
            missing = missing,
        )
    }

    private const val BLOG_DIR = "blog"
}
