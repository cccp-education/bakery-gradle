package bakery.i18n.deploy

import bakery.i18n.variant.VariantLayout

/**
 * CHE-DEPLOY-MINCE (US-2) — the page-structure half of the deployment contract: a
 * variant page/article must keep a non-blank AsciiDoc title (JBake silently drops
 * an empty `= ` page), the blog index must declare its `:jbake-type:`, and every
 * page must declare its own `<html lang>` (WCAG 3.1.1).
 *
 * Ported verbatim from the cheroliv.com deployment contract (S-123).
 */
public object PageStructureAudit {
    /** An empty AsciiDoc title line (`= `); JBake silently drops such a page. */
    private val EMPTY_TITLE = Regex("^=[\\t ]*$")

    private val HTML_LANG = Regex("""<html\b[^>]*?\blang\s*=\s*"([^"]*)"""")

    public fun page(
        language: String,
        layout: VariantLayout,
        policy: DeploymentPolicy,
    ): List<DeploymentFinding> {
        val content = layout.content(language)
        if (!content.isDirectory) return emptyList()
        return content
            .walkTopDown()
            .filter { it.isFile && it.extension == "adoc" }
            .filterNot { isExcluded(it.relativeTo(content).path, policy.excludePrefixes) }
            .mapNotNull { file ->
                val relative = file.relativeTo(content).path
                val text = file.readText()
                val firstLine =
                    text
                        .lineSequence()
                        .firstOrNull()
                        ?.trimEnd()
                        .orEmpty()
                when {
                    EMPTY_TITLE.matches(firstLine) ->
                        DeploymentFinding(DeploymentDefect.VARIANT_EMPTY_TITLE, "$language/$relative")
                    relative == policy.blogIndexPath && !text.contains(policy.pageTypeAttribute) ->
                        DeploymentFinding(DeploymentDefect.VARIANT_MISSING_PAGE_TYPE, "$language/$relative")
                    else -> null
                }
            }.sortedBy { it.detail }
            .toList()
    }

    public fun htmlLang(
        language: String,
        layout: VariantLayout,
    ): List<DeploymentFinding> {
        val header = layout.variant(language).resolve("templates/header.thyme")
        if (!header.exists()) return emptyList()
        val declared = HTML_LANG.find(header.readText())?.groupValues?.get(1) ?: return emptyList()
        if (declared == language) return emptyList()
        return listOf(DeploymentFinding(DeploymentDefect.WRONG_HTML_LANG, "$language/templates/header.thyme → $declared"))
    }

    private fun isExcluded(
        relativePath: String,
        prefixes: List<String>,
    ): Boolean = prefixes.any { relativePath == it || relativePath.startsWith("$it/") }
}
