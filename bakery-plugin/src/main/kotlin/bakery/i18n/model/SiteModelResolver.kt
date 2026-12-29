package bakery.i18n.model

import java.io.File

/**
 * CHE-SITE-MODELS US-9b — resolves the [SiteModel] of a site from its declared
 * [I18nSettings] and its filesystem, without changing any behaviour.
 *
 * The rule is deliberately strict at the boundaries:
 *
 *  - [I18nMode.AUTO] (default) maps the **detected layout** to a mode, so every
 *    existing site keeps working without configuration;
 *  - an explicit mode must match the layout — a site that declares `baked` with
 *    no `{bake}/i18n/{lang}` tree is a configuration error, never a silent
 *    fallback (the same discipline as the deployment guards).
 *
 * Pure domain: filesystem probes only, no Gradle, no LLM.
 */
public object SiteModelResolver {
    private val DICTIONARY_DIRS = listOf("maquette/js", "jbake/assets/js", "assets/js")

    /**
     * The client dictionaries found by convention, project-relative:
     * `i18n*.js` under `maquette/js`, `{bake}/assets/js` or `assets/js`
     * (`i18n.js`, `i18n-content.js`, `i18n-extra-langs.js`).
     */
    public fun defaultDictionaryCandidates(projectDir: File): List<File> =
        DICTIONARY_DIRS
            .flatMap { dir ->
                val entries = projectDir.resolve(dir).listFiles()
                val files = if (entries == null) emptyList() else entries.toList()
                files.filter { it.isFile && isDictionary(it.name) }
            }.sortedBy { it.path }

    /** The structural layout of the tree: variants win over dictionaries. */
    public fun detectLayout(
        bakeRoot: File,
        dictionaries: List<File>,
    ): SiteLayout {
        val hasVariants =
            bakeRoot
                .resolve("i18n")
                .listFiles()
                .orEmpty()
                .any { it.isDirectory }
        return when {
            hasVariants -> SiteLayout.VARIANTS
            dictionaries.isNotEmpty() -> SiteLayout.SINGLE_TREE
            else -> SiteLayout.NONE
        }
    }

    /**
     * Resolves the model, or fails with an actionable message when the declared
     * mode contradicts the tree. [supportedLanguages] is the fallback language
     * set (N0 catalogue); [projectDir] anchors the project-relative dictionary
     * declarations.
     */
    public fun resolve(
        settings: I18nSettings,
        projectDir: File,
        bakeRoot: File,
        supportedLanguages: List<String>,
    ): SiteModel {
        require(settings.sourceLanguage.length == 2) {
            "i18n.sourceLanguage must be a two-letter code, was '${settings.sourceLanguage}'"
        }

        val dictionaries = resolveDictionaries(settings, projectDir)
        val layout = detectLayout(bakeRoot, dictionaries)
        val mode =
            when (settings.mode) {
                I18nMode.AUTO ->
                    when (layout) {
                        SiteLayout.VARIANTS -> I18nMode.BAKED
                        SiteLayout.SINGLE_TREE -> I18nMode.CLIENT
                        SiteLayout.NONE -> I18nMode.NONE
                    }
                I18nMode.BAKED -> {
                    require(layout == SiteLayout.VARIANTS) {
                        "i18n.mode=baked requires a '{bake}/i18n/{lang}/' variant tree, none found under " +
                            "'${bakeRoot.absolutePath}' (use mode=auto or remove the variants setting)"
                    }
                    I18nMode.BAKED
                }
                I18nMode.CLIENT -> {
                    require(layout == SiteLayout.SINGLE_TREE) {
                        "i18n.mode=client requires client dictionaries, none found " +
                            "(expected i18n*.js under maquette/js, assets/js or declare i18n.dictionaries)"
                    }
                    I18nMode.CLIENT
                }
                I18nMode.NONE ->
                    require(layout == SiteLayout.NONE) {
                        "i18n.mode=none contradicts the tree ($layout detected under '${bakeRoot.absolutePath}'); " +
                            "use mode=auto|baked|client"
                    }.let { I18nMode.NONE }
            }

        val languages = settings.languages.ifEmpty { supportedLanguages }
        return SiteModel(
            mode = mode,
            layout = layout,
            sourceLanguage = settings.sourceLanguage,
            languages = languages,
            dictionaries =
                if (mode == I18nMode.CLIENT) {
                    dictionaries.map { it.relativeToOrSelf(projectDir).path }
                } else {
                    emptyList()
                },
        )
    }

    private fun resolveDictionaries(
        settings: I18nSettings,
        projectDir: File,
    ): List<File> {
        if (settings.dictionaries.isEmpty()) return defaultDictionaryCandidates(projectDir)
        val declared = settings.dictionaries.map { projectDir.resolve(it) }
        val missing = declared.filterNot { it.isFile }
        require(missing.isEmpty()) {
            "i18n.dictionaries declares missing file(s): ${missing.joinToString(", ") { it.path }}"
        }
        return declared.sortedBy { it.path }
    }

    private fun isDictionary(name: String): Boolean = name.startsWith("i18n") && name.endsWith(".js")
}
