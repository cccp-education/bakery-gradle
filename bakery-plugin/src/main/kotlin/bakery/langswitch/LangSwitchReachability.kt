package bakery.langswitch

import bakery.i18n.variant.VariantDeployability
import bakery.i18n.variant.VariantLayout
import java.io.File

/**
 * CHE-SITE-MODELS US-9f — the languages a variant switcher may *offer*.
 *
 * A switcher entry is a promise: it says "this site exists in that language". Only
 * measuring the labels is not enough — a language offered without a variant
 * directory is a guaranteed 404, and a language offered while its tree misses a
 * reference template is skipped by the bake. The link is dead in both cases.
 *
 * The offered set is therefore the reference plus every **existing, structurally
 * deployable** variant — the exact rule the bake ([VariantDeployability]) and the
 * local serve apply. Reusing it means navigation can never disagree with what is
 * actually deployed.
 *
 * Pure domain: existence checks only, no Gradle, no LLM, no network.
 */
public object LangSwitchReachability {
    public fun offered(
        layout: VariantLayout,
        supported: List<String>,
        referenceLanguage: String,
    ): List<String> {
        val undeployable =
            VariantDeployability
                .undeployableVariants(layout, supported, referenceLanguage)
                .keys

        return supported.filter { language ->
            language == referenceLanguage ||
                (layout.variant(language).isDirectory && language !in undeployable)
        }
    }

    /**
     * The languages a menu offers that are **not** reachable: each of them is a
     * 404 the visitor can click. Empty means every offered link resolves.
     */
    public fun unreachable(
        menu: File,
        offeredLanguages: List<String>,
    ): List<String> {
        if (!menu.exists()) return emptyList()
        val offeredSet = offeredLanguages.toSet()
        return DATA_LANG
            .findAll(menu.readText())
            .map { it.groupValues[1] }
            .filterNot { it in offeredSet }
            .distinct()
            .toList()
    }

    private val DATA_LANG = Regex("""data-lang="([a-z]{2})"""")
}
