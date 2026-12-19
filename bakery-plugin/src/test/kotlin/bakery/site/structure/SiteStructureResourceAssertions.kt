package bakery.site.structure

import org.assertj.core.api.Assertions.assertThat
import java.io.File

/**
 * BKY-SITE-STRUCTURES SS-2/SS-3 — shared assertions for a structure-resource
 * fixture (`site-personal-brand`, `site-pos`, ...). Two consumers justify the
 * helper (factorisation threshold 2).
 */
internal object SiteStructureResourceAssertions {
    fun assertTemplates(
        root: File,
        model: SiteStructureModel,
    ) {
        (model.templates.required + model.templates.fragments).forEach { name ->
            assertThat(root.resolve("templates/$name.thyme"))
                .describedAs("template %s", name)
                .exists()
        }
    }

    fun assertContent(
        root: File,
        model: SiteStructureModel,
    ) {
        model.sections.mapNotNull { it.content }.forEach { content ->
            assertThat(root.resolve("content/$content"))
                .describedAs("content %s", content)
                .exists()
        }
    }

    fun assertDictionaries(
        root: File,
        model: SiteStructureModel,
    ) {
        model.i18n.dictionaries.forEach { dictionary ->
            assertThat(root.resolve(dictionary))
                .describedAs("dictionary %s", dictionary)
                .exists()
        }
    }

    fun assertNoLeak(
        root: File,
        forbiddenTerms: List<String>,
    ) {
        // S-348: a structure model/contract is not prose. Production
        // (`SiteStructureVerifier`/`SiteStructureCapturer`) already ignores the
        // text-length budget; a complete `pos:` contract legitimately exceeds
        // `DEFAULT_MAX_TEXT_LENGTH`. Secrets, e-mails and forbidden terms stay
        // guarded.
        val report =
            SiteStructurePrivacyGuard.scanDirectory(
                root = root,
                forbiddenTerms = forbiddenTerms,
                maxTextLength = Int.MAX_VALUE,
            )

        assertThat(report)
            .describedAs("privacy findings: %s", report)
            .isEqualTo(SiteStructurePrivacyReport.Clean)
    }
}
