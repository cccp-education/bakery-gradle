package bakery.site.structure

import bakery.i18n.model.I18nMode

/**
 * BKY-SITE-STRUCTURES SS-1 — validates a [SiteStructureModel] before any file
 * is read or written.
 *
 * The validator is pure: it accumulates findings instead of failing fast, so a
 * maintainer sees every contract violation in one run. It checks the model
 * itself (schema, identity placeholders, sections, templates, slots, guards,
 * sub-site) and never the site content (that is `verifySiteStructure`).
 */
public object SiteStructureValidator {
    private val SLUG = Regex("[a-z0-9][a-z0-9-]*")
    private val LOCALE = Regex("[a-z]{2}")
    private val RESERVED_DIRS =
        setOf("content", "templates", "assets", "i18n", "maquette", "jbake", "build", "site.yml")

    public fun validate(model: SiteStructureModel): SiteStructureValidation {
        val findings = mutableListOf<String>()

        validateSchema(model, findings)
        validateIdentity(model.identity, findings)
        validateI18n(model.i18n, findings)
        validateDirectories(model.structure, findings)
        validateSections(model.sections, findings)
        validateTemplates(model.templates, findings)
        validateChrome(model.chrome, findings)
        validateGuards(model.i18n, model.guards, findings)
        validateSubsite(model, findings)

        return if (findings.isEmpty()) {
            SiteStructureValidation.Valid
        } else {
            SiteStructureValidation.Invalid(findings)
        }
    }

    private fun validateSchema(
        model: SiteStructureModel,
        findings: MutableList<String>,
    ) {
        if (model.schemaVersion != SiteStructureModel.SCHEMA_VERSION) {
            findings +=
                "schema.version: expected ${SiteStructureModel.SCHEMA_VERSION}, " +
                "was ${model.schemaVersion}"
        }
    }

    private fun validateIdentity(
        identity: IdentitySpec,
        findings: MutableList<String>,
    ) {
        if (identity.name.isBlank()) findings += "identity.name: must not be blank"
        if (identity.host.isBlank()) findings += "identity.host: must not be blank"
        if (identity.defaultLocale.isBlank()) {
            findings += "identity.defaultLocale: must not be blank"
        } else if (!isPlaceholder(identity.defaultLocale) && !LOCALE.matches(identity.defaultLocale)) {
            findings += "identity.defaultLocale: expected a two-letter code or a {{placeholder}}"
        }
    }

    private fun validateI18n(
        i18n: I18nSpec,
        findings: MutableList<String>,
    ) {
        if (!LOCALE.matches(i18n.source)) {
            findings += "i18n.source: expected a two-letter code, was '${i18n.source}'"
        }
        if (i18n.languages.toSet().size != i18n.languages.size) {
            findings += "i18n.languages: must not contain duplicates"
        }
        i18n.languages.filterNot { LOCALE.matches(it) }.forEach {
            findings += "i18n.languages: '$it' is not a two-letter code"
        }
        if (i18n.mode == I18nMode.NONE && i18n.languages.isNotEmpty()) {
            findings += "i18n.languages: must be empty when i18n.mode=none"
        }
        if (i18n.mode != I18nMode.NONE && i18n.mode != I18nMode.AUTO && i18n.languages.isEmpty()) {
            findings += "i18n.languages: must list the languages for i18n.mode=${i18n.mode.wire}"
        }
        if (i18n.languages.isNotEmpty() && i18n.source !in i18n.languages) {
            findings += "i18n.source: '${i18n.source}' must belong to i18n.languages"
        }
        if (i18n.mode == I18nMode.CLIENT && i18n.dictionaries.isEmpty()) {
            findings += "i18n.dictionaries: must list at least one dictionary for i18n.mode=client"
        }
        if (i18n.mode != I18nMode.CLIENT && i18n.dictionaries.isNotEmpty()) {
            findings += "i18n.dictionaries: only i18n.mode=client declares dictionaries"
        }
        i18n.dictionaries.forEach { dictionary ->
            if (dictionary.isBlank()) {
                findings += "i18n.dictionaries: entries must not be blank"
            } else if (!isSafeRelativePath(dictionary)) {
                findings += "i18n.dictionaries: '$dictionary' must be relative without '..'"
            } else if (!dictionary.endsWith(".js")) {
                findings += "i18n.dictionaries: '$dictionary' must be a .js file"
            }
        }
        if (i18n.dictionaries.toSet().size != i18n.dictionaries.size) {
            findings += "i18n.dictionaries: must not contain duplicates"
        }
    }

