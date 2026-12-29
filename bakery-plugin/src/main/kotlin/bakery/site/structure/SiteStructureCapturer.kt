package bakery.site.structure

import bakery.i18n.model.I18nMode
import java.io.File
import java.util.Properties

/**
 * BKY-SITE-STRUCTURES SS-4 — captures the **structure** of an existing site
 * into a data-free [SiteStructureModel], **without reading content bodies**.
 *
 * It only reads:
 *  - the file tree (directories, template names, content paths) ;
 *  - `jbake.properties` (folders, `template.<type>.file` mappings) ;
 *  - the presence of i18n variant directories and client dictionaries.
 *
 * It never reads content files (no prose), `site.yml` (gitignored secrets) or
 * template bodies. The produced model is validated and scanned by
 * [SiteStructurePrivacyGuard] before being returned.
 */
public object SiteStructureCapturer {
    private val CONTENT_EXTENSIONS = setOf("adoc", "asciidoc", "html", "md")
    private val TEMPLATE_EXTENSIONS = setOf("ftl", "html", "peb", "thyme")
    private val FRAGMENT = Regex(""".*_section$|^hero$|^highlights$""")

    public fun capture(request: SiteStructureCaptureRequest): SiteStructureCaptureResult {
        require(request.siteRoot.isDirectory) { "Site root is not a directory: ${request.siteRoot.path}" }

        val bakeRoot = resolveBakeRoot(request.siteRoot)
        val bakeRootName =
            if (bakeRoot == request.siteRoot) {
                "."
            } else {
                bakeRoot.relativeTo(request.siteRoot).invariantSeparatorsPath
            }
        val properties = loadProperties(bakeRoot)
        val contentName = properties.getProperty("content.folder", "content")
        val templateName = properties.getProperty("template.folder", "templates")
        val assetName = properties.getProperty("asset.folder", "assets")
        val contentDir = bakeRoot.resolve(contentName)
        val templateDir = bakeRoot.resolve(templateName)

        val typeToTemplate = templateMappings(properties)
        val templates = templateNames(templateDir)
        val required = templates.filterNot { isFragment(it) }
        val fragments = templates.filter { isFragment(it) }

        val (i18n, dictionaryPaths) = resolveI18n(request, bakeRoot)
        val capturedSections = captureSections(contentDir, typeToTemplate, request.typeOverrides)
        val sections =
            if (capturedSections.any { it.path.isEmpty() } || "index" !in templates) {
                capturedSections
            } else {
                listOf(SectionSpec("home", "", "page", "index")) + capturedSections
            }
        val notes =
            mutableListOf(
                "captured ${sections.size} section(s) from paths; content bodies were not read",
                "i18n layout: ${i18n.mode.wire} (${i18n.languages.joinToString(",").ifEmpty { "-" }})",
            )
        if (request.typeOverrides.isNotEmpty()) {
            notes += "type overrides: ${request.typeOverrides.toSortedMap()}"
        }

        val model =
            SiteStructureModel(
                mode = request.mode,
                identity =
                    IdentitySpec(
                        name = "{{site.name}}",
                        host = "{{site.host}}",
                        defaultLocale = "{{site.language}}",
                    ),
                i18n =
                    I18nSpec(
                        mode = i18n.mode,
                        source = request.sourceLanguage,
                        languages = i18n.languages,
                        dictionaries = dictionaryPaths,
                    ),
                structure =
                    StructureDirectories(
                        bakeRoot = bakeRootName,
                        content = contentName,
                        templates = templateName,
                        assets = assetName,
                        i18n = "i18n",
                        maquette = "maquette",
                    ),
                sections = sections,
                templates = TemplateSpec(required = required, fragments = fragments),
                guards =
                    GuardSpec(
                        draftExclusion = true,
                        langSwitchReachability = i18n.mode != I18nMode.NONE,
                    ),
            )

        val validation = SiteStructureValidator.validate(model)
        if (validation is SiteStructureValidation.Invalid) {
            return SiteStructureCaptureResult.Rejected(validation.findings, notes)
        }

        val modelText = SiteStructureYaml.serialize(model)
        val privacy =
            SiteStructurePrivacyGuard.scan(
                text = modelText,
                path = "site.model.yml",
                forbiddenTerms = request.forbiddenTerms,
                maxTextLength = Int.MAX_VALUE,
            )
        if (privacy.isNotEmpty()) {
            return SiteStructureCaptureResult.Rejected(
                findings = privacy.map { "${it.kind}: ${it.detail}" },
                notes = notes,
            )
        }

        return SiteStructureCaptureResult.Captured(model, notes)
    }

