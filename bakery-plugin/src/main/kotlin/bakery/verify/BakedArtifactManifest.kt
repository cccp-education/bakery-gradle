package bakery.verify

import java.io.File

/**
 * SS-8c / T-DATA-ONLY — the **baked artifact manifest**: the exact pages and
 * assets a site must produce.
 *
 * The site owns the list (its pages and shipped files); bakery owns the check.
 * A missing directory reports every expected file, so a broken bake is never
 * mistaken for a clean one.
 */
public data class BakedArtifactManifest(
    val pages: List<String>,
    val assets: List<String> = emptyList(),
) {
    val expectedFiles: List<String> get() = pages + assets

    /** The expected files absent from [outputDir]; the whole list when it is absent. */
    public fun missing(outputDir: File): List<String> {
        if (!outputDir.isDirectory) return expectedFiles
        return expectedFiles.filterNot { File(outputDir, it).isFile }
    }
}
