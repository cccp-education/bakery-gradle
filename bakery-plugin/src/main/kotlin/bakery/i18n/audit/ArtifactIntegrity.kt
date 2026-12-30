package bakery.i18n.audit

/**
 * CHE-SITE-MODELS US-9d-2 — the deterministic **output contract** of a translated
 * article.
 *
 * The existing guards measure *presence* (an article exists) and *convergence*
 * (the prose is no longer byte-identical to the source). None of them measures
 * the **artifact** the reader receives: a translation can silently drop an
 * AsciiDoc macro the model translated (`toc::[]` → `tik::[]`), lose a table's
 * `options="header"`, duplicate whole sections, ship an LLM refusal sentence or
 * keep a leaked PlantUML placeholder while the work-state store claims
 * `TRANSLATED`.
 *
 * This object compares a variant article to its reference and reports the
 * deviations it can prove from the text, without LLM, Gradle, or network. It is
 * deliberately **structural and conservative**:
 *
 *   - it never judges translation quality (editorial work);
 *   - it never guesses: each defect is a countable invariant or a known marker;
 *   - it masks fenced code blocks so an example showing `toc::[]` is not a macro.
 *
 * Extraction of the cheroliv.com site object (CHE-SITE-MODELS US-9d-2): the site
 * owns the measured state (its baseline), the borough owns the measurement.
 *
 * Pure function: strings in, defects out. No I/O, no Gradle, no LLM.
 */
public object ArtifactIntegrity {
    /**
     * Compare [variant] to [reference] for the target [language] and return the
     * proven [ArtifactDefect]s.
     */
    public fun inspect(
        reference: String,
        variant: String,
        language: String,
    ): Set<ArtifactDefect> {
        val defects = linkedSetOf<ArtifactDefect>()
        val referenceSkeleton = maskFenced(reference)
        val variantSkeleton = maskFenced(variant)

        if (count(referenceSkeleton, TOC_MACRO) > count(variantSkeleton, TOC_MACRO)) {
            defects += ArtifactDefect.TOC_MACRO_LOST
        }
        if (count(referenceSkeleton, TABLE_OPTIONS) > count(variantSkeleton, TABLE_OPTIONS)) {
            defects += ArtifactDefect.TABLE_OPTIONS_LOST
        }
        if (count(referenceSkeleton, IMAGE_MACRO) > count(variantSkeleton, IMAGE_MACRO)) {
            defects += ArtifactDefect.IMAGE_MACRO_LOST
        }
        if (count(variantSkeleton, HEADING) < count(referenceSkeleton, HEADING)) {
            defects += ArtifactDefect.SECTION_COUNT_DRIFT
        }
        if ((diagramIds(reference) - diagramIds(variant)).isNotEmpty()) {
            defects += ArtifactDefect.DIAGRAM_ID_DRIFT
        }
        if (count(referenceSkeleton, PLANTUML_BLOCK) != count(variantSkeleton, PLANTUML_BLOCK)) {
            defects += ArtifactDefect.DIAGRAM_COUNT_DRIFT
        }
        if (reference.isNotEmpty() && variant.length > reference.length * DUPLICATION_RATIO) {
            defects += ArtifactDefect.DUPLICATED_CONTENT
        }
        // Differential: a refusal is the model's own meta-answer — it can never
        // appear in the reference. An article *about* machine translation may
        // legitimately quote one, so a sentence the source also carries is never
        // a defect.
        if (RefusalCatalog.containsRefusal(variant) && !RefusalCatalog.containsRefusal(reference)) {
            defects += ArtifactDefect.LANGUAGE_REFUSAL
        }
        if (SENTINEL.containsMatchIn(variant)) {
            defects += ArtifactDefect.LEAKED_SENTINEL
        }
        val script = expectedScript(language)
        // A script probe needs a substantive article: a tiny fixture (`= My
        // article`) carries no prose in any script and would be a false positive.
        // Real corpus articles are always longer than this floor.
        if (script != null && reference.length >= MIN_SCRIPT_PROBE_LENGTH && !script.containsMatchIn(variant)) {
            defects += ArtifactDefect.WRONG_SCRIPT
        }
        return defects
    }

