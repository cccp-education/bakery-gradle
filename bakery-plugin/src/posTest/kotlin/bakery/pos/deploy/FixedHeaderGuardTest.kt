package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class FixedHeaderGuardTest {
    @Test
    fun `verify passes when the maquette pins the header and offsets the body`() {
        val result = FixedHeaderGuard().verify(baseProject())

        assertThat(result.isSuccess)
            .withFailMessage("Fixed header violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verify reports a header still positioned sticky instead of fixed`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace("position: fixed;", "position: sticky;"))

        val result = FixedHeaderGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            FixedHeaderViolation(
                FixedHeaderGuard.HEADER_STILL_STICKY,
                "maquette/css/style.css → .site-header { position: sticky }",
            ),
        )
    }

    @Test
    fun `verify reports a header that is not pinned`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace("position: fixed;", "position: relative;"))

        val result = FixedHeaderGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            FixedHeaderViolation(
                FixedHeaderGuard.HEADER_NOT_FIXED,
                "maquette/css/style.css → .site-header { position: fixed }",
            ),
        )
    }

    @Test
    fun `verify reports a body without the reserved navbar offset`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace("padding-top: var(--navbar-height);", ""))

        val result = FixedHeaderGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            FixedHeaderViolation(
                FixedHeaderGuard.MISSING_BODY_OFFSET,
                "maquette/css/style.css → body { padding-top: var(--navbar-height) }",
            ),
        )
    }

    @Test
    fun `verify reports the missing maquette directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-fixed-${System.nanoTime()}")

        val result = FixedHeaderGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            FixedHeaderViolation(FixedHeaderGuard.MISSING_DIRECTORY, FixedHeaderGuard.MISSING_DIRECTORY),
        )
    }

    @Test
    @Tag("site")
    fun `verify passes on the real talaria maquette`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = FixedHeaderGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Fixed header violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verifyBaked passes when the baked stylesheet pins the header and every page mounts it`() {
        val output = bakedOutput()

        val result = FixedHeaderGuard().verifyBaked(output)

        assertThat(result.isSuccess)
            .withFailMessage("Baked fixed header violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verifyBaked reports a baked stylesheet that drifted back to sticky`() {
        val output = bakedOutput()
        File(output, "css/style.css").writeText(CSS.replace("position: fixed;", "position: sticky;"))

        val result = FixedHeaderGuard().verifyBaked(output)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            FixedHeaderViolation(
                FixedHeaderGuard.BAKED_HEADER_NOT_PINNED,
                "css/style.css → .site-header { position: fixed }",
            ),
        )
    }

    @Test
    fun `verifyBaked reports a baked page that lost the header mount`() {
        val output = bakedOutput()
        File(output, "index.html").writeText("<html><body><main>no header</main></body></html>")

        val result = FixedHeaderGuard().verifyBaked(output)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            FixedHeaderViolation(FixedHeaderGuard.BAKED_HEADER_MOUNT_MISSING, "index.html"),
        )
    }

    @Test
    fun `verifyBaked reports the missing baked output directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-baked-${System.nanoTime()}")

        val result = FixedHeaderGuard().verifyBaked(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            FixedHeaderViolation(FixedHeaderGuard.MISSING_DIRECTORY, FixedHeaderGuard.MISSING_DIRECTORY),
        )
    }

    // --- fixtures ---------------------------------------------------------

    private fun baseProject(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-fixed-header-${System.nanoTime()}")
        File(dir, "maquette/css/style.css").also { it.parentFile.mkdirs() }.writeText(CSS)
        return dir
    }

    private fun bakedOutput(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-fixed-baked-${System.nanoTime()}")
        File(dir, "css/style.css").also { it.parentFile.mkdirs() }.writeText(CSS)
        File(dir, "index.html").writeText(BAKED_PAGE)
        File(dir, "catalogue.html").writeText(BAKED_PAGE)
        return dir
    }

    private companion object {
        private const val BAKED_PAGE =
            """<html><body><div id="site-header"></div><main id="main-content"></main></body></html>"""

        private val CSS =
            """
            body {
              padding-top: var(--navbar-height);
              display: flex;
            }
            .site-header {
              position: fixed;
              top: 0;
              z-index: 40;
            }
            """.trimIndent()
    }
}
