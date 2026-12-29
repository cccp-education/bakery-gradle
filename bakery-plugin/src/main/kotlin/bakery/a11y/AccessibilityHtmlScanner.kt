package bakery.a11y

public fun scanInlineColors(html: String): List<AccessibilityFinding> {
    val tagRegex = Regex("""<(\w+)[^>]*style\s*=\s*"([^"]*)"[^>]*>""")
    return tagRegex
        .findAll(html)
        .mapNotNull { match ->
            val tag = match.groupValues[1]
            val style = match.groupValues[2]
            val color = extractColor(style, "color")
            val background = extractColor(style, "background-color")
            if (color != null && background != null) {
                val result = evaluateContrast(color, background)
                AccessibilityFinding(
                    selector = "$tag[style]",
                    rule = "color-contrast",
                    pass = result.passAa,
                    message = if (result.passAa) "Contrast ${"%.2f".format(result.ratio)} >= 4.5" else "Contrast ${"%.2f".format(result.ratio)} < 4.5",
                )
            } else {
                null
            }
        }.toList()
}

private fun extractColor(
    style: String,
    property: String,
): String? {
    val regex = Regex("""$property\s*:\s*([#A-Za-z0-9]+)""")
    return regex.find(style)?.groupValues?.get(1)
}

/**
 * SS-8c / T-DO-2 — the optional structural rules. [DEFAULT] preserves the
 * historical per-element audit; [EXTENDED] adds the page-level baseline
 * (`single-h1`, `skip-link`) and the form-control label rule. A site opts in with
 * its own data, so an existing consumer never sees a new finding silently.
 */
public object AccessibilityRules {
    public val DEFAULT: Set<String> = setOf("img-alt", "link-aria-label", "heading-order")
    public val EXTENDED: Set<String> = DEFAULT + setOf("single-h1", "skip-link", "form-control-label")
}

public fun scanStructural(
    html: String,
    rules: Set<String> = AccessibilityRules.DEFAULT,
): List<AccessibilityFinding> {
    val findings = mutableListOf<AccessibilityFinding>()
    if ("img-alt" in rules) findings.addAll(scanImgAlt(html))
    if ("link-aria-label" in rules) findings.addAll(scanLinkAriaLabel(html))
    if ("heading-order" in rules) findings.addAll(scanHeadingOrder(html))
    if ("single-h1" in rules) findings.addAll(scanSingleH1(html))
    if ("skip-link" in rules) findings.addAll(scanSkipLink(html))
    if ("form-control-label" in rules) findings.addAll(scanFormControlLabel(html))
    return findings
}

private fun scanSingleH1(html: String): List<AccessibilityFinding> {
    val count = Regex("""<h1[\s>]""", RegexOption.IGNORE_CASE).findAll(html).count()
    return listOf(
        AccessibilityFinding(
            selector = "h1",
            rule = "single-h1",
            pass = count == 1,
            message = "$count heading level 1 (expected exactly 1)",
        ),
    )
}

private fun scanSkipLink(html: String): List<AccessibilityFinding> {
    val pass = Regex("""href="#main-content"""").containsMatchIn(html)
    return listOf(
        AccessibilityFinding(
            selector = "a[href=#main-content]",
            rule = "skip-link",
            pass = pass,
            message = if (pass) "Page offers a skip link" else "No anchor to #main-content",
        ),
    )
}

private fun scanFormControlLabel(html: String): List<AccessibilityFinding> {
    val labelled =
        Regex("""<label\b[^>]*\bfor="([^"]+)"""", RegexOption.IGNORE_CASE)
            .findAll(html)
            .map { it.groupValues[1] }
            .toSet()
    return Regex("""<(?:input|textarea|select)\b[^>]*>""", RegexOption.IGNORE_CASE)
        .findAll(html)
        .filterNot { isExcludedControl(it.value) }
        .map { match ->
            val control = match.value
            val id = Regex("""\bid="([^"]+)"""").find(control)?.groupValues?.get(1)
            val named =
                Regex("""\baria-label(?:ledby)?\s*=""", RegexOption.IGNORE_CASE).containsMatchIn(control) ||
                    (id != null && id in labelled)
            AccessibilityFinding(
                selector = "control",
                rule = "form-control-label",
                pass = named,
                message = if (named) "Control has an accessible name" else "Control without accessible name",
            )
        }.toList()
}

private fun isExcludedControl(control: String): Boolean =
    control.contains("type=\"hidden\"", ignoreCase = true) ||
        control.contains("tabindex=\"-1\"", ignoreCase = true) ||
        control.contains("aria-hidden=\"true\"", ignoreCase = true)

private fun scanImgAlt(html: String): List<AccessibilityFinding> {
    val imgRegex = Regex("""<img\b[^>]*>""")
    return imgRegex
        .findAll(html)
        .map { match ->
            val tag = match.value
            val hasAlt =
                Regex("""\balt\s*=\s*"[^"]*"""").containsMatchIn(tag) ||
                    Regex("""\balt\s*=\s*'[^']*'""").containsMatchIn(tag)
            val altValue =
                Regex("""\balt\s*=\s*"([^"]*)"""").find(tag)?.groupValues?.get(1)
                    ?: Regex("""\balt\s*=\s*'([^']*)'""").find(tag)?.groupValues?.get(1)
                    ?: ""
            val pass = hasAlt && altValue.isNotBlank()
            AccessibilityFinding(
                selector = "img",
                rule = "img-alt",
                pass = pass,
                message = if (pass) "Image has alt text" else "Image missing or empty alt attribute",
            )
        }.toList()
}

private fun scanLinkAriaLabel(html: String): List<AccessibilityFinding> {
    val linkRegex = Regex("""<a\b[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
    return linkRegex
        .findAll(html)
        .map { match ->
            val fullTag = match.groupValues[0]
            val inner = match.groupValues[1].trim()
            val textContent = inner.replace(Regex("""<[^>]+>"""), "").trim()
            val hasAriaLabel =
                Regex("""\baria-label\s*=\s*"[^"]*"""").containsMatchIn(fullTag) ||
                    Regex("""\baria-label\s*=\s*'[^']*'""").containsMatchIn(fullTag)
            val pass = textContent.isNotBlank() || hasAriaLabel
            AccessibilityFinding(
                selector = "a",
                rule = "link-aria-label",
                pass = pass,
                message = if (pass) "Link has text or aria-label" else "Link without text and aria-label",
            )
        }.toList()
}

private fun scanHeadingOrder(html: String): List<AccessibilityFinding> {
    val headingRegex = Regex("""<h([1-6])\b[^>]*>""")
    val levels = headingRegex.findAll(html).map { it.groupValues[1].toInt() }.toList()
    val findings = mutableListOf<AccessibilityFinding>()
    for (i in 1 until levels.size) {
        val prev = levels[i - 1]
        val curr = levels[i]
        if (curr > prev + 1) {
            findings.add(
                AccessibilityFinding(
                    selector = "h$curr",
                    rule = "heading-order",
                    pass = false,
                    message = "Heading skip: h$prev followed by h$curr (expected h${prev + 1} or lower)",
                ),
            )
        }
    }
    return findings
}
