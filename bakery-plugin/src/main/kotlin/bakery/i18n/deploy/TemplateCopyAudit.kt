package bakery.i18n.deploy

import bakery.i18n.VisibleAttributeExtractor
import bakery.i18n.VisibleTextExtractor
import bakery.i18n.variant.VariantLayout
import java.io.File

/**
 * CHE-DEPLOY-MINCE (US-3) — the template half of the "copy-FR" trap: a text-bearing
 * template byte-identical to its French reference was never translated; a variant
 * template whose prose-bearing attribute or visible text is still the reference
 * value verbatim was only partially translated.
 *
 * Built on the N2 primitives ([VisibleTextExtractor], [VisibleAttributeExtractor]);
 * the policy carries the site's neutral values and machine templates. Ported
 * verbatim from the cheroliv.com deployment contract (S-123).
 */
public object TemplateCopyAudit {
    public fun byteIdentical(
        language: String,
        layout: VariantLayout,
        policy: DeploymentPolicy,
    ): List<DeploymentFinding> {
        val referenceTemplates = layout.referenceTemplates
        if (!referenceTemplates.exists()) return emptyList()
        return templateFiles(referenceTemplates)
            .mapNotNull { reference ->
                val relative = reference.relativeTo(referenceTemplates)
                if (relative.path in policy.machineTemplates) return@mapNotNull null
                val variant = layout.templates(language).resolve(relative)
                val source = reference.readText()
                if (!hasFrenchVisibleText(source)) return@mapNotNull null
                if (!variant.exists() || variant.readText() != source) {
                    null
                } else {
                    DeploymentFinding(DeploymentDefect.UNTRANSLATED_TEMPLATE, "$language/templates/${relative.path}")
                }
            }.toList()
    }

    public fun attributes(
        language: String,
        layout: VariantLayout,
        policy: DeploymentPolicy,
    ): List<DeploymentFinding> {
        val referenceTemplates = layout.referenceTemplates
        if (!referenceTemplates.exists()) return emptyList()
        return templateFiles(referenceTemplates)
            .flatMap { reference ->
                val relative = reference.relativeTo(referenceTemplates)
                val variant = layout.templates(language).resolve(relative)
                if (!variant.exists()) return@flatMap emptyList()

                val referenceValues = VisibleAttributeExtractor.extract(reference.readText())
                if (referenceValues.isEmpty()) return@flatMap emptyList()
                val variantValues = VisibleAttributeExtractor.extract(variant.readText()).toSet()

                referenceValues
                    .filter { it in variantValues && it !in policy.neutralAttributes }
                    .map {
                        DeploymentFinding(
                            DeploymentDefect.UNTRANSLATED_ATTRIBUTE,
                            "$language/templates/${relative.path} → $it",
                        )
                    }
            }.toList()
    }

    public fun visibleText(
        language: String,
        layout: VariantLayout,
        policy: DeploymentPolicy,
    ): List<DeploymentFinding> {
        val referenceTemplates = layout.referenceTemplates
        if (!referenceTemplates.exists()) return emptyList()
        return templateFiles(referenceTemplates)
            .flatMap { reference ->
                val relative = reference.relativeTo(referenceTemplates)
                val variant = layout.templates(language).resolve(relative)
                if (!variant.exists()) return@flatMap emptyList()

                val referenceText = reference.readText()
                val referenceValues =
                    frenchProseRuns(referenceText) + VisibleTextExtractor.extractShortLabels(referenceText)
                if (referenceValues.isEmpty()) return@flatMap emptyList()
                val variantValues = frenchProseRuns(variant.readText()).toSet()

                referenceValues
                    .filter {
                        it in variantValues &&
                            it !in policy.neutralSegments &&
                            (VisibleTextExtractor.isFrenchProse(it) || VisibleTextExtractor.isShortFrenchLabel(it))
                    }.map {
                        DeploymentFinding(
                            DeploymentDefect.UNTRANSLATED_TEXT,
                            "$language/templates/${relative.path} → $it",
                        )
                    }
            }.toList()
    }

    /** True when a template carries translatable French visible text (strip comments/tags). */
    public fun hasFrenchVisibleText(template: String): Boolean {
        val withoutComments = template.replace(Regex("(?s)<!--.*?-->"), " ")
        val withoutTags = withoutComments.replace(Regex("(?s)<[^>]*>"), " ")
        return VisibleTextExtractor.isFrenchProse(withoutTags)
    }

    private fun frenchProseRuns(template: String): List<String> = VisibleTextExtractor.extract(template).filter { VisibleTextExtractor.isFrenchProse(it) }

    private fun templateFiles(dir: File): Sequence<File> = dir.walkTopDown().filter { it.isFile && it.extension == "thyme" }
}
