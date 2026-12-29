package contracts.pipeline

import java.io.File

public interface ReleaseNotesGenerator {
    public val parser: GitLogParser
    public val renderer: ReleaseNotesRenderer

    public fun generate(config: ReleaseNotesConfig): File
}
