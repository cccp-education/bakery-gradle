package bakery.verify

import bakery.BakeryConstants
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * SS-7-5 — `verifyBakedDiagrams`: fails when a baked variant page still shows a
 * raw `@startuml` (a `[plantuml]` block degraded to a listing, P0.3).
 *
 * Data-driven: bake root, reference content tree, language list and an optional
 * baseline file of known degradations. Only a **new** degradation fails (the
 * baseline documents the known debt). A missing bake/reference tree is a no-op.
 */
@DisableCachingByDefault(because = "Verification gate over an external bake tree")
public abstract class VerifyBakedDiagramsTask : DefaultTask() {
    @get:Internal
    public abstract val bakeRoot: DirectoryProperty

    @get:Internal
    public abstract val referenceContent: DirectoryProperty

    /** Languages to check; empty = every language directory present in the bake. */
    @get:Input
    public abstract val languages: ListProperty<String>

    /** Optional baseline of known degraded `lang/path.html` (one per line). */
    @get:Internal
    public abstract val baselineFile: RegularFileProperty

    init {
        group = BakeryConstants.VALIDATE_GROUP
        description = "Fails when a baked variant page still shows a raw @startuml (degraded diagram)."
    }

    @TaskAction
    public fun verify() {
        val bake = bakeRoot.orNull?.asFile
        val reference = referenceContent.orNull?.asFile
        if (bake == null || !bake.isDirectory || reference == null || !reference.isDirectory) {
            logger.lifecycle("[verifyBakedDiagrams] no bake/reference directory — skipped")
            return
        }
        val baked = bakedLanguages(bake).filter { bake.resolve(it).isDirectory }
        val findings =
            baked.flatMap { language -> BakedDiagramOutput.degradedPages(bake, language, reference).map { "$language/$it" } }

        val baselineText =
            baselineFile.orNull
                ?.asFile
                ?.takeIf { it.isFile }
                ?.readText()
                .orEmpty()
        val baseline = BakedDiagramBaseline.entries(baselineText)
        val fresh = BakedDiagramBaseline.newFindings(findings, baseline)
        val known = findings.size - fresh.size

        if (fresh.isEmpty()) {
            logger.lifecycle(
                "[verifyBakedDiagrams] OK — ${baked.size} baked variant(s), no new raw @startuml " +
                    "($known known degradation(s) baselined)",
            )
            return
        }
        fresh.forEach { logger.error("[verifyBakedDiagrams] DEGRADED {}", it) }
        throw GradleException("[verifyBakedDiagrams] ${fresh.size} new baked page(s) with a raw diagram marker")
    }

    private fun bakedLanguages(bake: java.io.File): List<String> =
        languages.orNull?.takeIf { it.isNotEmpty() }
            ?: bake
                .listFiles { file -> file.isDirectory }
                ?.map { it.name }
                ?.sorted()
                .orEmpty()
}
