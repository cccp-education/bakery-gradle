package bakery.langswitch

import bakery.i18n.variant.VariantLayout
import java.io.File

/**
 * CHE-I18N-COVERAGE US-3 — the read-only reachability contract of the language
 * switcher, extracted from cheroliv.com.
 *
 * Two bounds: every offered `data-lang` must resolve to a deployable variant
 * (no dead link), and every reachable language must be offered (no hidden
 * language). The partial corpus is a legitimate state, so a language with no
 * variant carries no menu obligation.
 */
public object LangSwitchReachabilityAudit {
    public enum class Defect(
        public val kind: String,
    ) {
        MISSING_MENU("missing-menu"),
        UNREACHABLE_LANGUAGE("unreachable-language"),
        MISSING_LANGUAGE("missing-language"),
    }

    public data class Violation(
        val defect: Defect,
        val detail: String,
    )

    public fun audit(
        layout: VariantLayout,
        supported: List<String>,
        referenceLanguage: String,
        menuTemplate: String = "menu.thyme",
    ): List<Violation> {
        val violations = mutableListOf<Violation>()
        val referenceMenu = layout.referenceTemplates.resolve(menuTemplate)
        if (!referenceMenu.exists()) {
            return listOf(Violation(Defect.MISSING_MENU, "${layout.bakeRoot.name}/$menuTemplate"))
        }

        val reachable =
            LangSwitchReachability
                .offered(layout, supported, referenceLanguage)
                .toSet()

        violations += switcherViolations(referenceMenu, "${layout.bakeRoot.name}/$menuTemplate", reachable)

        supported
            .filter { it != referenceLanguage }
            .filter { it in reachable }
            .forEach { language ->
                val menu = layout.templates(language).resolve(menuTemplate)
                val label = "${layout.bakeRoot.name}/i18n/$language/$menuTemplate"
                if (!menu.exists()) {
                    violations += Violation(Defect.MISSING_MENU, label)
                } else {
                    violations += switcherViolations(menu, label, reachable)
                }
            }

        return violations
    }

    public fun languagesOffered(menuFile: File): Set<String> =
        DATA_LANG_PATTERN
            .findAll(menuFile.readText())
            .map { it.groupValues[1] }
            .toSet()

    private fun switcherViolations(
        menu: File,
        label: String,
        reachable: Set<String>,
    ): List<Violation> {
        val offered = languagesOffered(menu)
        val deadLinks =
            offered
                .filterNot { it in reachable }
                .map { Violation(Defect.UNREACHABLE_LANGUAGE, "$label → $it") }
        val hidden =
            reachable
                .filterNot { it in offered }
                .sorted()
                .map { Violation(Defect.MISSING_LANGUAGE, "$label → $it") }
        return deadLinks + hidden
    }

    private val DATA_LANG_PATTERN = Regex("""data-lang="([a-z]{2})"""")
}
