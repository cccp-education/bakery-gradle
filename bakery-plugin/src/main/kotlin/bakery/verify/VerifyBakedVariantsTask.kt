package bakery.verify

import bakery.BakeryConstants
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * SS-7-5 — `verifyBakedVariants`: fails when a baked variant is missing a page or
 * an article HTML (the deployment must not publish a broken language).
 *
 * Data-driven: the bake root, the reference content tree and the language list are
 * supplied by the caller (the runner, per site). A missing bake or reference tree
 * is a strict no-op (the task runs after a bake), so registering it
 * unconditionally is safe.
 */
@DisableCachingByDefault(because = "Verification gate over an external bake tree")
public abstract class VerifyBakedVariantsTask : DefaultTask() {
    @get:Internal
    public abstract val bakeRoot: DirectoryProperty

    @get:Internal
    public abstract val referenceContent: DirectoryProperty

    /** Languages to check; empty = every language directory present in the bake. */
    @get:Input
    public abstract val languages: ListProperty<String>

    init {
        group = BakeryConstants.VALIDATE_GROUP
        description = "Fails when a baked variant is missing a page or an article HTML."
    }

    @TaskAction
    public fun verify() {
        val bake = bakeRoot.orNull?.asFile
        val reference = referenceContent.orNull?.asFile
        if (bake == null || !bake.isDirectory || reference == null || !reference.isDirectory) {
            logger.lifecycle("[verifyBakedVariants] no bake/reference directory — skipped")
            return
        }
        val expected = BakedVariantOutput.expectedPages(reference)
        val baked = bakedLanguages(bake).filter { bake.resolve(it).isDirectory }
        val findings =
            baked.flatMap { language -> BakedVariantOutput.missing(bake, language, expected).map { "$language/$it" } }

        if (findings.isEmpty()) {
            logger.lifecycle("[verifyBakedVariants] OK — ${baked.size} baked variant(s), ${expected.size} expected page(s)")
            return
        }
        findings.forEach { logger.error("[verifyBakedVariants] MISSING {}", it) }
        throw GradleException("[verifyBakedVariants] ${findings.size} missing baked page(s)")
    }

    private fun bakedLanguages(bake: java.io.File): List<String> =
        languages.orNull?.takeIf { it.isNotEmpty() }
            ?: bake
                .listFiles { file -> file.isDirectory }
                ?.map { it.name }
                ?.sorted()
                .orEmpty()
}
