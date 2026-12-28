package bakery.scenarios

import bakery.i18n.DivergentArticlePlanner
import contracts.i18n.TranslationRequest
import contracts.i18n.TranslationResult
import contracts.i18n.TranslationService
import education.cccp.document.translation.AsciiDocParser
import education.cccp.document.translation.ContentTranslationService
import education.cccp.document.translation.JbakeNativeRenderer
import education.cccp.document.translation.delta.ArticleModification
import education.cccp.document.translation.delta.ContentChecksum
import education.cccp.document.translation.delta.I18nDelta
import education.cccp.document.translation.delta.I18nDeltaApplier
import io.cucumber.java.en.And
import io.cucumber.java.en.Given
import io.cucumber.java.en.Then
import io.cucumber.java.en.When
import org.assertj.core.api.Assertions.assertThat
import plantuml.boundary.PlantumlSyntaxValidatorAdapter
import plantuml.boundary.PlantumlTranslationPortAdapter
import java.io.File
import java.nio.file.Files

class I18nDeltaWireSteps {
    private lateinit var fixtureDir: File
    private lateinit var sourceDir: File
    private lateinit var outputDir: File
    private lateinit var fakeTranslator: TranslationService
    private var lastTranslatedCount: Int = -1
    private var lastPreservedCount: Int = -1
    private var reopenDivergent: Boolean = false
    private var divergentPlan: List<String> = emptyList()

    @Given("a cheroliv-com-i18n-deploy fixture with 4 French articles for delta wire")
    fun setupFixture() {
        val resourceUrl =
            this::class.java.classLoader.getResource("fixtures/cheroliv-com-i18n-deploy")
                ?: throw IllegalStateException("fixture cheroliv-com-i18n-deploy not found on classpath")
        val sourceFixture = File(resourceUrl.toURI())
        fixtureDir = Files.createTempDirectory("i18n-delta-wire-").toFile()
        sourceFixture.copyRecursively(fixtureDir, overwrite = true)
        sourceDir = fixtureDir.resolve("content")
        outputDir = fixtureDir.resolve("build/i18n")

        fakeTranslator =
            object : TranslationService {
                override fun translate(request: TranslationRequest): TranslationResult {
                    val target = request.targetLanguage
                    val sourceText = request.sourceText
                    if (sourceText.isBlank()) return TranslationResult.Success(sourceText)
                    // Suffix, never a `[lang]` prefix: a paragraph line starting with
                    // `[` is parsed as an AsciiDoc block attribute, which would make
                    // every first-pass variant structurally divergent (measured).
                    return TranslationResult.Success("$sourceText [$target]")
                }
            }
    }

    @Given("the delta-wire task has already migrated content from fr to {string}")
    fun alreadyMigrated(targetLang: String) {
        executeMigration(targetLang)
    }

    @Given("the source article {string} is modified")
    fun modifySourceArticle(articleName: String) {
        val article = sourceDir.resolve("blog/$articleName")
        assertThat(article).exists()
        article.writeText(article.readText() + "\n\nModified content for delta test.")
    }

    @Given("the variant article {string} has a divergent block structure for language {string}")
    fun divergeVariant(
        articleName: String,
        lang: String,
    ) {
        val variant = outputDir.resolve(lang).resolve("blog/$articleName")
        assertThat(variant).exists()
        variant.writeText("= Divergent\n\nOnly one paragraph.\n")
    }

    @Given("the delta-wire task runs with divergent rebuild enabled")
    fun enableDivergentRebuild() {
        reopenDivergent = true
    }

    @Then("the divergent rebuild plan should list {int} article for language {string}")
    fun assertDivergentPlan(
        expected: Int,
        lang: String,
    ) {
        assertThat(divergentPlan)
            .describedAs("Expected $expected divergent article(s) for $lang")
            .hasSize(expected)
    }

    @When("the delta-wire task migrates content from fr to {string} for the first time")
    fun migrateFirstTime(targetLang: String) {
        executeMigration(targetLang)
    }

    @When("the delta-wire task migrates content from fr to {string} again")
    fun migrateAgain(targetLang: String) {
        executeMigration(targetLang)
    }

