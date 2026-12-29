package bakery.tree

import java.io.File

/**
 * GBL-010 G-1 — the **template branch** of the translation tree.
 *
 * *"Gérer la traduction des sites comme un arbre … une branche pour le template
 * jbake, l'autre pour la data."* bakery owns the template branch: for every
 * reference template × language it must expose whether the variant template is
 * **missing**, **untranslated** (byte-identical to the reference — the copy-FR
 * trap S-043/S-044) or **translated**.
 *
 * [bakery.i18n.variant.VariantDeployability] only knows the *missing* half; the
 * unified tree (GBL-010 G-4) needs the full per-node status. This audit supplies
 * it, generically, for any site layout the caller hands in.
 *
 * The audit walks the reference tree **recursively** and reports each template by
 * its path relative to `templates/` (e.g. `blog/post.thyme`), so the production
 * `translateTemplates` task and the unified tree can share the same node identity.
 *
 * Pure domain: reads the filesystem, no Gradle, no LLM, no network.
 */
public enum class TemplateTranslationStatus {
    MISSING,
    UNTRANSLATED,
    TRANSLATED,
}

public data class TemplateNode(
    val language: String,
    val template: String,
    val status: TemplateTranslationStatus,
)

public data class TemplateTree(
    val referenceLanguage: String,
    val nodes: List<TemplateNode>,
) {
    val unconverged: List<TemplateNode> get() = nodes.filter { it.status != TemplateTranslationStatus.TRANSLATED }

    val isConverged: Boolean get() = unconverged.isEmpty()

    public fun forLanguage(language: String): List<TemplateNode> = nodes.filter { it.language == language }

    public fun count(status: TemplateTranslationStatus): Int = nodes.count { it.status == status }

    /** Deterministic AsciiDoc rendering (ink economy: no timestamp). */
    public fun render(): String =
        buildString {
            appendLine("= Template tree — templates branch")
            appendLine()
            appendLine(
                "templates: ${nodes.size} · translated: ${count(TemplateTranslationStatus.TRANSLATED)} · " +
                    "untranslated: ${count(TemplateTranslationStatus.UNTRANSLATED)} · " +
                    "missing: ${count(TemplateTranslationStatus.MISSING)}",
            )
            appendLine()
            // GBL-010 G-1b — expose every node, not only the unconverged ones:
            // the unified tree (G-4) needs the green leaves too, and a converged
            // report must still name them.
            nodes.forEach { node ->
                appendLine("* ${node.language}/${node.template} — ${node.status.name}")
            }
        }
}

public object TemplateTreeAudit {
    /** File extensions JBake renders as templates (mirrors VariantDeployability). */
    private val TEMPLATE_EXTENSIONS = setOf("thyme", "ftl", "html")

    public fun of(
        referenceTemplates: File,
        variantTemplates: Map<String, File>,
        referenceLanguage: String = "fr",
    ): TemplateTree {
        val references =
            referenceTemplates
                .walkTopDown()
                .filter { it.isFile && it.extension.lowercase() in TEMPLATE_EXTENSIONS }
                .sortedBy { it.relativeTo(referenceTemplates).path }
                .toList()

        val nodes =
            variantTemplates.entries
                .sortedBy { it.key }
                .flatMap { (language, variantDir) ->
                    references.map { reference ->
                        val relativePath = reference.relativeTo(referenceTemplates).path
                        val variant = variantDir.resolve(relativePath)
                        TemplateNode(language, relativePath, statusOf(reference, variant))
                    }
                }

        return TemplateTree(referenceLanguage, nodes)
    }

    private fun statusOf(
        reference: File,
        variant: File,
    ): TemplateTranslationStatus =
        when {
            !variant.isFile -> TemplateTranslationStatus.MISSING
            variant.readText() == reference.readText() -> TemplateTranslationStatus.UNTRANSLATED
            else -> TemplateTranslationStatus.TRANSLATED
        }
}
