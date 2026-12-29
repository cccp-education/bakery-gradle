package bakery.i18n.deploy

import bakery.i18n.audit.ArticleProseExtractor
import bakery.i18n.audit.LanguageCoverageAuditor
import bakery.i18n.variant.VariantLayout

/**
 * CHE-DEPLOY-MINCE (US-4) — the article half of the deployment contract: a variant
 * article byte-identical to its French source, a variant that dropped a reference
 * article, and a variant article still carrying a French paragraph verbatim.
 *
 * Missing-article detection delegates to the N2 [LanguageCoverageAuditor]. Ported
 * verbatim from the cheroliv.com deployment contract (S-123).
 */
public object ArticleCopyAudit {
    private const val BLOG_DIR = "blog"

    /** A violation detail is a signal, not a payload: one paragraph, truncated. */
    private const val MAX_DETAIL_LENGTH = 120

    /** The translation floor: an article byte-identical to its French source. */
    public fun byteIdentical(
        layout: VariantLayout,
        policy: DeploymentPolicy,
    ): List<DeploymentFinding> {
        val referenceBlog = layout.referenceContent.resolve(BLOG_DIR)
        if (!referenceBlog.exists()) return emptyList()

        return policy.targetLanguages.flatMap { language ->
            val variantBlog = layout.blog(language)
            if (!variantBlog.exists()) return@flatMap emptyList()

            referenceBlog
                .walkTopDown()
                .filter { it.isFile && it.extension == "adoc" }
                .mapNotNull { reference ->
                    val relative = reference.relativeTo(referenceBlog)
                    val variant = variantBlog.resolve(relative)
                    if (!variant.exists() || variant.readText() != reference.readText()) {
                        null
                    } else {
                        DeploymentFinding(DeploymentDefect.UNTRANSLATED_ARTICLE, "$language/${relative.path}")
                    }
                }.toList()
        }
    }

    /** Completeness: every reference article exists in the variant (delegates to the N2 auditor). */
    public fun missing(
        language: String,
        layout: VariantLayout,
        policy: DeploymentPolicy,
    ): List<DeploymentFinding> {
        val coverage =
            LanguageCoverageAuditor
                .audit(layout, listOf(language), policy.referenceLanguage)
                .firstOrNull() ?: return emptyList()
        return coverage.missing.map { DeploymentFinding(DeploymentDefect.MISSING_ARTICLE, "$language/$it") }
    }

    /** A variant article still carrying a French paragraph verbatim (prose-aware). */
    public fun text(
        language: String,
        layout: VariantLayout,
    ): List<DeploymentFinding> {
        val referenceBlog = layout.referenceContent.resolve(BLOG_DIR)
        if (!referenceBlog.exists()) return emptyList()
        val variantBlog = layout.blog(language)
        if (!variantBlog.exists()) return emptyList()

        return referenceBlog
            .walkTopDown()
            .filter { it.isFile && it.extension == "adoc" }
            .flatMap { reference ->
                val relative = reference.relativeTo(referenceBlog)
                val variant = variantBlog.resolve(relative)
                if (!variant.exists()) return@flatMap emptyList()

                val referenceParagraphs = ArticleProseExtractor.extract(reference.readText())
                if (referenceParagraphs.isEmpty()) return@flatMap emptyList()

                ArticleProseExtractor
                    .carriedParagraphs(reference.readText(), variant.readText())
                    .map { paragraph ->
                        DeploymentFinding(
                            DeploymentDefect.UNTRANSLATED_ARTICLE_TEXT,
                            "$language/${relative.path} → ${paragraph.take(MAX_DETAIL_LENGTH)}",
                        )
                    }
            }.toList()
    }
}
