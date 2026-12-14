package bakery.seo

import bakery.i18n.variant.VariantLayout
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-SITE-MODELS US-9f — the hreflang block injector (modern replace, legacy
 * insert, marker idempotence) and the SEO tree traversal.
 */
class HreflangBlockInjectorTest {
    private val languages = listOf("fr", "en", "ar")
    private val canonicalUri = "\${canonUri}"

    @Test
    fun `a legacy header gets a self-contained marked block after head`() {
        val header = "<html>\n<head>\n    <title>x</title>\n</head>\n</html>\n"

        val injected = HreflangBlockInjector.inject(header, "fr", languages, "fr")

        assertThat(injected).contains(HreflangBlockInjector.START_MARKER)
        assertThat(injected).contains("hreflang=\"ar\"")
        assertThat(injected).contains("rel=\"canonical\"")
        assertThat(injected).contains("</head>")
    }

    @Test
    fun `a second pass is a strict no-op`() {
        val header = "<html>\n<head>\n    <title>x</title>\n</head>\n</html>\n"
        val once = HreflangBlockInjector.inject(header, "fr", languages, "fr")

        val twice = HreflangBlockInjector.inject(once, "fr", languages, "fr")

        assertThat(twice).isEqualTo(once)
    }

    @Test
    fun `an obsolete block is replaced in a modern header`() {
        val modern =
            "<head>\n    <th:block th:with=\"canonUri=${canonicalUri}\"></th:block>\n" +
                "        <!-- Hreflang alternates FR <-> EN -->\n" +
                "        <link rel=\"alternate\" hreflang=\"fr\" href=\"fr\"/>\n" +
                "        <link rel=\"alternate\" hreflang=\"en\" href=\"en\"/>\n" +
                "        <link rel=\"alternate\" hreflang=\"x-default\" href=\"x\"/>\n" +
                "    <link rel=\"canonical\"/>\n</head>\n"

        val injected = HreflangBlockInjector.inject(modern, "en", languages, "fr")

        assertThat(injected).doesNotContain("Hreflang alternates FR")
        assertThat(injected).contains(HreflangBlockInjector.START_MARKER)
        assertThat(injected).contains("hreflang=\"ar\"")
    }

    @Test
    fun `a canonical-only modern header is left byte-identical`() {
        val modern = "<head>\n    <th:block th:with=\"canonUri=${canonicalUri}\"></th:block>\n</head>\n"

        assertThat(HreflangBlockInjector.inject(modern, "en", languages, "fr")).isEqualTo(modern)
    }
}

class HreflangTreeApplierTest {
    private fun site(
        root: File,
        languages: List<String>,
    ): File {
        val bake = root.resolve("jbake")
        bake.resolve("templates").mkdirs()
        bake.resolve("templates/header.thyme").writeText("<head>\n</head>\n")
        bake.resolve("content").mkdirs()
        bake.resolve("content/robots.txt").writeText("User-agent: *")
        languages.forEach { language ->
            bake.resolve("i18n/$language/templates").mkdirs()
            bake.resolve("i18n/$language/templates/header.thyme").writeText("<head>\n</head>\n")
        }
        return bake
    }

    @Test
    fun `rewrites the reference and every variant, skipping an absent one`(
        @TempDir root: File,
    ) {
        val bake = site(root, listOf("en"))
        val layout = VariantLayout(bake)
        val applier = HreflangTreeApplier(layout, listOf("fr", "en", "ar"), "fr")

        val report =
            applier.apply(
                listOf(
                    HreflangArtifact("templates/header.thyme") { before, language ->
                        HreflangBlockInjector.inject(before, language, listOf("fr", "en", "ar"), "fr")
                    },
                    HreflangArtifact("content/robots.txt") { before, _ -> "$before\nSitemap: x" },
                ),
            )

        assertThat(report.changed).hasSize(3)
        assertThat(report.skipped).containsExactly("ar")
        assertThat(bake.resolve("i18n/en/templates/header.thyme").readText())
            .contains("hreflang=\"ar\"")
    }

    @Test
    fun `a missing artifact is left alone`(
        @TempDir root: File,
    ) {
        val bake = site(root, emptyList())
        val applier = HreflangTreeApplier(VariantLayout(bake), listOf("fr"), "fr")

        val report = applier.apply(listOf(HreflangArtifact("templates/sitemap.thyme") { b, _ -> "$b!" }))

        assertThat(report.inspected).isEmpty()
    }
}
