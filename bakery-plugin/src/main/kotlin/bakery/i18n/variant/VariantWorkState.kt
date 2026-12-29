package bakery.i18n.variant

import java.io.File

/**
 * CHE-BAKERY-EXTRACT US-7b — the per-variant work state of the translation delta.
 *
 * The delta keeps two stores beside a variant tree:
 *
 *  - a **file-level** store (`.bakery-checksums.properties`) whose keys are paths
 *    relative to the bake root (`content/blog/x.adoc=<hash>`), the gate that
 *    decides whether the delta looks at a file at all;
 *  - a **block-level** store (`.bakery-block-checksums/content/<rel>.checksums`)
 *    whose lines are `idx=hash:STATUS`, the gate that decides which blocks are
 *    re-translated (`PENDING`) or preserved (`TRANSLATED`).
 *
 * Reopening a measured defect (a refusal, a broken diagram, a frozen paragraph)
 * means evicting the article from both stores, or pinning only the offending
 * block so the next delta re-translates exactly it (Ink Economy). That mechanic
 * was duplicated verbatim in four site reopeners; it lives here once.
 *
 * Pure domain over the filesystem: the caller supplies the variant directory and
 * the reference-relative path, so the plugin learns nothing about a site's
 * layout (the site keeps `I18nLayout`).
 */
public object VariantWorkState {
    public const val FILE_STORE: String = ".bakery-checksums.properties"
    public const val BLOCK_STORE_DIR: String = ".bakery-block-checksums"

    private const val BLOCK_CONTENT_DIR = "content"
    private const val CONTENT_PREFIX = "content/"
    private const val CHECKSUMS_SUFFIX = ".checksums"

    /**
     * Never-deployed reference subtrees (`draft`, `.well-known`), mirrored from
     * the translation pipeline. A consumer may pass its own list.
     */
    public val DEFAULT_EXCLUDE_PREFIXES: List<String> = listOf("draft", ".well-known")

    public fun fileStore(variantDir: File): File = variantDir.resolve(FILE_STORE)

    public fun blockStore(
        variantDir: File,
        relativePath: String,
    ): File =
        variantDir
            .resolve(BLOCK_STORE_DIR)
            .resolve(BLOCK_CONTENT_DIR)
            .resolve("$relativePath$CHECKSUMS_SUFFIX")

    public fun isExcluded(
        relativePath: String,
        prefixes: List<String> = DEFAULT_EXCLUDE_PREFIXES,
    ): Boolean = prefixes.any { relativePath == it || relativePath.startsWith("$it/") }

    /**
     * Evicts [reopened] (reference-relative paths) from the file-level store; the
     * `content/` key prefix is normalised so both conventions are evicted, and the
     * store file is deleted when nothing remains. A missing store is a no-op.
     */
    public fun evictFileEntries(
        variantDir: File,
        reopened: Set<String>,
    ) {
        val store = fileStore(variantDir)
        if (!store.isFile) return

        val kept =
            store
                .readLines()
                .filter { line ->
                    if (line.isBlank()) return@filter false
                    val key = line.substringBefore("=").removePrefix(CONTENT_PREFIX)
                    key !in reopened
                }
        if (kept.isEmpty()) {
            store.delete()
        } else {
            store.writeText(kept.joinToString("\n") + "\n")
        }
    }

    /** Deletes the block-level store of [relativePath] (a whole-article retry). */
    public fun evictBlockStore(
        variantDir: File,
        relativePath: String,
    ) {
        val store = blockStore(variantDir, relativePath)
        if (store.exists()) store.delete()
    }

    /**
     * Pins the `[plantuml]` blocks of [source] to `PENDING` (every other block
     * `TRANSLATED`), so the next delta re-translates the diagrams only.
     */
    public fun pinDiagramBlocks(
        variantDir: File,
        relativePath: String,
        source: String,
    ) {
        writeBlockStore(variantDir, relativePath, BlockStateSynthesizer.synthesize(source))
    }

    /**
     * Pins the [pendingIndices] blocks of [source] to `PENDING` (every other block
     * `TRANSLATED`) — a refusal or any measured defect at block grain.
     */
    public fun pinPending(
        variantDir: File,
        relativePath: String,
        source: String,
        pendingIndices: Set<Int>,
    ) {
        writeBlockStore(variantDir, relativePath, BlockStateSynthesizer.synthesizePausing(source, pendingIndices))
    }

    /**
     * Writes every block of [source] `TRANSLATED` (the documented neutral state):
     * a structurally divergent variant is never armed `PENDING`, it waits for a
     * full re-translation.
     */
    public fun neutralise(
        variantDir: File,
        relativePath: String,
        source: String,
    ) {
        writeBlockStore(variantDir, relativePath, BlockStateSynthesizer.synthesize(source, emptySet()))
    }

    private fun writeBlockStore(
        variantDir: File,
        relativePath: String,
        body: String,
    ) {
        val store = blockStore(variantDir, relativePath)
        store.parentFile.mkdirs()
        store.writeText(body)
    }
}