    @Then("the delta-wire task should report {string} files translated for language {string}")
    fun assertTranslatedCount(
        expected: String,
        lang: String,
    ) {
        assertThat(lastTranslatedCount)
            .describedAs("Expected $expected files translated for $lang")
            .isEqualTo(expected.toInt())
    }

    @And("the delta-wire task should report {string} files preserved for language {string}")
    fun assertPreservedCount(
        expected: String,
        lang: String,
    ) {
        assertThat(lastPreservedCount)
            .describedAs("Expected $expected files preserved for $lang")
            .isEqualTo(expected.toInt())
    }

    private fun executeMigration(targetLang: String) {
        val langDir = outputDir.resolve(targetLang)
        val currentChecksums = ContentChecksum.computeChecksums(sourceDir)
        val storedChecksums = loadStoredChecksums(langDir)
        val delta = computeDelta(storedChecksums, currentChecksums)

        val existingTargetFiles =
            if (langDir.exists()) {
                langDir
                    .walkTopDown()
                    .filter { it.isFile && it.extension == "adoc" }
                    .map { it.relativeTo(langDir).path }
                    .toSet()
            } else {
                emptySet()
            }

        val applier = I18nDeltaApplier(delta, existingTargetFiles)
        val result = applier.apply()

        val divergent =
            if (reopenDivergent) {
                DivergentArticlePlanner
                    .divergent(
                        sourceDir = sourceDir,
                        variantDir = langDir,
                        existingTargetFiles = existingTargetFiles,
                    ).also { DivergentArticlePlanner.resetStores(langDir.resolve(".bakery-block-checksums"), it) }
            } else {
                emptyList()
            }
        divergentPlan = divergent

        val filesToTranslate = (result.toTranslate.paths + divergent).distinct()
        lastTranslatedCount = filesToTranslate.size
        lastPreservedCount = (result.toPreserve.paths - filesToTranslate.toSet()).size

        for (relPath in filesToTranslate) {
            val sourceFile = sourceDir.resolve(relPath)
            val targetFile = langDir.resolve(relPath)
            targetFile.parentFile.mkdirs()
            sourceFile.copyTo(targetFile, overwrite = true)
        }

        if (filesToTranslate.isNotEmpty()) {
            val fileList = filesToTranslate.map { langDir.resolve(it) }
            val plantUmlPort = PlantumlTranslationPortAdapter(fakeTranslator, validator = PlantumlSyntaxValidatorAdapter())
            val contentService =
                ContentTranslationService(
                    fakeTranslator,
                    parser = AsciiDocParser(),
                    renderer = JbakeNativeRenderer(),
                    jbakeRenderer = JbakeNativeRenderer(),
                    plantUmlPort = plantUmlPort,
                )
            contentService.translateFiles(
                files = fileList,
                langDir = langDir,
                sourceLanguage = "fr",
                targetLanguage = targetLang,
            )
        }

        storeChecksums(langDir, currentChecksums)
    }

    private fun loadStoredChecksums(langDir: File): Map<String, String> {
        val checksumFile = langDir.resolve(".bakery-checksums.properties")
        if (!checksumFile.exists()) return emptyMap()
        return checksumFile
            .readLines()
            .filter { it.contains("=") }
            .associate { line ->
                val (path, hash) = line.split("=", limit = 2)
                path to hash
            }
    }

    private fun storeChecksums(
        langDir: File,
        checksums: Map<String, String>,
    ) {
        val checksumFile = langDir.resolve(".bakery-checksums.properties")
        checksumFile.parentFile.mkdirs()
        checksumFile.writeText(
            checksums.entries.joinToString("\n") { "${it.key}=${it.value}" },
        )
    }

    private fun computeDelta(
        beforeChecksums: Map<String, String>,
        afterChecksums: Map<String, String>,
    ): I18nDelta {
        val modified = mutableListOf<ArticleModification>()
        for ((path, afterHash) in afterChecksums) {
            val beforeHash = beforeChecksums[path]
            if (beforeHash == null || beforeHash != afterHash) {
                modified.add(ArticleModification(path, beforeHash, afterHash, 0))
            }
        }
        return I18nDelta(modified, emptyList(), afterChecksums)
    }
}
