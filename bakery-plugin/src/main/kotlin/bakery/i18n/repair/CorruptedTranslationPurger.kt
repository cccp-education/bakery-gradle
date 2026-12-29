package bakery.i18n.repair

import bakery.i18n.variant.VariantLayout

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — purges the frozen work state of corrupted
 * articles.
 *
 * A corrupted translation is marked `TRANSLATED` by the block checksums, and the
 * delta only re-translates a block whose source hash changed *or* whose target is
 * missing — so a corrupted article would be preserved forever. Removing its
 * block-checksum file makes the next delta see the block as PENDING again, while
 * the healthy articles keep their work state (Ink Economy Law).
 *
 * The template corruption is repaired differently: there is no block checksum,
 * the planner preserves any target copy that differs from the reference, so the
 * target is **rebuilt from the reference** (missing or byte-identical to the
 * reference makes the planner schedule it again). The corrupt text is replaced,
 * never lost — the reference is intact.
 *
 * Domain with narrow I/O: reads the corpus, deletes the corruption work state.
 * No Gradle, no LLM.
 */
public class CorruptedTranslationPurger(
    private val layout: VariantLayout,
) {
    private val scanner = CorruptedTranslationScanner(layout)

    /**
     * Removes the block checksums of every corrupted article of [language] and
     * returns the corrupted relative paths, sorted.
     */
    public fun purgeCorrupted(language: String): List<String> {
        val corrupted = scanner.scan(language)
        if (corrupted.isEmpty()) return emptyList()

        val checksumRoot = layout.blockChecksums(language).resolve("content")
        corrupted.forEach { rel ->
            checksumRoot.resolve("$rel.checksums").delete()
        }
        return corrupted
    }

    /**
     * Removes the frozen work state that keeps a corrupted **template** from being
     * re-translated, by rebuilding the target from its reference.
     */
    public fun purgeCorruptedTemplates(language: String): List<String> {
        val corrupted = scanner.scanTemplates(language)
        if (corrupted.isEmpty()) return emptyList()

        val referenceRoot = layout.referenceTemplates
        val targetRoot = layout.templates(language)
        corrupted.forEach { rel ->
            val target = targetRoot.resolve(rel)
            if (target.exists()) {
                target.delete()
                referenceRoot.resolve(rel).copyTo(target, overwrite = true)
            }
        }
        return corrupted
    }
}
