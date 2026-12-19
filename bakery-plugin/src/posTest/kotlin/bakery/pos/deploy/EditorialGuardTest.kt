package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class EditorialGuardTest {
    @Test
    fun `guard declares the vitrine pages and their required sections`() {
        val guard = EditorialGuard()

        assertThat(guard.vitrinePages())
            .containsExactlyInAnyOrder("index.thyme", "about.thyme", "catalogue.thyme")

        assertThat(guard.requiredKeys("index.thyme"))
            .contains("index.promise.title", "index.audience.title", "index.outcomes.title")
    }

    @Test
    fun `verify passes when every vitrine page carries its sections in the dictionary`() {
        val guard = EditorialGuard()
        val (templates, dictionary) = sourceWithAllSections(guard)

        val result = guard.verify(templates, dictionary)

        assertThat(result.isSuccess).isTrue
        assertThat(result.missing).isEmpty()
    }

    @Test
    fun `verify reports a vitrine page missing an editorial key in its template`() {
        val guard = EditorialGuard()
        val (templates, dictionary) =
            sourceWithAllSections(
                guard,
                overrides = mapOf("index.thyme" to "<section><h2>Rien</h2></section>"),
            )

        val result = guard.verify(templates, dictionary)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing.map { it.page }).containsOnly("index.thyme")
        assertThat(result.missing.map { it.key }).contains("index.promise.title")
    }

    @Test
    fun `verify reports an editorial key absent from the reference dictionary`() {
        val guard = EditorialGuard()
        val (templates, dictionary) =
            sourceWithAllSections(
                guard,
                dictionaryWithout = setOf("index.promise.title"),
            )

        val result = guard.verify(templates, dictionary)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing)
            .contains(MissingEditorialSection("index.thyme", "promise", "index.promise.title"))
    }

    @Test
    fun `verify reports the missing templates directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-templates-${System.nanoTime()}")

        val result = EditorialGuard().verify(missing, File(missing, "i18n.js"))

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing)
            .containsExactly(MissingEditorialSection(EditorialGuard.MISSING_DIRECTORY, "", EditorialGuard.MISSING_DIRECTORY))
    }

    @Test
    @Tag("site")
    fun `verify passes on the real talaria vitrine templates`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result =
            EditorialGuard().verify(
                projectDir.resolve("jbake/templates"),
                projectDir.resolve("jbake/assets/js/i18n.js"),
            )

        assertThat(result.isSuccess)
            .withFailMessage("Missing editorial sections: ${result.missing}")
            .isTrue
    }

    private fun sourceWithAllSections(
        guard: EditorialGuard,
        overrides: Map<String, String> = emptyMap(),
        dictionaryWithout: Set<String> = emptySet(),
    ): Pair<File, File> {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-editorial-test-${System.nanoTime()}")
        val templates = File(dir, "templates").apply { mkdirs() }
        val allKeys = mutableListOf<String>()
        guard.vitrinePages().forEach { page ->
            allKeys += guard.requiredKeys(page)
            val content =
                overrides[page] ?: guard
                    .requiredKeys(page)
                    .joinToString("\n") { "<p data-i18n=\"$it\">x</p>" }
            File(templates, page).writeText(content)
        }
        val dictionaryFile = File(dir, "i18n.js")
        dictionaryFile.writeText(dictionaryOf(allKeys.filterNot { it in dictionaryWithout }))
        return templates to dictionaryFile
    }

    private fun dictionaryOf(keys: List<String>): String {
        fun block(lang: String) = keys.joinToString("\n") { "      \"$it\": \"$lang:$it\"," }
        return "var DICT = {\n    fr: {\n${block("fr")}\n    },\n    en: {\n${block("en")}\n    }\n};\n"
    }
}
