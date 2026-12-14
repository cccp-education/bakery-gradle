package bakery.search

import bakery.i18n.variant.VariantLayout
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-SITE-MODELS US-9f — the Pagefind wiring (form, script, footer, dedup) and
 * the scope rules.
 */
class SearchWiringTest {
    private val form = """<form class="d-flex"><input type="search" placeholder="Chercher"/></form>"""
    private val container = """<div id="pagefind-results" class="mt-4" data-empty-label="Aucun résultat."></div>"""

    @Test
    fun `wires the form id, the script and the results container`() {
        val result = SearchWiring.apply(form, bundlePrefix = "../", resultsContainer = container)

        assertThat(result.changed).containsExactly("form", "results")
        assertThat(result.output).contains("id=\"pagefind-search-form\"")
        assertThat(result.output).contains("data-pagefind-script")
        assertThat(result.output).contains("id=\"pagefind-results\"")
    }

    @Test
    fun `a second pass is a strict no-op`() {
        val once = SearchWiring.apply(form, "", container).output

        val twice = SearchWiring.apply(once, "", container)

        assertThat(twice.output).isEqualTo(once)
        assertThat(twice.changed).isEmpty()
    }

    @Test
    fun `a template without a search form is a no-op`() {
        val result = SearchWiring.apply("<article>no form</article>", "", container)

        assertThat(result.changed).isEmpty()
    }

    @Test
    fun `the footer script is wired after contact js, idempotently`() {
        val footer =
            """<script th:src="@{${'$'}{content.rootpath} + 'js/contact.js'}"></script>"""

        val once = SearchWiring.applyFooter(footer)

        assertThat(once.changed).containsExactly("footer-script")
        assertThat(once.output).contains("js/search-pagefind.js")
        assertThat(SearchWiring.applyFooter(once.output).changed).isEmpty()
    }

    @Test
    fun `duplicate result containers collapse to the last one`() {
        val template = "$form\n$container\n$container"

        val result = SearchWiring.apply(template, "", container)

        assertThat(result.output.split("id=\"pagefind-results\"")).hasSize(2)
        assertThat(result.changed).contains("results-dedup")
    }
}

class PagefindScopeTest {
    private val rules =
        listOf(
            PagefindScopeRule("article", Regex("""<div\s+class="content"[^>]*>"""), "data-pagefind-body"),
            PagefindScopeRule("nav", Regex("""<nav\b[^>]*>"""), "data-pagefind-ignore"),
        )

    @Test
    fun `adds the scope attributes to their structural anchors`() {
        val result = PagefindScope.apply("<nav id=\"menu\"></nav><div class=\"content\"></div>", rules)

        assertThat(result.changed).containsExactly("article", "nav")
        assertThat(result.output).contains("data-pagefind-body")
        assertThat(result.output).contains("data-pagefind-ignore")
    }

    @Test
    fun `is idempotent and leaves an anchorless template untouched`() {
        val once = PagefindScope.apply("<nav></nav>", rules).output

        assertThat(PagefindScope.apply(once, rules).changed).isEmpty()
        assertThat(PagefindScope.apply("<main></main>", rules).output).isEqualTo("<main></main>")
    }
}

class SearchTreeApplierTest {
    @Test
    fun `rewrites the reference and every existing variant`(
        @TempDir root: File,
    ) {
        val bake = root.resolve("jbake")
        bake.resolve("templates").mkdirs()
        bake.resolve("templates/blog.thyme").writeText("<form type=\"search\"></form>")
        bake.resolve("i18n/en/templates").mkdirs()
        bake.resolve("i18n/en/templates/blog.thyme").writeText("<form type=\"search\"></form>")

        val report =
            SearchTreeApplier(VariantLayout(bake)).apply(listOf("blog.thyme")) { _, language, text ->
                "$text<!-- ${language ?: "fr"} -->"
            }

        assertThat(report.changed).hasSize(2)
        assertThat(bake.resolve("i18n/en/templates/blog.thyme").readText()).contains("<!-- en -->")
    }

    @Test
    fun `a missing template is ignored`(
        @TempDir root: File,
    ) {
        val bake = root.resolve("jbake")
        bake.resolve("templates").mkdirs()

        val report = SearchTreeApplier(VariantLayout(bake)).apply(listOf("nope.thyme")) { _, _, text -> "$text!" }

        assertThat(report.inspected).isEmpty()
    }
}
