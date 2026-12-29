package bakery.site.deploy

/**
 * SS-7-7 — a deterministic AsciiDoc rendering of the translation tree, for the
 * operator's reprise.
 *
 * Ink economy: the report carries **no timestamp** — byte-identical for an
 * identical tree, so it never churns a diff. The detail list is capped per node so
 * a large residue (the prose backlog) stays readable; the counts are exhaustive.
 */
public object TranslationTreeReport {
    private const val MAX_DETAILS_PER_NODE = 50

    public fun render(
        tree: TranslationTree,
        siteName: String,
    ): String =
        buildString {
            appendLine("= Arbre de traduction — $siteName")
            appendLine()
            appendLine(
                "Le site est un arbre : chaque nœud a un propriétaire et un statut. " +
                    "Un nœud non convergé est la cible d'une reprise ciblée.",
            )
            appendLine()
            appendLine("[cols=\"2,2,2,1\", options=\"header\"]")
            appendLine("|===")
            appendLine("| Branche | Propriétaire | Statut | Violations")
            tree.nodes.forEach { node ->
                appendLine(
                    "| ${node.branch.name.lowercase()} | ${node.owner.name.lowercase()} | " +
                        "${node.status.name} | ${node.violations.size}",
                )
            }
            appendLine("|===")
            appendLine()

            tree.unconverged.forEach { node ->
                appendLine("== ${node.branch.name.lowercase()} — ${node.status.name} (${node.owner.name.lowercase()})")
                appendLine()
                node.violations.take(MAX_DETAILS_PER_NODE).forEach { violation ->
                    appendLine("* `${violation.kind}` ${violation.detail}")
                }
                if (node.violations.size > MAX_DETAILS_PER_NODE) {
                    appendLine("* … (+${node.violations.size - MAX_DETAILS_PER_NODE} autres)")
                }
                appendLine()
            }
        }
}
