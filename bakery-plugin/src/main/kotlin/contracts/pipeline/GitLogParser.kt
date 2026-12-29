package contracts.pipeline

import java.io.File

public interface GitLogParser {
    public fun parse(
        fromTag: String,
        toTag: String,
    ): List<ConventionalCommit>

    public fun detectVersion(projectDir: File): String?

    public fun detectFromTag(
        projectDir: File,
        toTag: String,
    ): String?
}
