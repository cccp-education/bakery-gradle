package bakery.langswitch

import bakery.i18n.variant.VariantLayout
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-SITE-MODELS US-9f — the offered-language rule: reference plus every
 * existing, structurally deployable variant; a menu entry outside that set is a
 * dead link.
 */
class LangSwitchReachabilityTest {
    private fun site(
        root: File,
        variants: Map<String, Set<String>>,
    ): File {
        val bake = root.resolve("jbake")
        bake.resolve("templates").mkdirs()
        bake.resolve("templates/menu.thyme").writeText("<nav></nav>")
        bake.resolve("templates/post.thyme").writeText("<article></article>")
        variants.forEach { (language, templates) ->
            bake.resolve("i18n/$language/templates").mkdirs()
            templates.forEach { bake.resolve("i18n/$language/templates/$it").writeText("x") }
        }
        return bake
    }

    @Test
    fun `offers the reference and the deployable variants only`(
        @TempDir root: File,
    ) {
        val bake =
            site(
                root,
                mapOf(
                    "en" to setOf("menu.thyme", "post.thyme"),
                    "ar" to setOf("menu.thyme"),
                ),
            )

        val offered =
            LangSwitchReachability.offered(
                VariantLayout(bake),
                supported = listOf("fr", "en", "ar", "ja"),
                referenceLanguage = "fr",
            )

        assertThat(offered).containsExactly("fr", "en")
    }

    @Test
    fun `reports the offered language absent from the menu`(
        @TempDir root: File,
    ) {
        val menu = root.resolve("menu.thyme")
        menu.writeText("""<a data-lang="fr"></a><a data-lang="ja"></a>""")

        assertThat(LangSwitchReachability.unreachable(menu, listOf("fr", "en")))
            .containsExactly("ja")
        assertThat(LangSwitchReachability.unreachable(root.resolve("absent.thyme"), listOf("fr")))
            .isEmpty()
    }
}
