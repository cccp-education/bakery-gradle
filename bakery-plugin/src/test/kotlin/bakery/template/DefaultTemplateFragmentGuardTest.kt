package bakery.template

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.text.Charsets.UTF_8

/**
 * S-288 — every template shipped by `generateSite` must name its sibling
 * fragments with the Thymeleaf suffix (`.thyme`).
 *
 * JBake's Thymeleaf resolver takes the template name verbatim: `~{footer.thyme
 * ::footer}` resolves, `~{newsletter-form :: newsletter-form}` builds a path to
 * `templates/newsletter-form` and fails the bake with `FileNotFoundException`.
 * Unit tests never saw it because TestKit uses the classes directory, where the
 * fragment files sit next to the caller; the published plugin always gets a
 * `jar:` URL and the default templates are what a scaffolded site receives.
 */
class DefaultTemplateFragmentGuardTest {
    private val fragmentAttribute = Regex("""th:(?:replace|insert)="([^"]*)"""")
    private val defaultTemplateTrees = listOf("site", "site-basic")

    @Test
    fun `every sibling fragment reference carries the thymeleaf suffix`() {
        val offenders = mutableListOf<String>()

        for (tree in defaultTemplateTrees) {
            val directory = templateDirectory(tree)
            directory
                .listFiles { file -> file.isFile && file.extension == "thyme" }
                .orEmpty()
                .sortedBy { it.name }
                .forEach { file ->
                    file.readLines(UTF_8).forEachIndexed { index, line ->
                        fragmentAttribute.findAll(line).forEach { match ->
                            val template = referencedTemplate(match.groupValues[1])
                            if (template != null && !template.endsWith(".thyme")) {
                                offenders += "${file.name}:${index + 1} -> $template"
                            }
                        }
                    }
                }
        }

        assertThat(offenders)
            .withFailMessage(
                "Default templates reference sibling fragments without the .thyme suffix: %s",
                offenders,
            ).isEmpty()
    }

    private fun templateDirectory(tree: String): File {
        val url =
            requireNotNull(javaClass.getResource("/$tree/templates")) {
                "Default template tree not found on the test classpath: /$tree/templates"
            }
        return File(url.toURI())
    }

    private fun referencedTemplate(attributeValue: String): String? {
        val expression =
            attributeValue
                .trim()
                .removePrefix("~{")
                .removeSuffix("}")
                .trim()

        if (expression.startsWith("::")) return null

        val template = expression.substringBefore("::").trim()
        return template.ifEmpty { null }
    }
}
