package bakery.site.deploy

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * SS-7-7 — the unified translation tree routes every stable kind to its branch,
 * owner and status, and renders deterministically.
 */
class TranslationTreeAuditTest {
    @Test
    fun `a clean report builds a fully converged tree of four nodes`() {
        val tree = TranslationTreeAudit.of(emptyList<SiteViolation>())

        assertEquals(
            listOf(TreeBranch.TEMPLATES, TreeBranch.ARTICLES, TreeBranch.DIAGRAMS, TreeBranch.SITE),
            tree.nodes.map { it.branch },
        )
        assertTrue(tree.isConverged)
        assertTrue(tree.unconverged.isEmpty())
    }

    @Test
    fun `a broken diagram is routed to the plantuml owner`() {
        val tree = TranslationTreeAudit.of(listOf(SiteViolation("broken-diagram", "content/blog/x.svg")))

        val node = tree.node(TreeBranch.DIAGRAMS)
        assertEquals(TreeOwner.PLANTUML, node.owner)
        assertEquals(TreeStatus.BROKEN, node.status)
        assertEquals(1, node.violations.size)
    }

    @Test
    fun `an untranslated diagram is routed to the plantuml owner as pending`() {
        val tree = TranslationTreeAudit.of(listOf(SiteViolation("diagram-untranslated", "ur/content/x.adoc -> 17,29")))

        val node = tree.node(TreeBranch.DIAGRAMS)
        assertEquals(TreeOwner.PLANTUML, node.owner)
        assertEquals(TreeStatus.PENDING, node.status)
    }

    @Test
    fun `a structural diagram divergence is routed to the document owner as broken`() {
        val tree =
            TranslationTreeAudit.of(
                listOf(SiteViolation("diagram-structural-divergence", "zh/content/blog/0108_x.adoc")),
            )

        val node = tree.node(TreeBranch.ARTICLES)
        assertEquals(TreeOwner.DOCUMENT, node.owner)
        assertEquals(TreeStatus.BROKEN, node.status)
    }

    @Test
    fun `an untranslated article is routed to the document owner as pending`() {
        val tree = TranslationTreeAudit.of(listOf(SiteViolation("untranslated-article-text", "en/2026/x.adoc")))

        val node = tree.node(TreeBranch.ARTICLES)
        assertEquals(TreeOwner.DOCUMENT, node.owner)
        assertEquals(TreeStatus.PENDING, node.status)
    }

    @Test
    fun `a structural template drift is routed to the bakery owner as broken`() {
        val tree = TranslationTreeAudit.of(listOf(SiteViolation("structural-drift", "en/templates/footer.thyme")))

        val node = tree.node(TreeBranch.TEMPLATES)
        assertEquals(TreeOwner.BAKERY, node.owner)
        assertEquals(TreeStatus.BROKEN, node.status)
    }

    @Test
    fun `a missing variant is a site-level missing node`() {
        val tree = TranslationTreeAudit.of(listOf(SiteViolation("missing-variant", "fa")))

        val node = tree.node(TreeBranch.SITE)
        assertEquals(TreeOwner.SITE, node.owner)
        assertEquals(TreeStatus.MISSING, node.status)
    }

    @Test
    fun `a node status is the worst severity of its violations`() {
        val tree =
            TranslationTreeAudit.of(
                listOf(
                    SiteViolation("untranslated-text", "en/templates/a.thyme"),
                    SiteViolation("structural-drift", "en/templates/b.thyme"),
                ),
            )

        assertEquals(TreeStatus.BROKEN, tree.node(TreeBranch.TEMPLATES).status)
    }

    @Test
    fun `an unknown kind is surfaced conservatively under the site`() {
        val tree = TranslationTreeAudit.of(listOf(SiteViolation("some-new-kind", "x")))

        val node = tree.node(TreeBranch.SITE)
        assertEquals(TreeStatus.PENDING, node.status)
        assertEquals(1, node.violations.size)
    }

    @Test
    fun `the report renders the owner and status of every node deterministically`() {
        val tree =
            TranslationTreeAudit.of(
                listOf(
                    SiteViolation("broken-diagram", "content/blog/images/x.svg"),
                    SiteViolation("untranslated-article-text", "en/2026/x.adoc"),
                ),
            )

        val report = TranslationTreeReport.render(tree, "example.site")

        assertTrue(report.contains("plantuml") && report.contains("BROKEN"))
        assertTrue(report.contains("document") && report.contains("PENDING"))
        assertFalse(report.contains("2026-"))
    }
}
