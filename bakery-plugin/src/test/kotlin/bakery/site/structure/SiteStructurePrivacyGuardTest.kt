package bakery.site.structure

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class SiteStructurePrivacyGuardTest {
    @Test
    fun `a neutral text is clean`() {
        val findings =
            SiteStructurePrivacyGuard.scan(
                text = "Lorem ipsum dolor sit amet, consectetur adipiscing elit.",
                path = "content/index.adoc",
                forbiddenTerms = listOf("private-brand"),
            )

        assertThat(findings).isEmpty()
    }

    @Test
    fun `detects credential-like tokens without echoing them`() {
        val text =
            """
            github=gho_000000000000000000000000000000000000
            google=AIza00000000000000000000000000000000000
            openai=sk-000000000000000000000000000000000000
            slack=xoxb-0000000000-0000000000
            pem=-----BEGIN TEST PRIVATE KEY-----
            """.trimIndent()

        val findings = SiteStructurePrivacyGuard.scan(text, "site.model.yml")

        assertThat(findings).hasSize(5)
        assertThat(findings).allMatch { it.kind == SiteStructurePrivacyFinding.Kind.SECRET }
        assertThat(findings.map { it.detail }).noneMatch { it.contains("gho_") || it.contains("AIza") }
    }

    @Test
    fun `detects e-mail addresses and absolute personal paths`() {
        val findings =
            SiteStructurePrivacyGuard.scan(
                text = "contact alice@example.com from /home/alice/site and C:\\Users\\alice\\site",
                path = "README.md",
            )

        assertThat(findings.map { it.kind })
            .contains(
                SiteStructurePrivacyFinding.Kind.EMAIL,
                SiteStructurePrivacyFinding.Kind.ABSOLUTE_PATH,
            )
        assertThat(findings.map { it.detail }).noneMatch { it.contains("alice@example.com") }
    }

    @Test
    fun `detects forbidden terms case-insensitively`() {
        val findings =
            SiteStructurePrivacyGuard.scan(
                text = "This fixture mentions Cheroliv.com once.",
                path = "site.model.yml",
                forbiddenTerms = listOf("cheroliv"),
            )

        assertThat(findings)
            .singleElement()
            .satisfies({
                assertThat(it.kind).isEqualTo(SiteStructurePrivacyFinding.Kind.FORBIDDEN_TERM)
                assertThat(it.detail).contains("cheroliv")
            })
    }

    @Test
    fun `detects oversized text`() {
        val findings = SiteStructurePrivacyGuard.scan("0123456789", "content/post.adoc", maxTextLength = 5)

        assertThat(findings).singleElement().satisfies({
            assertThat(it.kind).isEqualTo(SiteStructurePrivacyFinding.Kind.OVERSIZED_TEXT)
            assertThat(it.detail).contains("10 characters > 5")
        })
    }

    @Test
    fun `scanDirectory reports relative paths and ignores binary assets`(
        @TempDir root: File,
    ) {
        root.resolve("content").mkdirs()
        root.resolve("content/index.adoc").writeText("Lorem ipsum.")
        root.resolve("content/private.adoc").writeText("write to alice@example.com")
        root.resolve("assets").mkdirs()
        root.resolve("assets/logo.png").writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))

        val report = SiteStructurePrivacyGuard.scanDirectory(root)

        assertThat(report).isInstanceOf(SiteStructurePrivacyReport.Violations::class.java)
        val findings = (report as SiteStructurePrivacyReport.Violations).findings
        assertThat(findings).singleElement().satisfies({
            assertThat(it.path).isEqualTo("content/private.adoc")
            assertThat(it.kind).isEqualTo(SiteStructurePrivacyFinding.Kind.EMAIL)
        })
    }

    @Test
    fun `scanDirectory is clean on a neutral tree`(
        @TempDir root: File,
    ) {
        root.resolve("site.model.yml").writeText("schemaVersion: 1")

        assertThat(SiteStructurePrivacyGuard.scanDirectory(root)).isEqualTo(SiteStructurePrivacyReport.Clean)
    }
}
