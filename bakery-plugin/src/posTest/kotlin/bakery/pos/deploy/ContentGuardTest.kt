package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class ContentGuardTest {
    @Test
    fun `guard declares the regulated training claim phrases`() {
        val guard = ContentGuard()

        assertThat(guard.forbiddenPhrases())
            .contains("Qualiopi")
            .contains("organisme de formation")
    }

    @Test
    fun `verify passes when no source claims to be a training organism`() {
        val dir =
            sourceDirWith(
                "templates/index.thyme" to "<h1>Vendeur de formations FPA et CDA</h1>",
                "assets/js/header.js" to "const copy = '© 2026 talaria.school — Vente de formations';",
            )

        val result = ContentGuard().verify(dir)

        assertThat(result.isSuccess).isTrue
        assertThat(result.violations).isEmpty()
    }

    @Test
    fun `verify reports a template claiming Qualiopi`() {
        val dir =
            sourceDirWith(
                "templates/index.thyme" to "<meta content=\"talaria.school — OF Qualiopi\"/>",
            )

        val result = ContentGuard().verify(dir)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations)
            .containsExactly(ForbiddenWording("templates/index.thyme", "Qualiopi"))
    }

    @Test
    fun `verify reports an asset claiming an organisme de formation`() {
        val dir =
            sourceDirWith(
                "assets/js/header.js" to "<span>À propos de notre organisme de formation</span>",
            )

        val result = ContentGuard().verify(dir)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations)
            .containsExactly(ForbiddenWording("assets/js/header.js", "organisme de formation"))
    }

    @Test
    fun `verify is case insensitive`() {
        val dir =
            sourceDirWith(
                "templates/about.thyme" to "<p>QUALIOPI certifié</p>",
            )

        val result = ContentGuard().verify(dir)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations)
            .containsExactly(ForbiddenWording("templates/about.thyme", "Qualiopi"))
    }

    @Test
    fun `verify ignores hidden entries and build output`() {
        val dir =
            sourceDirWith(
                "templates/index.thyme" to "Vendeur de formations",
                ".git/config" to "Qualiopi",
                "build/generated.thyme" to "organisme de formation",
            )

        val result = ContentGuard().verify(dir)

        assertThat(result.isSuccess).isTrue
    }

    @Test
    fun `verify reports the missing source directory`() {
        val missingDir = File(System.getProperty("java.io.tmpdir"), "talaria-no-source-${System.nanoTime()}")

        val result = ContentGuard().verify(missingDir)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations)
            .containsExactly(ForbiddenWording(ContentGuard.MISSING_DIRECTORY, ContentGuard.MISSING_DIRECTORY))
    }

    @Test
    @Tag("site")
    fun `verify passes on the real talaria jbake source`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile
        val sourceDir = projectDir.resolve("jbake")

        val result = ContentGuard().verify(sourceDir)

        assertThat(result.isSuccess)
            .withFailMessage("Forbidden training claims found: ${result.violations}")
            .isTrue
    }

    private fun sourceDirWith(vararg files: Pair<String, String>): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-content-test-${System.nanoTime()}")
        files.forEach { (path, content) ->
            val file = File(dir, path)
            file.parentFile.mkdirs()
            file.writeText(content)
        }
        return dir
    }
}
