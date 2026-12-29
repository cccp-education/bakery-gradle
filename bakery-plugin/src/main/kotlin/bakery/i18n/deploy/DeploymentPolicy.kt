package bakery.i18n.deploy

/**
 * CHE-DEPLOY-MINCE (US-1) — the **site data** a deployment audit needs, never the
 * site's stable contract kinds (mapped by the site). Pure value: no I/O.
 *
 * @property supportedLanguages the full language set (reference included).
 * @property referenceLanguage the pivot language (its tree is the reference).
 * @property excludePrefixes subtrees never deployed (e.g. `draft`, `.well-known`).
 * @property neutralAttributes attribute values a translator legitimately leaves
 *   identical (names, brands) — never reported.
 * @property neutralSegments visible text runs legitimately identical across
 *   languages (interface words, brands) — never reported.
 * @property machineTemplates machine-format templates never rendered as a page
 *   (e.g. the RSS `feed.thyme`), whose copy is legitimately byte-identical.
 * @property blogIndexPath the article index page relative path (e.g. `blog.adoc`).
 * @property pageTypeAttribute the JBake type attribute marker (e.g. `:jbake-type:`).
 * @property footerTemplatePath the footer template path carrying the structural marker.
 * @property footerMarker the structural marker a variant footer must keep.
 */
public data class DeploymentPolicy(
    val supportedLanguages: List<String>,
    val referenceLanguage: String,
    val excludePrefixes: List<String>,
    val neutralAttributes: Set<String>,
    val neutralSegments: Set<String>,
    val machineTemplates: Set<String>,
    val blogIndexPath: String,
    val pageTypeAttribute: String,
    val footerTemplatePath: String,
    val footerMarker: String,
) {
    init {
        require(supportedLanguages.isNotEmpty()) { "supportedLanguages must not be empty" }
        require(referenceLanguage.isNotBlank()) { "referenceLanguage must not be blank" }
        require(footerTemplatePath.isNotBlank()) { "footerTemplatePath must not be blank" }
        require(footerMarker.isNotBlank()) { "footerMarker must not be blank" }
        require(blogIndexPath.isNotBlank()) { "blogIndexPath must not be blank" }
    }

    /** The languages to compare against the reference (reference excluded). */
    val targetLanguages: List<String> get() = supportedLanguages.filter { it != referenceLanguage }
}

/** A generic deployment defect, projected to a stable site kind by the consumer. */
public enum class DeploymentDefect(
    /** The stable, lower-case kind the site reports and routes in its tree. */
    public val kind: String,
) {
    MISSING_DIRECTORY("missing-directory"),
    MISSING_VARIANT("missing-variant"),
    MISSING_TEMPLATE("missing-template"),
    STRUCTURAL_DRIFT("structural-drift"),
    UNTRANSLATED_ARTICLE("untranslated-article"),
    MISSING_ARTICLE("missing-article"),
    UNTRANSLATED_TEMPLATE("untranslated-template"),
    UNTRANSLATED_ATTRIBUTE("untranslated-attribute"),
    UNTRANSLATED_TEXT("untranslated-text"),
    UNTRANSLATED_ARTICLE_TEXT("untranslated-article-text"),
    WRONG_HTML_LANG("wrong-html-lang"),
    VARIANT_EMPTY_TITLE("variant-empty-title"),
    VARIANT_MISSING_PAGE_TYPE("variant-missing-page-type"),
}

/**
 * One measured deployment defect. [detail] is the exact, reviewable signal the
 * consumer reports (`"<lang>/<path>"` or `"<lang>/<path> → <value>"`), so the
 * consumer only maps [defect] to its stable kind — behavior stays byte-identical.
 */
public data class DeploymentFinding(
    val defect: DeploymentDefect,
    val detail: String,
)
