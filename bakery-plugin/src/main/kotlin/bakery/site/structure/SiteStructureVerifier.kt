package bakery.site.structure

import bakery.i18n.model.I18nMode
import bakery.site.appearance.AppearanceDataAudit
import java.io.File

/**
 * BKY-SITE-STRUCTURES SS-5 — verifies that a site tree honours its
 * [SiteStructureModel] and that the model itself is privacy-clean.
 *
 * The verifier is the **guarantor** of a structure mode: it checks the model
 * contract (through [SiteStructureValidator]), the required directories,
 * templates and content files, the i18n layout (baked variants or client
 * dictionaries), the home section and the sub-site mount. It never reads a
 * content body: existence is enough.
 */
public object SiteStructureVerifier {
    private val TEMPLATE_EXTENSIONS = listOf("thyme", "html", "ftl", "peb")

    public fun verify(
        model: SiteStructureModel,
        siteRoot: File,
        forbiddenTerms: List<String> = emptyList(),
    ): SiteStructureVerification {
        require(siteRoot.isDirectory) { "Site root is not a directory: ${siteRoot.path}" }

        val findings = mutableListOf<String>()
        val validation = SiteStructureValidator.validate(model)
        if (validation is SiteStructureValidation.Invalid) {
            findings += validation.findings
        }

        val bakeRoot =
            if (model.structure.bakeRoot == ".") {
                siteRoot
            } else {
                siteRoot.resolve(model.structure.bakeRoot)
            }
        if (!bakeRoot.isDirectory) {
            findings += "structure.bakeRoot: '${model.structure.bakeRoot}' is not a directory"
            return verdict(findings)
        }

        val contentDir = bakeRoot.resolve(model.structure.content)
        val templatesDir = bakeRoot.resolve(model.structure.templates)
        val assetsDir = bakeRoot.resolve(model.structure.assets)
        if (!contentDir.isDirectory) findings += "structure.content: '${model.structure.content}' is not a directory"
        if (!templatesDir.isDirectory) findings += "structure.templates: '${model.structure.templates}' is not a directory"
        if (!assetsDir.isDirectory) findings += "structure.assets: '${model.structure.assets}' is not a directory"

        if (templatesDir.isDirectory) {
            (model.templates.required + model.templates.fragments).forEach { name ->
                if (findTemplate(templatesDir, name) == null) {
                    findings += "templates: '$name' is declared but no matching template file exists"
                }
            }
            model.sections.forEach { section ->
                if (findTemplate(templatesDir, section.template) == null) {
                    findings += "sections[${section.id}]: template '${section.template}' does not exist"
                }
            }
        }

        if (contentDir.isDirectory) {
            model.sections.mapNotNull { it.content }.forEach { content ->
                if (!contentDir.resolve(content).isFile) {
                    findings += "sections: content '$content' does not exist"
                }
            }
        }

        if (model.sections.none { it.path.isEmpty() }) {
            findings += "sections: no home section (path \"\")"
        }

        findings += verifyI18n(model, siteRoot, bakeRoot)
        verifySubsite(model, findings)
        findings += AppearanceDataAudit.audit(model, siteRoot)
        findings += AppearanceDataAudit.tocTitleLabelFindings(model, siteRoot)
        findings += privacyFindings(model, forbiddenTerms)

        return verdict(findings)
    }

    private fun verifyI18n(
        model: SiteStructureModel,
        siteRoot: File,
        bakeRoot: File,
    ): List<String> {
        val findings = mutableListOf<String>()
        val i18nDir = bakeRoot.resolve(model.structure.i18n)
        val i18nFiles = i18nDir.listFiles() ?: emptyArray()
        val variants = mutableListOf<String>()
        i18nFiles.filter { it.isDirectory }.forEach { variants += it.name }
        variants.sort()
        val dictionaries = clientDictionaries(siteRoot, bakeRoot)

        when (model.i18n.mode) {
            I18nMode.BAKED -> {
                // The source language is the reference tree (`bakeRoot/content`), never
                // a `i18n/<source>/` variant: only the target languages own a variant dir.
                model.i18n.languages.filter { it != model.i18n.source }.forEach { language ->
                    if (!i18nDir.resolve(language).isDirectory) {
                        findings += "i18n: missing variant directory '${model.structure.i18n}/$language'"
                    }
                }
            }
            I18nMode.CLIENT -> {
                model.i18n.dictionaries.forEach { dictionary ->
                    if (!siteRoot.resolve(dictionary).isFile) {
                        findings += "i18n: dictionary '$dictionary' does not exist"
                    }
                }
            }
            I18nMode.NONE -> {
                if (variants.isNotEmpty()) {
                    findings += "i18n: mode=none contradicts the variant tree (${variants.joinToString(", ")})"
                }
                if (dictionaries.isNotEmpty()) {
                    findings += "i18n: mode=none contradicts client dictionaries (${dictionaries.joinToString(", ")})"
                }
            }
            I18nMode.AUTO -> Unit
        }
        return findings
    }

    private fun verifySubsite(
        model: SiteStructureModel,
        findings: MutableList<String>,
    ) {
        val subsite = model.subsite ?: return
        val collision =
            model.sections.any { section ->
                section.path == subsite.mount || section.path.startsWith("${subsite.mount}/")
            }
        if (collision) {
            findings += "subsite.mount: '${subsite.mount}' collides with a section path"
        }
    }

    private fun privacyFindings(
        model: SiteStructureModel,
        forbiddenTerms: List<String>,
    ): List<String> {
        val modelText = SiteStructureYaml.serialize(model)
        return SiteStructurePrivacyGuard
            .scan(
                text = modelText,
                path = "site.model.yml",
                forbiddenTerms = forbiddenTerms,
                maxTextLength = Int.MAX_VALUE,
            ).map { "${it.kind}: ${it.detail}" }
    }

    private fun findTemplate(
        templatesDir: File,
        name: String,
    ): File? =
        TEMPLATE_EXTENSIONS
            .asSequence()
            .map { templatesDir.resolve("$name.$it") }
            .firstOrNull { it.isFile }

    private fun clientDictionaries(
        siteRoot: File,
        bakeRoot: File,
    ): List<String> {
        val directories =
            listOf(
                siteRoot.resolve("maquette/js"),
                siteRoot.resolve("assets/js"),
                bakeRoot.resolve("assets/js"),
            )
        val found = mutableListOf<String>()
        directories.filter { it.isDirectory }.forEach { dir ->
            val files = dir.listFiles() ?: emptyArray()
            files.forEach { file ->
                if (file.isFile && file.name.startsWith("i18n") && file.name.endsWith(".js")) {
                    found += file.relativeTo(siteRoot).invariantSeparatorsPath
                }
            }
        }
        return found.distinct().sorted()
    }

    private fun verdict(findings: List<String>): SiteStructureVerification =
        if (findings.isEmpty()) {
            SiteStructureVerification.Valid
        } else {
            SiteStructureVerification.Invalid(findings)
        }
}
