package bakery.i18n.audit

import bakery.i18n.variant.VariantLayout
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-SITE-MODELS US-9d-2 — the generic chrome contract: every slot of every
 * template of every language must already carry the native label (the pending
 * list comes from the mirrored applier), a missing language or template is a
 * no-op, and the reported path is report-root relative.
 */
class ChromeContractTest {
    private fun site(
        root: File,
        template: String = "menu.thyme",
        reference: String = "Accueil",
        variants: Map<String, String?> = mapOf("en" to "Home", "ar" to "Accueil"),
    ): File {
        val bake = root.resolve("jbake")
        bake.resolve("templates").mkdirs()
        bake.resolve("templates/$template").writeText(reference)
        variants.forEach { (language, content) ->
            if (content == null) return@forEach
            bake.resolve("i18n/$language/templates").mkdirs()
            bake.resolve("i18n/$language/templates/$template").writeText(content)
        }
        return bake
    }

    private val pending: (String, String, String) -> List<String> = { text, _, language ->
        if (text == "Accueil" && language != "fr") listOf("home") else emptyList()
    }

    @Test
    fun `reports the pending slots per language with a project-relative path`(
        @TempDir root: File,
    ) {
        val bake = site(root)

        val violations =
            ChromeContract.verify(
                layout = VariantLayout(bake),
                languages = listOf("fr", "en", "ar"),
                referenceLanguage = "fr",
                templates = listOf("menu.thyme"),
                reportRoot = root,
                pendingSlots = pending,
            )

        assertThat(violations)
            .containsExactly(ChromeSlotViolation("jbake/i18n/ar/templates/menu.thyme", "home"))
    }

    @Test
    fun `a missing variant directory is skipped`(
        @TempDir root: File,
    ) {
        val bake = site(root, variants = mapOf("en" to "Home"))

        val violations =
            ChromeContract.verify(
                layout = VariantLayout(bake),
                languages = listOf("fr", "en", "ja"),
                referenceLanguage = "fr",
                templates = listOf("menu.thyme"),
                pendingSlots = pending,
            )

        assertThat(violations).isEmpty()
    }

    @Test
    fun `a template a variant does not ship is a no-op`(
        @TempDir root: File,
    ) {
        val bake = site(root)

        val violations =
            ChromeContract.verify(
                layout = VariantLayout(bake),
                languages = listOf("fr", "en"),
                referenceLanguage = "fr",
                templates = listOf("menu.thyme", "tags.thyme"),
                pendingSlots = pending,
            )

        assertThat(violations).isEmpty()
    }
}
