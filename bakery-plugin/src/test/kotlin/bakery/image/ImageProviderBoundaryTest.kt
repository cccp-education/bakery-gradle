package bakery.image

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.io.File

class ImageProviderBoundaryTest {
    private val root = File("src/main/kotlin/bakery/image")

    @Test
    fun `http is confined to the provider package`() {
        val offenders =
            root
                .walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .filter { !it.path.replace('\\', '/').contains("/provider/") }
                .filter { it.readText().contains("java.net.http") }
                .toList()

        assertThat(offenders).isEmpty()
    }

    @Test
    fun `the image domain never spawns a process`() {
        val offenders =
            root
                .walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .filter { it.readText().contains("ProcessBuilder") }
                .toList()

        assertThat(offenders).isEmpty()
    }

    @Test
    fun `configuration carries environment variable names and no secret value`() {
        val text = File(root, "ImagesConfig.kt").readText()

        assertThat(text).contains("cloudflareAccountIdEnv", "cloudflareTokenEnv", "geminiApiKeyEnv")
        assertThat(text).doesNotContain("val apiKey:", "val token:", "val secret:")
    }
}