    /**
     * The script a language is written in, when it is a **non-Latin** script our
     * corpus can prove. Latin-script languages (`en`, `es`, `pt`, `it`, `nl`,
     * `de`, `tr`, `vi`, `id`, `sr`) are deliberately absent: a reference text is
     * Latin too, so presence of the script proves nothing — those languages are
     * covered by the duplication and macro rules, never by a weak guess.
     */
    public fun expectedScript(language: String): Regex? =
        when (language) {
            "ar", "fa", "ur" -> Regex("""\p{IsArabic}""")
            "ru" -> Regex("""\p{IsCyrillic}""")
            "hi" -> Regex("""\p{IsDevanagari}""")
            "bn" -> Regex("""\p{IsBengali}""")
            "el" -> Regex("""\p{IsGreek}""")
            "th" -> Regex("""\p{IsThai}""")
            "zh" -> Regex("""\p{IsHan}""")
            "ko" -> Regex("""\p{IsHangul}""")
            "ja" -> Regex("""[\p{IsHan}\p{IsHiragana}\p{IsKatakana}]""")
            else -> null
        }

    /**
     * Remove fenced code, literal and passthrough blocks **and AsciiDoc
     * comments** before structural counting. A code sample showing `toc::[]`
     * must never be read as a lost macro, an indented `= title` inside a listing
     * must never be a section, and a commented-out `// image::…` must never be a
     * lost image (the translator drops comments — measured 21 false positives).
     */
    public fun maskFenced(text: String): String {
        val masked = StringBuilder(text.length)
        var fenceChar: Char? = null
        var commentBlock = false
        text.lineSequence().forEach { line ->
            val trimmed = line.trim()
            val current = fenceChar
            if (current == null) {
                when {
                    trimmed.startsWith("////") -> {
                        commentBlock = !commentBlock
                        masked.append('\n')
                    }
                    commentBlock -> masked.append('\n')
                    trimmed.startsWith("//") -> masked.append('\n')
                    else -> {
                        val opening = fenceDelimiter(trimmed)
                        if (opening != null) {
                            fenceChar = opening
                            masked.append('\n')
                        } else {
                            masked.append(line).append('\n')
                        }
                    }
                }
            } else if (fenceDelimiter(trimmed) == current) {
                fenceChar = null
                masked.append('\n')
            } else {
                masked.append('\n')
            }
        }
        return masked.toString()
    }

    /** The fence character of a listing/literal/passthrough delimiter, if any. */
    private fun fenceDelimiter(line: String): Char? {
        if (line.length < 4) return null
        val first = line.first()
        if (first != '-' && first != '.' && first != '+') return null
        return if (line.all { it == first }) first else null
    }

    private fun count(
        text: String,
        pattern: Regex,
    ): Int = pattern.findAll(text).count()

    private fun diagramIds(text: String): Set<String> = DIAGRAM_ID.findAll(text).map { it.groupValues[1] }.toSet()

    private const val DUPLICATION_RATIO = 1.2
    private const val MIN_SCRIPT_PROBE_LENGTH = 200

    private val TOC_MACRO = Regex("""\btoc::\[\]""")
    private val TABLE_OPTIONS = Regex("""options\s*=\s*"header"""")
    private val IMAGE_MACRO = Regex("""\bimage::""")
    // Horizontal whitespace only: `\s` also matches the newline, which made an
    // example-block delimiter `====` count as a heading when a following line
    // started with a non-space character (121/304 false section-count-drift).

    private val HEADING = Regex("""(?m)^=+[ \t]+\S""")
    private val PLANTUML_BLOCK = Regex("""(?m)^\[plantuml\b""")
    private val DIAGRAM_ID = Regex("""(?m)^\[plantuml,\s*([^,\]\s]+)""")
    private val SENTINEL = Regex("""__PLT\d+__""")
}

/**
 * A structural defect of a variant article, with its stable contract kind.
 *
 * The kind literals are the deployment violation kinds the site baselines and
 * reports use; they are language- and site-neutral.
 */
public enum class ArtifactDefect(
    public val kind: String,
) {
    TOC_MACRO_LOST("toc-macro-lost"),
    TABLE_OPTIONS_LOST("table-options-lost"),
    IMAGE_MACRO_LOST("image-macro-lost"),
    SECTION_COUNT_DRIFT("section-count-drift"),
    DIAGRAM_ID_DRIFT("diagram-id-drift"),
    DIAGRAM_COUNT_DRIFT("diagram-count-drift"),
    DUPLICATED_CONTENT("duplicated-content"),
    LANGUAGE_REFUSAL("language-refusal"),
    LEAKED_SENTINEL("leaked-sentinel"),
    WRONG_SCRIPT("wrong-script"),
}

/** One measured artifact defect: the language, the article path, the kind. */
public data class ArtifactIntegrityEntry(
    val language: String,
    val path: String,
    val kind: String,
)
