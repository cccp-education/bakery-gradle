package bakery.verify

/**
 * SS-7-5 — baseline of **known** degraded baked diagrams (ported verbatim from
 * cheroliv.com).
 *
 * A structurally divergent variant whose `[plantuml]` leaves were never
 * reconstructed still carries a raw diagram marker; failing the deployment on them
 * would block every publish until the whole corpus is regenerated. The gate must
 * catch a **new** degradation, not re-report the known debt: the baseline names
 * those pages, the gate fails only on findings outside it. A page leaves the
 * baseline when its variant is regenerated.
 *
 * Pure domain: text in, verdict out. The caller owns the resource/file.
 */
public object BakedDiagramBaseline {
    /** Parses a baseline file: one `lang/path.html` per line, `#` starts a comment. */
    public fun entries(text: String): Set<String> =
        text
            .lineSequence()
            .map { it.substringBefore('#').trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    /** The findings that are not already documented in [baseline], order preserved. */
    public fun newFindings(
        findings: List<String>,
        baseline: Set<String>,
    ): List<String> = findings.filterNot { it in baseline }
}
