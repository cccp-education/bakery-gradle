package bakery.site.deploy

/**
 * SS-7-7 — the unified translation tree of a deployed site.
 *
 * The gate measures every surface in its own vocabulary; none says **who owns the
 * fix**. The tree routes every [SiteViolation] to its branch, owner and status, so
 * a reprise targets the exact node instead of re-reading the whole site. The
 * mechanics live here (bakery N2); the site only supplies its data.
 *
 * ```
 * Site
 * ├── Templates (bakery)      — the pages (chrome, structure)
 * ├── Articles  (document)    — the prose of the AsciiDoc AST
 * ├── Diagrams  (plantuml)    — the `[plantuml]` leaf
 * └── Site      (site)        — variant presence, deployability
 * ```
 *
 * Pure domain: no I/O, no Gradle, no LLM.
 */
public enum class TreeBranch(
    public val owner: TreeOwner,
) {
    TEMPLATES(TreeOwner.BAKERY),
    ARTICLES(TreeOwner.DOCUMENT),
    DIAGRAMS(TreeOwner.PLANTUML),
    SITE(TreeOwner.SITE),
}

/** The borough responsible for repairing a node. */
public enum class TreeOwner {
    BAKERY,
    DOCUMENT,
    PLANTUML,
    SITE,
}

/** The translation status of a node; a higher [severity] wins inside a node. */
public enum class TreeStatus(
    public val severity: Int,
) {
    CONVERGED(0),
    PENDING(1),
    MISSING(2),
    BROKEN(3),
}

public data class TreeNode(
    val branch: TreeBranch,
    val violations: List<SiteViolation>,
) {
    val owner: TreeOwner get() = branch.owner

    /** The worst severity of the node's violations, `CONVERGED` when empty. */
    val status: TreeStatus
        get() =
            violations
                .maxOfOrNull { TranslationTreeAudit.statusOf(it.kind) }
                ?: TreeStatus.CONVERGED
}

public data class TranslationTree(
    val nodes: List<TreeNode>,
) {
    val isConverged: Boolean get() = nodes.all { it.status == TreeStatus.CONVERGED }

    /** The nodes a reprise must touch — the tree's actionable view. */
    val unconverged: List<TreeNode> get() = nodes.filter { it.status != TreeStatus.CONVERGED }

    public fun node(branch: TreeBranch): TreeNode = nodes.first { it.branch == branch }
}

public object TranslationTreeAudit {
    public fun of(violations: List<SiteViolation>): TranslationTree {
        val byBranch = violations.groupBy { branchOf(it.kind) }
        return TranslationTree(TreeBranch.entries.map { TreeNode(it, byBranch[it].orEmpty()) })
    }

    public fun of(report: DeployedSiteAudit.Report): TranslationTree = of(report.violations())

    /**
     * Routes a violation kind to its branch. Unknown kinds are surfaced under the
     * site, never dropped — a new guard must not silently vanish from the tree.
     */
    public fun branchOf(kind: String): TreeBranch =
        when (kind) {
            "missing-template",
            "structural-drift",
            "untranslated-template",
            "untranslated-attribute",
            "untranslated-text",
            "untranslated-chrome",
            "wrong-html-lang",
            "missing-menu",
            -> TreeBranch.TEMPLATES

            "missing-article",
            "untranslated-article",
            "untranslated-article-text",
            "toc-macro-lost",
            "table-options-lost",
            "image-macro-lost",
            "section-count-drift",
            "duplicated-content",
            "language-refusal",
            "leaked-sentinel",
            "wrong-script",
            "diagram-structural-divergence",
            -> TreeBranch.ARTICLES

            "broken-diagram",
            "missing-diagram",
            "diagram-id-drift",
            "diagram-count-drift",
            "diagram-untranslated",
            -> TreeBranch.DIAGRAMS

            else -> TreeBranch.SITE
        }

    /**
     * The status a violation kind confers:
     *
     *  - `MISSING` — something is absent (variant, template, article, diagram);
     *  - `PENDING` — present but not converged (untranslated prose/chrome);
     *  - `BROKEN` — present but structurally invalid (drift, wrong lang, blank).
     */
    public fun statusOf(kind: String): TreeStatus =
        when (kind) {
            "structural-drift",
            "wrong-html-lang",
            "broken-diagram",
            "unreachable-language",
            "missing-directory",
            "toc-macro-lost",
            "table-options-lost",
            "image-macro-lost",
            "section-count-drift",
            "diagram-id-drift",
            "diagram-count-drift",
            "duplicated-content",
            "language-refusal",
            "leaked-sentinel",
            "wrong-script",
            "diagram-structural-divergence",
            -> TreeStatus.BROKEN

            "diagram-untranslated" -> TreeStatus.PENDING

            "missing-variant",
            "missing-template",
            "missing-article",
            "missing-menu",
            "missing-language",
            "missing-diagram",
            -> TreeStatus.MISSING

            else -> TreeStatus.PENDING
        }
}
