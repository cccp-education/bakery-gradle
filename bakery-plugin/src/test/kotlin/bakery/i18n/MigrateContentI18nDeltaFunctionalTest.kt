package bakery.i18n

import contracts.i18n.TranslationRequest
import contracts.i18n.TranslationResult
import contracts.i18n.TranslationService
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MigrateContentI18nDeltaFunctionalTest {
    @TempDir
    lateinit var testDir: File

    private fun createAdocSource(
        dir: File,
        vararg files: Pair<String, String>,
    ) {
        for ((name, content) in files) {
            dir.resolve(name).also {
                it.parentFile.mkdirs()
                it.writeText(content)
            }
        }
    }

    private fun setupTask(
        projectName: String,
        sourceDir: File,
        outputBase: File,
        targetLangs: String = "en",
        dryRun: String = "false",
        reopenDivergent: String = "",
    ): MigrateContentI18nTask {
        val project =
            ProjectBuilder
                .builder()
                .withProjectDir(testDir)
                .withName(projectName)
                .build()
        project.pluginManager.apply("java-base")

        val task = project.tasks.register("migrateContentI18n", MigrateContentI18nTask::class.java).get()
        task.contentI18nSource.set(sourceDir.absolutePath)
        task.contentI18nOutput.set(outputBase.absolutePath)
        task.contentI18nTargetLangs.set(targetLangs)
        task.contentI18nDryRun.set(dryRun)
        task.contentI18nReopenDivergent.set(reopenDivergent)
        return task
    }

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class FreshMigration {
        @Test
        fun `fresh migration translates all articles`() {
            val sourceDir = testDir.resolve("src/content")
            createAdocSource(
                sourceDir,
                "intro.adoc" to "= Intro\n\nBonjour le monde.",
                "blog/post-1.adoc" to "= Post 1\n\nContenu du post.",
            )
            val outputBase = testDir.resolve("build/i18n")

            val task = setupTask("test-fresh", sourceDir, outputBase)
            task.translationService = FakeTranslationService(" [EN]")

            task.executeContentMigration()

            val enDir = outputBase.resolve("en")
            assertTrue(enDir.resolve("intro.adoc").readText().contains("[EN]"))
            assertTrue(enDir.resolve("blog/post-1.adoc").readText().contains("[EN]"))
        }
    }

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class DeltaMigration {
        @Test
        fun `second run with unchanged source translates nothing`() {
            val sourceDir = testDir.resolve("src/content")
            createAdocSource(
                sourceDir,
                "intro.adoc" to "= Intro\n\nBonjour le monde.",
                "blog/post-1.adoc" to "= Post 1\n\nContenu du post.",
            )
            val outputBase = testDir.resolve("build/i18n")

            val task1 = setupTask("test-delta-1", sourceDir, outputBase)
            task1.translationService = FakeTranslationService(" [EN]")
            task1.executeContentMigration()

            val enDir = outputBase.resolve("en")
            val introAfterFirst = enDir.resolve("intro.adoc").readText()
            val postAfterFirst = enDir.resolve("blog/post-1.adoc").readText()
            assertTrue(introAfterFirst.contains("[EN]"))
            assertTrue(postAfterFirst.contains("[EN]"))

            val task2 = setupTask("test-delta-2", sourceDir, outputBase)
            task2.translationService = FakeTranslationService(" [EN]")
            task2.executeContentMigration()

            val introAfterSecond = enDir.resolve("intro.adoc").readText()
            val postAfterSecond = enDir.resolve("blog/post-1.adoc").readText()
            assertEquals(introAfterFirst, introAfterSecond)
            assertEquals(postAfterFirst, postAfterSecond)
        }

        @Test
        fun `second run with one modified article translates only that one`() {
            val sourceDir = testDir.resolve("src/content")
            createAdocSource(
                sourceDir,
                "intro.adoc" to "= Intro\n\nBonjour le monde.",
                "blog/post-1.adoc" to "= Post 1\n\nContenu du post.",
            )
            val outputBase = testDir.resolve("build/i18n")

            val task1 = setupTask("test-delta-mod-1", sourceDir, outputBase)
            task1.translationService = FakeTranslationService(" [EN]")
            task1.executeContentMigration()

            val enDir = outputBase.resolve("en")
            val introAfterFirst = enDir.resolve("intro.adoc").readText()

            sourceDir.resolve("blog/post-1.adoc").writeText("= Post 1\n\nContenu modifié du post.")

            val task2 = setupTask("test-delta-mod-2", sourceDir, outputBase)
            task2.translationService = FakeTranslationService(" [EN]")
            task2.executeContentMigration()

            val introAfterSecond = enDir.resolve("intro.adoc").readText()
            val postAfterSecond = enDir.resolve("blog/post-1.adoc").readText()
            assertEquals(introAfterFirst, introAfterSecond)
            assertTrue(postAfterSecond.contains("[EN]"))
            assertTrue(postAfterSecond.contains("modifié"))
        }

        @Test
        fun `second run with new article translates only the new one`() {
            val sourceDir = testDir.resolve("src/content")
            createAdocSource(
                sourceDir,
                "intro.adoc" to "= Intro\n\nBonjour le monde.",
            )
            val outputBase = testDir.resolve("build/i18n")

            val task1 = setupTask("test-delta-new-1", sourceDir, outputBase)
            task1.translationService = FakeTranslationService(" [EN]")
            task1.executeContentMigration()

            val enDir = outputBase.resolve("en")
            val introAfterFirst = enDir.resolve("intro.adoc").readText()

            sourceDir.resolve("blog/post-2.adoc").also {
                it.parentFile.mkdirs()
                it.writeText("= Post 2\n\nNouvel article.")
            }

            val task2 = setupTask("test-delta-new-2", sourceDir, outputBase)
            task2.translationService = FakeTranslationService(" [EN]")
            task2.executeContentMigration()

            val introAfterSecond = enDir.resolve("intro.adoc").readText()
            val postAfterSecond = enDir.resolve("blog/post-2.adoc").readText()
            assertEquals(introAfterFirst, introAfterSecond)
            assertTrue(postAfterSecond.contains("[EN]"))
        }
    }

    private class FakeTranslationService(
        private val suffix: String,
    ) : TranslationService {
        override fun translate(request: TranslationRequest): TranslationResult {
            val sourceText = request.sourceText
            if (sourceText.isBlank()) return TranslationResult.Success(sourceText)
            return TranslationResult.Success("$sourceText$suffix")
        }
    }

    /**
     * The PlantUML port refuses a label that is still in the source language
     * (PLT-OUT-3 residue gate), so a suffix-only fake is not a translation. This
     * fake actually translates the diagram label; the suffix still proves which
     * model (content or diagram) served the label.
     */
    private class DiagramModelTranslationService(
        private val suffix: String,
    ) : TranslationService {
        override fun translate(request: TranslationRequest): TranslationResult {
            val sourceText = request.sourceText.replace("Base de données", "Database")
            if (sourceText.isBlank()) return TranslationResult.Success(sourceText)
            return TranslationResult.Success("$sourceText$suffix")
        }
    }

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class BlockDeltaMigration {
        @Test
        fun `debug direct DocumentTranslator in bakery classpath`() {
            val fake = FakeTranslationService(" [EN]")
            val translator =
                education.cccp.document.translation
                    .DocumentTranslator(fake)
            val result =
                translator.translate(
                    """= Intro

== Heading One

First paragraph.

== Heading Two

Second paragraph.
""",
                    "fr",
                    "en",
                )
            assertTrue(result.contains("Heading One [EN]"), "Heading One should be translated")
            assertTrue(result.contains("Second paragraph. [EN]"), "Second paragraph should be translated")
        }

        @Test
        fun `debug direct ContentTranslationService in bakery`() {
            val fake = FakeTranslationService(" [EN]")
            val service =
                education.cccp.document.translation
                    .ContentTranslationService(fake)
            val src = testDir.resolve("src.adoc")
            val tgt = testDir.resolve("tgt.adoc")

            src.writeText(
                """= Intro

== Heading One

First paragraph.

== Heading Two

Second paragraph.
""",
            )
            val first = service.translateSingleFileWithBlockDelta(src, tgt, emptyMap(), "fr", "en")

            src.writeText(
                """= Intro

== Heading One

First paragraph modified.

== Heading Two

Second paragraph.
""",
            )
            service.translateSingleFileWithBlockDelta(src, tgt, first, "fr", "en")

            val content = tgt.readText()
            assertTrue(content.contains("First paragraph modified. [EN]"))
            assertTrue(content.contains("Second paragraph. [EN]"))
        }

        @Test
        fun `debug with plantuml adapter and parsed blocks`() {
            val fake = FakeTranslationService(" [EN]")
            val plantUmlPort = plantuml.boundary.PlantumlTranslationPortAdapter(fake, validator = plantuml.boundary.PlantumlSyntaxValidatorAdapter())
            val service =
                education.cccp.document.translation
                    .ContentTranslationService(fake, plantUmlPort = plantUmlPort)
            val src = testDir.resolve("src.adoc")
            val tgt = testDir.resolve("tgt.adoc")

            src.writeText(
                """= Intro

== Heading One

First paragraph.

== Heading Two

Second paragraph.
""",
            )
            val first = service.translateSingleFileWithBlockDelta(src, tgt, emptyMap(), "fr", "en")

            src.writeText(
                """= Intro

== Heading One

First paragraph modified.

== Heading Two

Second paragraph.
""",
            )
            service.translateSingleFileWithBlockDelta(src, tgt, first, "fr", "en")
            assertTrue(tgt.readText().contains("Second paragraph. [EN]"))
        }

        @Test
        fun `debug exact task flow with checksum file roundtrip`() {
            val fake = FakeTranslationService(" [EN]")
            val sourceDir = testDir.resolve("src/content")
            createAdocSource(
                sourceDir,
                "intro.adoc" to """= Intro

== Heading One

First paragraph.

== Heading Two

Second paragraph.
""",
            )
            val outputBase = testDir.resolve("build/i18n")
            val langDir = outputBase.resolve("en")
            val relPath = "intro.adoc"
            val sourceFile = sourceDir.resolve(relPath)
            val targetFile = langDir.resolve(relPath)
            targetFile.parentFile.mkdirs()

            val plantUmlPort = plantuml.boundary.PlantumlTranslationPortAdapter(fake, validator = plantuml.boundary.PlantumlSyntaxValidatorAdapter())
            val contentService =
                education.cccp.document.translation
                    .ContentTranslationService(fake, plantUmlPort = plantUmlPort)

            val first = contentService.translateSingleFileWithBlockDelta(sourceFile, targetFile, emptyMap(), "fr", "en")

            val checksumsFile = langDir.resolve(".bakery-block-checksums").resolve("$relPath.checksums")
            checksumsFile.parentFile.mkdirs()
            checksumsFile.writeText(first.entries.joinToString("\n") { "${it.key}=${it.value.serialize()}" })

            sourceDir.resolve("intro.adoc").writeText(
                """= Intro

== Heading One

First paragraph modified.

== Heading Two

Second paragraph.
""",
            )

            val loaded =
                checksumsFile
                    .readLines()
                    .filter { it.contains("=") }
                    .associate { line ->
                        val (idx, raw) = line.split("=", limit = 2)
                        idx to
                            education.cccp.document.translation.delta.BlockChecksumEntry
                                .parse(raw)
                    }

            contentService.translateSingleFileWithBlockDelta(sourceFile, targetFile, loaded, "fr", "en")

            assertTrue(targetFile.readText().contains("Second paragraph. [EN]"))
        }

        @Test
        fun `fresh block-delta migration translates all blocks`() {
            val sourceDir = testDir.resolve("src/content")
            createAdocSource(
                sourceDir,
                "intro.adoc" to """= Intro

== Heading One

First paragraph.

== Heading Two

Second paragraph.
""",
            )
            val outputBase = testDir.resolve("build/i18n")

            val task = setupTask("test-block-fresh", sourceDir, outputBase)
            task.translationService = FakeTranslationService(" [EN]")
            task.executeContentMigration()

            val enDir = outputBase.resolve("en")
            val content = enDir.resolve("intro.adoc").readText()
            assertTrue(content.contains("[EN]"))
            val blockChecksumsFile = enDir.resolve(".bakery-block-checksums/intro.adoc.checksums")
            assertTrue(blockChecksumsFile.exists(), "block checksums file should exist after fresh run")
            assertTrue(blockChecksumsFile.readText().isNotBlank())
        }

        @Test
        fun `second run with one modified block preserves other blocks`() {
            val sourceDir = testDir.resolve("src/content")
            val outputBase = testDir.resolve("build/i18n")
            outputBase.deleteRecursively()
            createAdocSource(
                sourceDir,
                "intro.adoc" to """= Intro

== Heading One

First paragraph.

== Heading Two

Second paragraph.
""",
            )
            val task1 = setupTask("test-block-partial-1", sourceDir, outputBase)
            task1.translationService = FakeTranslationService(" [EN]")
            task1.executeContentMigration()

            val enDir = outputBase.resolve("en")
            val afterFirst = enDir.resolve("intro.adoc").readText()
            assertTrue(afterFirst.contains("First paragraph. [EN]"))
            assertTrue(afterFirst.contains("Second paragraph. [EN]"))

            sourceDir.resolve("intro.adoc").writeText(
                """= Intro

== Heading One

First paragraph modified.

== Heading Two

Second paragraph.
""",
            )

            val task2 = setupTask("test-block-partial-2", sourceDir, outputBase)
            task2.translationService = FakeTranslationService(" [EN]")
            task2.executeContentMigration()

            val afterSecond = enDir.resolve("intro.adoc").readText()
            assertTrue(afterSecond.contains("First paragraph modified. [EN]"))
            assertTrue(afterSecond.contains("Second paragraph. [EN]"))
        }

        @Test
        fun `idempotence block-delta re-run with unchanged source preserves all blocks`() {
            val sourceDir = testDir.resolve("src/content")
            createAdocSource(
                sourceDir,
                "intro.adoc" to """= Intro

== Heading One

First paragraph.

== Heading Two

Second paragraph.
""",
            )
            val outputBase = testDir.resolve("build/i18n")

            val task1 = setupTask("test-block-idem-1", sourceDir, outputBase)
            task1.translationService = FakeTranslationService(" [EN]")
            task1.executeContentMigration()

            val enDir = outputBase.resolve("en")
            val afterFirst = enDir.resolve("intro.adoc").readText()

            val task2 = setupTask("test-block-idem-2", sourceDir, outputBase)
            task2.translationService = FakeTranslationService(" [EN]")
            task2.executeContentMigration()

            val afterSecond = enDir.resolve("intro.adoc").readText()
            assertEquals(afterFirst, afterSecond)
        }
    }

    /**
     * CHE-DIAGRAM D2 / GBL-010 branche B — the `[plantuml]` leaf can be routed to
     * a dedicated model while the prose keeps the content model. This is the
     * cross-borough capability the cccp.education diagram *correction* re-run needs
     * (prose `nemotron`, diagrams `deepseek`).
     */
    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class DiagramModelRouting {
        private fun plantumlArticle() =
            """= Intro

Bonjour le monde.

[plantuml,stack,svg]
----
@startuml
rectangle "Base de données" as DB
@enduml
----
"""

        @Test
        fun `a dedicated diagram model translates the plantuml labels while the prose keeps the content model`() {
            val sourceDir = testDir.resolve("src/content")
            createAdocSource(sourceDir, "intro.adoc" to plantumlArticle())
            val outputBase = testDir.resolve("build/i18n")

            val task = setupTask("test-diagram-model", sourceDir, outputBase)
            task.translationService = DiagramModelTranslationService(" [P]")
            task.plantumlTranslationService = DiagramModelTranslationService(" [D]")

            task.executeContentMigration()

            val content = outputBase.resolve("en/intro.adoc").readText()
            assertTrue(content.contains("Bonjour le monde. [P]"), "the prose must use the content model: $content")
            assertTrue(content.contains("Database [D]"), "the diagram label must use the diagram model: $content")
            assertFalse(content.contains("Database [P]"), "the diagram label must not use the content model: $content")
        }

        @Test
        fun `without a dedicated diagram model the plantuml labels use the content model`() {
            val sourceDir = testDir.resolve("src/content")
            createAdocSource(sourceDir, "intro.adoc" to plantumlArticle())
            val outputBase = testDir.resolve("build/i18n")

            val task = setupTask("test-diagram-model-default", sourceDir, outputBase)
            task.translationService = DiagramModelTranslationService(" [P]")

            task.executeContentMigration()

            val content = outputBase.resolve("en/intro.adoc").readText()
            assertTrue(content.contains("Database [P]"), "backward compat: the label uses the content model: $content")
        }
    }

    /**
     * DOC-TRANSLATE-RESILIENCE — the cross-borough convergence contract, bakery
     * side: a file whose block checksums hold a `PENDING` block must be
     * re-scheduled even though its source is byte-unchanged.
     *
     * Self-contained: the PENDING entry is seeded directly into the block
     * checksum file (the format document-gradle persists), so the assertion
     * holds regardless of the document-plugin version resolved from Central.
     * Without the bakery fix the file-level delta preserves the byte-unchanged
     * file and the translation service is never called again.
     */
    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class PendingBlockRetryConvergence {
        @Test
        fun `a file with a PENDING block is re-translated even when its source is unchanged`() {
            val sourceDir = testDir.resolve("src/content")
            createAdocSource(
                sourceDir,
                "intro.adoc" to """= Intro

== Heading One

First paragraph.

== Heading Two

Second paragraph.
""",
            )
            val outputBase = testDir.resolve("build/i18n")
            val relPath = "intro.adoc"
            val enDir = outputBase.resolve("en")

            // Run 1 — a normal translation writes the article and its block checksums.
            val first = FakeTranslationService(" [EN]")
            val task1 = setupTask("test-pending-1", sourceDir, outputBase)
            task1.translationService = first
            task1.executeContentMigration()

            val checksumFile = enDir.resolve(".bakery-block-checksums/$relPath.checksums")
            assertTrue(checksumFile.exists(), "block checksums must exist after the first run")

            // Seed a PENDING block, exactly as document-gradle persists a failed
            // LLM block (index 3 = the second paragraph after the heading).
            val seeded =
                checksumFile
                    .readLines()
                    .joinToString("\n") { line ->
                        if (line.startsWith("3=")) "${line.substringBefore(":")}:PENDING" else line
                    }
            checksumFile.writeText(seeded)
            assertTrue(checksumFile.readText().contains("PENDING"))

            // Run 2 — unchanged source, the pool recovered. Without the fix the
            // file is byte-identical and preserved: the service must still be
            // re-entered because a block is PENDING.
            val second = CountingTranslationService(" [EN]")
            val task2 = setupTask("test-pending-2", sourceDir, outputBase)
            task2.translationService = second
            task2.executeContentMigration()

            assertTrue(
                second.calls > 0,
                "a file with a PENDING block must be re-translated, but the service was never called again",
            )
        }

        @Test
        fun `an excluded draft with a PENDING block is never retried`() {
            val sourceDir = testDir.resolve("src/content")
            sourceDir.mkdirs()
            sourceDir.resolve("draft/0001_draft.adoc").also {
                it.parentFile.mkdirs()
                it.writeText("= Draft\n\nBrouillon.")
            }
            val outputBase = testDir.resolve("build/i18n")
            val relPath = "draft/0001_draft.adoc"
            val enDir = outputBase.resolve("en")
            // Legacy corpus: the draft was translated before the exclusion existed,
            // and its block store carries a PENDING block (a past LLM failure).
            enDir.resolve(relPath).also {
                it.parentFile.mkdirs()
                it.writeText("= Draft\n\nDraft.")
            }
            enDir.resolve(".bakery-block-checksums/$relPath.checksums").also {
                it.parentFile.mkdirs()
                it.writeText("0=abc:PENDING")
            }

            val second = CountingTranslationService(" [EN]")
            val task = setupTask("test-pending-draft", sourceDir, outputBase)
            task.contentI18nExcludePaths.set("draft")
            task.translationService = second
            task.executeContentMigration()

            assertEquals(0, second.calls, "an excluded draft must never be retried")
        }
    }

    private class CountingTranslationService(
        private val suffix: String,
    ) : TranslationService {
        var calls = 0
            private set

        override fun translate(request: TranslationRequest): TranslationResult {
            calls++
            val sourceText = request.sourceText
            if (sourceText.isBlank()) return TranslationResult.Success(sourceText)
            return TranslationResult.Success("$sourceText$suffix")
        }
    }

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class ValidationMode {
        @Test
        fun `LENIENT mode generates validation report without failing`() {
            val sourceDir = testDir.resolve("src/content")
            createAdocSource(
                sourceDir,
                "intro.adoc" to """= Intro

== Section

First paragraph.
""",
            )
            val outputBase = testDir.resolve("build/i18n")

            val task = setupTask("test-validation-lenient", sourceDir, outputBase)
            task.contentI18nValidation.set("LENIENT")
            task.translationService = FakeTranslationService(" [EN]")
            task.executeContentMigration()

            val reportFile = outputBase.resolve("validation-report.json")
            assertTrue(reportFile.exists(), "validation-report.json should exist")
            val report = reportFile.readText()
            assertTrue(report.contains("\"table\""))
            assertTrue(report.contains("\"plantUml\""))
        }

        @Test
        fun `OFF mode generates validation report without failing`() {
            val sourceDir = testDir.resolve("src/content")
            createAdocSource(
                sourceDir,
                "intro.adoc" to """= Intro

== Section

First paragraph.
""",
            )
            val outputBase = testDir.resolve("build/i18n")

            val task = setupTask("test-validation-off", sourceDir, outputBase)
            task.contentI18nValidation.set("OFF")
            task.translationService = FakeTranslationService(" [EN]")
            task.executeContentMigration()

            val reportFile = outputBase.resolve("validation-report.json")
            assertTrue(reportFile.exists(), "validation-report.json should exist")
        }

        @Test
        fun `STRICT mode does not fail on valid content`() {
            val sourceDir = testDir.resolve("src/content")
            createAdocSource(
                sourceDir,
                "intro.adoc" to """= Intro

== Section

First paragraph.
""",
            )
            val outputBase = testDir.resolve("build/i18n")

            val task = setupTask("test-validation-strict", sourceDir, outputBase)
            task.contentI18nValidation.set("STRICT")
            task.translationService = FakeTranslationService(" [EN]")
            task.executeContentMigration()

            val reportFile = outputBase.resolve("validation-report.json")
            assertTrue(reportFile.exists(), "validation-report.json should exist")
        }

        @Test
        fun `validation report is valid JSON`() {
            val sourceDir = testDir.resolve("src/content")
            createAdocSource(
                sourceDir,
                "intro.adoc" to """= Intro

== Section

First paragraph.
""",
            )
            val outputBase = testDir.resolve("build/i18n")

            val task = setupTask("test-validation-json", sourceDir, outputBase)
            task.contentI18nValidation.set("LENIENT")
            task.translationService = FakeTranslationService(" [EN]")
            task.executeContentMigration()

            val reportFile = outputBase.resolve("validation-report.json")
            val report = reportFile.readText()
            assertTrue(report.contains("\"table\""))
            assertTrue(report.contains("\"plantUml\""))
            assertTrue(report.contains("["))
            assertTrue(report.contains("]"))
        }

        @Test
        fun `validation report is empty when no invalid blocks`() {
            val sourceDir = testDir.resolve("src/content")
            createAdocSource(
                sourceDir,
                "intro.adoc" to """= Intro

== Section

First paragraph.
""",
            )
            val outputBase = testDir.resolve("build/i18n")

            val task = setupTask("test-validation-empty", sourceDir, outputBase)
            task.contentI18nValidation.set("LENIENT")
            task.translationService = FakeTranslationService(" [EN]")
            task.executeContentMigration()

            val reportFile = outputBase.resolve("validation-report.json")
            val report = reportFile.readText()
            assertFalse(report.contains("\"INVALID\""))
        }

        @Test
        fun `DSL validation STRICT propagates to task`() {
            val sourceDir = testDir.resolve("src/content")
            createAdocSource(
                sourceDir,
                "intro.adoc" to """= Intro

== Section

First paragraph.
""",
            )
            val outputBase = testDir.resolve("build/i18n")

            val project =
                ProjectBuilder
                    .builder()
                    .withProjectDir(testDir)
                    .withName("test-dsl-validation")
                    .build()
            project.pluginManager.apply("java-base")

            val task = project.tasks.register("migrateContentI18n", MigrateContentI18nTask::class.java).get()
            task.contentI18nSource.set(sourceDir.absolutePath)
            task.contentI18nOutput.set(outputBase.absolutePath)
            task.contentI18nTargetLangs.set("en")
            task.contentI18nDryRun.set("false")
            task.dslIntention =
                ContentMigrationIntention(
                    sourceDir = sourceDir.absolutePath,
                    outputDir = outputBase.absolutePath,
                    validation = "STRICT",
                )
            task.translationService = FakeTranslationService(" [EN]")
            task.executeContentMigration()

            val reportFile = outputBase.resolve("validation-report.json")
            assertTrue(reportFile.exists())
        }
    }

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class DivergentRebuild {
        private val source = "= Intro\n\nFirst paragraph.\n\nSecond paragraph.\n"

        private fun firstMigration(
            sourceDir: File,
            outputBase: File,
        ): File {
            createAdocSource(sourceDir, "intro.adoc" to source)
            val first = setupTask("test-divergent-first", sourceDir, outputBase)
            first.translationService = FakeTranslationService(" [EN]")
            first.executeContentMigration()
            return outputBase.resolve("en/intro.adoc")
        }

        @Test
        fun `a divergent variant is preserved when the rebuild is not enabled`() {
            val sourceDir = testDir.resolve("src/content")
            val outputBase = testDir.resolve("build/i18n")
            val variant = firstMigration(sourceDir, outputBase)

            variant.writeText("= Intro\n\nFirst paragraph.\n")

            val second = setupTask("test-divergent-default", sourceDir, outputBase)
            second.translationService = FakeTranslationService(" [EN]")
            second.executeContentMigration()

            assertEquals("= Intro\n\nFirst paragraph.\n", variant.readText())
            assertFalse(outputBase.resolve("divergent-rebuild.adoc").exists())
        }

        @Test
        fun `a divergent variant is rebuilt when the rebuild is enabled`() {
            val sourceDir = testDir.resolve("src/content")
            val outputBase = testDir.resolve("build/i18n")
            val variant = firstMigration(sourceDir, outputBase)

            variant.writeText("= Intro\n\nFirst paragraph.\n")

            val rebuild = setupTask("test-divergent-rebuild", sourceDir, outputBase, reopenDivergent = "true")
            rebuild.translationService = FakeTranslationService(" [EN]")
            rebuild.executeContentMigration()

            val rebuilt = variant.readText()
            assertTrue(rebuilt.contains("[EN]"))
            assertTrue(rebuilt.contains("Second paragraph"))
            val plan = outputBase.resolve("divergent-rebuild.adoc").readText()
            assertTrue(plan.contains("| en | intro.adoc"))
        }
    }
}