    private fun resolveBakeRoot(siteRoot: File): File {
        val nested = siteRoot.resolve("jbake")
        return when {
            nested.resolve("jbake.properties").isFile -> nested
            siteRoot.resolve("jbake.properties").isFile -> siteRoot
            nested.isDirectory -> nested
            else -> siteRoot
        }
    }

    private fun loadProperties(bakeRoot: File): Properties {
        val file = bakeRoot.resolve("jbake.properties")
        if (!file.isFile) return Properties()
        return Properties().apply { file.inputStream().use(::load) }
    }

    private fun templateMappings(properties: Properties): Map<String, String> {
        val mappings = mutableMapOf<String, String>()
        properties.stringPropertyNames().forEach { key ->
            if (!key.startsWith("template.") || !key.endsWith(".file")) return@forEach
            val type = key.removePrefix("template.").removeSuffix(".file")
            if (type == "masterindex") return@forEach
            mappings[type] = properties.getProperty(key).substringBeforeLast('.')
        }
        return mappings
    }

    private fun templateNames(templateDir: File): List<String> {
        if (!templateDir.isDirectory) return emptyList()
        return templateDir
            .walkTopDown()
            .filter { it.isFile && it.extension.lowercase() in TEMPLATE_EXTENSIONS }
            .map { it.relativeTo(templateDir).invariantSeparatorsPath.removeSuffix(".${it.extension}") }
            .sorted()
            .toList()
    }

    private fun isFragment(name: String): Boolean = FRAGMENT.matches(name)

    private data class ResolvedI18n(
        val mode: I18nMode,
        val languages: List<String>,
    )

    private fun resolveI18n(
        request: SiteStructureCaptureRequest,
        bakeRoot: File,
    ): Pair<ResolvedI18n, List<String>> {
        val variants =
            bakeRoot
                .resolve("i18n")
                .listFiles()
                .orEmpty()
                .filter { it.isDirectory }
                .map { it.name }
                .sorted()
        val dictionaries = clientDictionaries(request.siteRoot, bakeRoot)

        val mode =
            when {
                variants.isNotEmpty() -> I18nMode.BAKED
                dictionaries.isNotEmpty() -> I18nMode.CLIENT
                else -> I18nMode.NONE
            }
        val languages =
            when (mode) {
                I18nMode.BAKED -> (variants + request.sourceLanguage).distinct()
                I18nMode.CLIENT -> (request.languages + request.sourceLanguage).distinct()
                else -> emptyList()
            }
        val declaredDictionaries = if (mode == I18nMode.CLIENT) dictionaries else emptyList()
        return ResolvedI18n(mode, languages) to declaredDictionaries
    }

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

    private fun captureSections(
        contentDir: File,
        typeToTemplate: Map<String, String>,
        overrides: Map<String, String>,
    ): List<SectionSpec> {
        if (!contentDir.isDirectory) return emptyList()

        val usedIds = mutableSetOf<String>()
        return contentDir
            .walkTopDown()
            .filter { it.isFile && it.extension.lowercase() in CONTENT_EXTENSIONS }
            .sortedBy { it.invariantSeparatorsPath }
            .map { file ->
                val relative = file.relativeTo(contentDir).invariantSeparatorsPath
                val noExtension = relative.substringBeforeLast('.')
                val path = if (noExtension == "index") "" else noExtension
                val type = overrides[path] ?: inferType(path, typeToTemplate)
                val template = typeToTemplate[type] ?: if (path.isEmpty()) "index" else "page"
                val baseId = path.ifEmpty { "home" }.replace('/', '-')
                val id = uniqueId(baseId, usedIds)
                SectionSpec(id = id, path = path, type = type, template = template, content = relative)
            }.toList()
    }

    private fun inferType(
        path: String,
        typeToTemplate: Map<String, String>,
    ): String {
        if (path.isEmpty()) return "page"
        if (path.startsWith("blog/") && "post" in typeToTemplate) return "post"
        if (path in typeToTemplate) return path
        val firstSegment = path.substringBefore('/')
        if (firstSegment in typeToTemplate) return firstSegment
        return "page"
    }

    private fun uniqueId(
        base: String,
        used: MutableSet<String>,
    ): String {
        if (used.add(base)) return base
        var counter = 2
        while (!used.add("$base-$counter")) counter++
        return "$base-$counter"
    }
}