    private fun validateDirectories(
        structure: StructureDirectories,
        findings: MutableList<String>,
    ) {
        val dirs =
            listOf(
                "structure.bakeRoot" to structure.bakeRoot,
                "structure.content" to structure.content,
                "structure.templates" to structure.templates,
                "structure.assets" to structure.assets,
                "structure.i18n" to structure.i18n,
                "structure.maquette" to structure.maquette,
            )
        dirs.forEach { (name, path) ->
            if (path.isBlank()) {
                findings += "$name: must not be blank"
            } else if (!isSafeRelativePath(path)) {
                findings += "$name: '$path' must be a relative path without '..'"
            }
        }
        val distinct = dirs.map { it.second }.filter { it.isNotBlank() }
        if (distinct.toSet().size != distinct.size) {
            findings += "structure.*: directories must be distinct"
        }
        val toc = structure.tocTitleLabels
        if (toc.isNotBlank() && !isSafeRelativePath(toc)) {
            findings += "structure.tocTitleLabels: '$toc' must be a relative path without '..'"
        }
    }

    private fun validateSections(
        sections: List<SectionSpec>,
        findings: MutableList<String>,
    ) {
        if (sections.isEmpty()) findings += "sections: must not be empty"

        val duplicateIds = sections.groupBy { it.id }.filterValues { it.size > 1 }.keys
        duplicateIds.forEach { findings += "sections: duplicate id '$it'" }

        val duplicatePaths = sections.groupBy { it.path }.filterValues { it.size > 1 }.keys
        duplicatePaths.forEach { findings += "sections: duplicate path '$it'" }

        sections.forEach { section ->
            if (section.id.isBlank()) findings += "sections: id must not be blank"
            if (section.type.isBlank()) findings += "sections[${section.id}]: type must not be blank"
            if (section.template.isBlank()) findings += "sections[${section.id}]: template must not be blank"
            if (section.path.isNotEmpty() && !isSafeRelativePath(section.path)) {
                findings += "sections[${section.id}]: path '${section.path}' must be relative without '..'"
            }
            section.content?.let { content ->
                if (content.isBlank()) {
                    findings += "sections[${section.id}]: content must not be blank when declared"
                } else if (!isSafeRelativePath(content)) {
                    findings += "sections[${section.id}]: content '$content' must be relative without '..'"
                }
            }
        }
    }

    private fun validateTemplates(
        templates: TemplateSpec,
        findings: MutableList<String>,
    ) {
        if (templates.required.isEmpty()) findings += "templates.required: must not be empty"
        if (templates.required.any { it.isBlank() }) {
            findings += "templates.required: entries must not be blank"
        }
        if (templates.required.toSet().size != templates.required.size) {
            findings += "templates.required: must not contain duplicates"
        }
        if (templates.fragments.any { it.isBlank() }) {
            findings += "templates.fragments: entries must not be blank"
        }
        if (templates.fragments.toSet().size != templates.fragments.size) {
            findings += "templates.fragments: must not contain duplicates"
        }
    }

    private fun validateChrome(
        chrome: ChromeSpec,
        findings: MutableList<String>,
    ) {
        chrome.slots.forEach { (slot, declaration) ->
            if (slot.isBlank()) findings += "chrome.slots: slot name must not be blank"
            if (declaration.keys.any { it.isBlank() }) {
                findings += "chrome.slots[$slot]: keys must not be blank"
            }
            if (declaration.keys.toSet().size != declaration.keys.size) {
                findings += "chrome.slots[$slot]: keys must not contain duplicates"
            }
        }
    }

    private fun validateGuards(
        i18n: I18nSpec,
        guards: GuardSpec,
        findings: MutableList<String>,
    ) {
        if (i18n.mode == I18nMode.NONE &&
            (guards.languageCoverage || guards.referenceLanguage || guards.langSwitchReachability)
        ) {
            findings += "guards: language/reference/langSwitch guards require a multilingual i18n.mode"
        }
    }

    private fun validateSubsite(
        model: SiteStructureModel,
        findings: MutableList<String>,
    ) {
        val subsite = model.subsite ?: return
        if (subsite.id.isBlank()) findings += "subsite.id: must not be blank"
        if (!SLUG.matches(subsite.mount)) {
            findings += "subsite.mount: '${subsite.mount}' must be a kebab-case slug"
        }
        if (subsite.mount in RESERVED_DIRS) {
            findings += "subsite.mount: '${subsite.mount}' collides with a reserved directory"
        }
        if (subsite.parent != SiteStructureMode.SOFTWARE_LIB) {
            findings += "subsite.parent: only software-lib hosts sub-sites, was '${subsite.parent.wire}'"
        }
        if (model.mode != subsite.parent) {
            findings +=
                "subsite.parent: '${subsite.parent.wire}' must equal the model mode " +
                "'${model.mode.wire}'"
        }
    }

    private fun isPlaceholder(value: String): Boolean = value.startsWith("{{") && value.endsWith("}}")

    private fun isSafeRelativePath(path: String): Boolean =
        !path.startsWith("/") &&
            !path.contains("\\") &&
            path.split('/').none { it == ".." }
}
