package bakery.site.golden

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * CHE-SITE-DATA-ONLY SS-7-2 — captures the structural manifest of a baked site
 * (relative path → digest) as a deterministic, diffable golden file.
 */
@DisableCachingByDefault(because = "Reads a baked tree and writes a structural manifest")
public abstract class CaptureBakedStructureTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val bakeDir: DirectoryProperty

    @get:OutputFile
    public abstract val outputFile: RegularFileProperty

    @TaskAction
    public fun capture() {
        val manifest = BakedStructure.manifest(bakeDir.get().asFile)
        val output = outputFile.get().asFile
        output.parentFile.mkdirs()
        output.writeText(BakedStructure.render(manifest))
        logger.lifecycle("[$name] ${manifest.size} page(s) fingerprinted → ${output.absolutePath}")
    }
}

/**
 * CHE-SITE-DATA-ONLY SS-7-2 — the parity gate: compares the current baked site to
 * the golden manifest (roles/slots, never prose). A missing, added or structurally
 * drifted page fails the build.
 */
@DisableCachingByDefault(because = "Reads two baked trees and reports structural drift")
public abstract class CompareBakedSiteTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val goldenFile: RegularFileProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val bakeDir: DirectoryProperty

    @TaskAction
    public fun compare() {
        val golden = BakedStructure.parse(goldenFile.get().asFile.readText())
        val current = BakedStructure.manifest(bakeDir.get().asFile)
        val findings = BakedStructure.compare(golden, current)
        if (findings.isNotEmpty()) {
            throw GradleException(
                "Baked structure drifted from the golden (${findings.size} finding(s)):\n" +
                    findings.joinToString("\n") { "  - ${it.defect}: ${it.path}" },
            )
        }
        logger.lifecycle("[$name] structure identical to the golden: ${current.size} page(s)")
    }
}
