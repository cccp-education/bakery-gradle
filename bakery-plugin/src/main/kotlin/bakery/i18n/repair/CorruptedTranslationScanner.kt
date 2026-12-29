package bakery.i18n.repair

import bakery.i18n.variant.VariantLayout
import java.io.File

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — scans a variant for corrupted translations.
 *
 * Shared by the purge task and [CorruptedTranslationPurger] so both agree on the
 * corrupted set (single rule, single implementation).
 *
 * The scan covers the **templates** as well as the articles: the same
 * reference-leak that hit the corpus (`### Gradle-Integration` pasted after a
 * menu label, `(No output)` sentinels in `menu.thyme`/`feed.thyme`) was written
 * there too, and the template planner preserves any copy that differs from the
 * reference — so the corruption is frozen exactly like the article blocks.
 *
 * I/O is limited to reading the corpus; no Gradle, no LLM.
 */
public class CorruptedTranslationScanner(
    private val layout: VariantLayout,
) {
    /** Corrupted article paths of [language], relative to the variant content, sorted. */
    public fun scan(language: String): List<String> {
        val contentDir: File = layout.content(language)
        if (!contentDir.isDirectory) return emptyList()

        return CorruptedTranslationDetector.corruptedPaths(
            readTexts(layout.referenceContent, "adoc"),
            readTexts(contentDir, "adoc"),
        )
    }

    /** Corrupted template paths of [language], relative to the variant templates, sorted. */
    public fun scanTemplates(language: String): List<String> {
        val templatesDir: File = layout.templates(language)
        if (!templatesDir.isDirectory) return emptyList()

        return CorruptedTranslationDetector.corruptedPaths(
            readTexts(layout.referenceTemplates, "thyme"),
            readTexts(templatesDir, "thyme"),
        )
    }

    private fun readTexts(
        root: File,
        extension: String,
    ): Map<String, String> {
        if (!root.isDirectory) return emptyMap()
        return root
            .walkTopDown()
            .filter { it.isFile && it.extension == extension }
            .associate { it.relativeTo(root).path to it.readText() }
    }
}
