package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class PublicationTargetGuardTest {
    @Test
    @Tag("site")
    fun `verify passes on the real talaria publication target`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = PublicationTargetGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Publication target violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verify reports the missing project directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-target-${System.nanoTime()}")

        val result = PublicationTargetGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(PublicationTargetGuard.MISSING_PROJECT_DIRECTORY)
    }

    @Test
    fun `verify reports the missing committed configuration example`() {
        val project = baseSites().project
        File(project, PublicationTargetGuard.EXAMPLE_FILE).delete()

        val result = PublicationTargetGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(PublicationTargetGuard.MISSING_SITE_EXAMPLE)
    }

    @Test
    fun `verify reports a publication configuration without a canonical cname`() {
        val project = baseSites().project
        File(project, PublicationTargetGuard.EXAMPLE_FILE)
            .writeText(example(cname = ""))

        val result = PublicationTargetGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(PublicationTargetGuard.MISSING_CNAME)
    }

    @Test
    fun `verify reports a publication configuration without a target repository`() {
        val project = baseSites().project
        File(project, PublicationTargetGuard.EXAMPLE_FILE)
            .writeText(example(repository = ""))

        val result = PublicationTargetGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(PublicationTargetGuard.MISSING_PUBLICATION_TARGET)
    }

    @Test
    fun `verify reports a cname that diverges from the site host`() {
        val project = baseSites().project
        File(project, PublicationTargetGuard.EXAMPLE_FILE)
            .writeText(example(cname = "cheroliv.com"))

        val result = PublicationTargetGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(PublicationTargetGuard.CNAME_HOST_MISMATCH)
    }

    @Test
    fun `verify reports two sibling sites sharing one publication target`() {
        val sites = baseSites()
        // A sibling declares the exact same push target: the single-writer rule is
        // what the training-catalogue collision violated (C-1/C-5).
        val sibling = File(sites.root, "sibling")
        sibling.mkdirs()
        File(sibling, PublicationTargetGuard.EXAMPLE_FILE)
            .writeText(example(cname = "sibling.school", repository = TALARIA_TARGET))

        val result = PublicationTargetGuard().verify(sites.project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(PublicationTargetGuard.SHARED_PUBLICATION_TARGET)
    }

    @Test
    fun `cnameOf reads the declared canonical domain`() {
        assertThat(PublicationTargetGuard.cnameOf(example(cname = "talaria.school")))
            .isEqualTo("talaria.school")
    }

    @Test
    fun `cnameOf ignores a commented occurrence`() {
        val commented =
            """
            #   cname: "not-the-real-one"
            bake:
              cname: talaria.school
            """.trimIndent()

        assertThat(PublicationTargetGuard.cnameOf(commented)).isEqualTo("talaria.school")
    }

    @Test
    fun `repositoryOf reads the declared publication target`() {
        assertThat(PublicationTargetGuard.repositoryOf(example(repository = TALARIA_TARGET)))
            .isEqualTo(TALARIA_TARGET)
    }

    @Test
    fun `hostOf reads the canonical host from jbake properties`() {
        assertThat(PublicationTargetGuard.hostOf("site.host=https://talaria.school/"))
            .isEqualTo("talaria.school")
    }

    // --- fixtures ---------------------------------------------------------

    private data class Sites(
        val root: File,
        val project: File,
    )

    private fun baseSites(): Sites {
        val root = File(System.getProperty("java.io.tmpdir"), "talaria-sites-${System.nanoTime()}")
        val project = File(root, "talaria.school")
        File(project, "jbake").mkdirs()
        File(project, PublicationTargetGuard.EXAMPLE_FILE).writeText(example())
        File(project, PublicationTargetGuard.JBAKE_PROPERTIES)
            .writeText("site.host=https://talaria.school/\n")
        return Sites(root, project)
    }

    private fun example(
        cname: String = "talaria.school",
        repository: String = TALARIA_TARGET,
    ): String =
        """
        bake:
          srcPath: "jbake"
          destDirPath: "bake"
          cname: "$cname"

        pushPage:
          from: "bake"
          to: "cvs"
          repo:
            name: "trainings"
            repository: "$repository"
          branch: "main"
          message: "talaria site"
        """.trimIndent()

    private companion object {
        const val TALARIA_TARGET = "https://github.com/pages-content/trainings.git"
    }
}
