package contracts.pipeline

import java.io.File

public interface ReleaseNotesRenderer {
    public val format: String

    public fun render(
        commits: List<ConventionalCommit>,
        config: ReleaseNotesConfig,
    ): String

    public fun renderToFile(
        commits: List<ConventionalCommit>,
        config: ReleaseNotesConfig,
        outputFile: File,
    ): File
}
