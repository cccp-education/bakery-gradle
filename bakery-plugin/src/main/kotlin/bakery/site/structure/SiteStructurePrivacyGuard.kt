package bakery.site.structure

import java.io.File

/**
 * BKY-SITE-STRUCTURES SS-2 — a finding of [SiteStructurePrivacyGuard].
 *
 * [detail] is deliberately redacted: a report must never echo the credential,
 * e-mail or absolute path it detected.
 */
public data class SiteStructurePrivacyFinding(
    val kind: Kind,
    val path: String,
    val detail: String,
) {
    public enum class Kind {
        SECRET,
        EMAIL,
        ABSOLUTE_PATH,
        FORBIDDEN_TERM,
        OVERSIZED_TEXT,
    }
}

public sealed interface SiteStructurePrivacyReport {
    public val isClean: Boolean

    public object Clean : SiteStructurePrivacyReport {
        override val isClean: Boolean = true
    }

    public data class Violations(
        val findings: List<SiteStructurePrivacyFinding>,
    ) : SiteStructurePrivacyReport {
        init {
            require(findings.isNotEmpty()) { "Violations must carry at least one finding" }
        }

        override val isClean: Boolean = false
    }
}

/**
 * BKY-SITE-STRUCTURES SS-2 — the firewall between a mode/fixture and a private
 * site.
 *
 * A structure resource (or a captured `site.model.yml`) must carry **no**
 * credential, e-mail, absolute personal path, forbidden brand term, or
 * full-length article. The guard is deterministic, has no network access, and
 * never prints the matched value.
 */
public object SiteStructurePrivacyGuard {
    public const val DEFAULT_MAX_TEXT_LENGTH: Int = 4_000

    private val SECRET_PATTERNS: List<Pair<String, Regex>> =
        listOf(
            "github token" to Regex("""gh[pousr]_[A-Za-z0-9]{20,}"""),
            "google api key" to Regex("""AIza[0-9A-Za-z_-]{30,}"""),
            "openai key" to Regex("""sk-[A-Za-z0-9]{20,}"""),
            "slack token" to Regex("""xox[baprs]-[A-Za-z0-9-]{10,}"""),
            "private key" to Regex("""-----BEGIN [A-Z ]*PRIVATE KEY-----"""),
        )
    private val EMAIL = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val ABSOLUTE_PATH = Regex("""(?:/home/|/Users/|[A-Za-z]:\\Users\\)""")
    private val TEXT_EXTENSIONS =
        setOf("adoc", "asciidoc", "css", "ftl", "html", "js", "json", "md", "properties", "thyme", "txt", "yml", "yaml")

    public fun scan(
        text: String,
        path: String,
        forbiddenTerms: List<String> = emptyList(),
        maxTextLength: Int = DEFAULT_MAX_TEXT_LENGTH,
    ): List<SiteStructurePrivacyFinding> {
        val findings = mutableListOf<SiteStructurePrivacyFinding>()

        SECRET_PATTERNS.forEach { (label, pattern) ->
            if (pattern.containsMatchIn(text)) {
                findings +=
                    SiteStructurePrivacyFinding(
                        kind = SiteStructurePrivacyFinding.Kind.SECRET,
                        path = path,
                        detail = "$label-like credential detected",
                    )
            }
        }
        if (EMAIL.containsMatchIn(text)) {
            findings +=
                SiteStructurePrivacyFinding(
                    kind = SiteStructurePrivacyFinding.Kind.EMAIL,
                    path = path,
                    detail = "e-mail address detected",
                )
        }
        if (ABSOLUTE_PATH.containsMatchIn(text)) {
            findings +=
                SiteStructurePrivacyFinding(
                    kind = SiteStructurePrivacyFinding.Kind.ABSOLUTE_PATH,
                    path = path,
                    detail = "absolute personal path detected",
                )
        }
        forbiddenTerms.filter { it.isNotBlank() }.forEach { term ->
            if (text.contains(term, ignoreCase = true)) {
                findings +=
                    SiteStructurePrivacyFinding(
                        kind = SiteStructurePrivacyFinding.Kind.FORBIDDEN_TERM,
                        path = path,
                        detail = "forbidden term '$term'",
                    )
            }
        }
        if (text.length > maxTextLength) {
            findings +=
                SiteStructurePrivacyFinding(
                    kind = SiteStructurePrivacyFinding.Kind.OVERSIZED_TEXT,
                    path = path,
                    detail = "${text.length} characters > $maxTextLength",
                )
        }
        return findings
    }

    /**
     * Scans every text file under [root] (binary assets are ignored) and
     * reports violations with project-relative paths.
     */
    public fun scanDirectory(
        root: File,
        forbiddenTerms: List<String> = emptyList(),
        maxTextLength: Int = DEFAULT_MAX_TEXT_LENGTH,
    ): SiteStructurePrivacyReport {
        require(root.isDirectory) { "Site structure root is not a directory: ${root.path}" }

        val findings =
            root
                .walkTopDown()
                .filter { it.isFile && isTextFile(it) }
                .flatMap { file ->
                    scan(
                        text = file.readText(),
                        path = file.relativeTo(root).path,
                        forbiddenTerms = forbiddenTerms,
                        maxTextLength = maxTextLength,
                    )
                }.toList()

        return if (findings.isEmpty()) {
            SiteStructurePrivacyReport.Clean
        } else {
            SiteStructurePrivacyReport.Violations(findings)
        }
    }

    private fun isTextFile(file: File): Boolean = file.extension.lowercase() in TEXT_EXTENSIONS
}
