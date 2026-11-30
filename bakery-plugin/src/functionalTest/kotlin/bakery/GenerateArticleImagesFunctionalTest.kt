package bakery

import com.sun.net.httpserver.HttpServer
import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import javax.imageio.ImageIO

class GenerateArticleImagesFunctionalTest {
    @TempDir
    lateinit var projectDir: File

    private fun runner(vararg arguments: String): GradleRunner =
        GradleRunner
            .create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments(*arguments)

    private fun createProject() {
        projectDir.resolve("settings.gradle.kts").writeText(
            """
            pluginManagement { repositories { gradlePluginPortal(); mavenLocal() } }
            rootProject.name = "images-test"
            """.trimIndent(),
        )
        projectDir.resolve("build.gradle.kts").writeText(
            """
            plugins { id("education.cccp.bakery") }
            bakery {
                configPath = file("site.yml").absolutePath
                images {
                    enabled = true
                    provider = "cloudflare-flux"
                    scope = "homepage"
                }
            }
            """.trimIndent(),
        )
        projectDir.resolve("site/content/blog").mkdirs()
        projectDir.resolve("site/content/blog/a.adoc").writeText(
            """
            = A title
            :summary: Short summary
            :tags: kotlin, gradle

            Body
            """.trimIndent(),
        )
        projectDir.resolve("maquette").mkdirs()
        projectDir.resolve("site.yml").writeText(
            """
            bake:
              srcPath: site
              destDirPath: site
            pushMaquette:
              from: maquette
              to: cvs
            """.trimIndent(),
        )
    }

    private fun pngBase64(): String {
        val image = BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB)
        val out = ByteArrayOutputStream()
        ImageIO.write(image, "png", out)
        return Base64.getEncoder().encodeToString(out.toByteArray())
    }

    private fun stubServer(counter: AtomicInteger): HttpServer {
        val image = pngBase64()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            counter.incrementAndGet()
            val body = """{"success":true,"result":{"image":"$image"}}""".toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        return server
    }

    private fun baseUrl(server: HttpServer): String = "http://127.0.0.1:${server.address.port}"

    @Test
    fun `generates an image skips an unchanged article and honours force`() {
        createProject()
        val counter = AtomicInteger(0)
        val server = stubServer(counter)
        try {
            val url = baseUrl(server)

            val first =
                runner("generateArticleImages", "-Pbakery.images.cloudflareBaseUrl=$url")
                    .withEnvironment(System.getenv() + CLOUDFLARE_ENV)
                    .build()
            assertThat(first.output).contains("generated=1")
            assertThat(projectDir.resolve("site/assets/og-images/fr/blog/a.png")).isFile()
            assertThat(projectDir.resolve("build/bakery/article-images/manifest.json")).isFile()
            assertThat(counter.get()).isEqualTo(1)

            val second =
                runner("generateArticleImages", "-Pbakery.images.cloudflareBaseUrl=$url")
                    .withEnvironment(System.getenv() + CLOUDFLARE_ENV)
                    .build()
            assertThat(second.output).contains("skipped=1")
            assertThat(counter.get()).isEqualTo(1)

            val forced =
                runner(
                    "generateArticleImages",
                    "-Pbakery.images.cloudflareBaseUrl=$url",
                    "-Pbakery.images.force=true",
                ).withEnvironment(System.getenv() + CLOUDFLARE_ENV)
                    .build()
            assertThat(forced.output).contains("generated=1")
            assertThat(counter.get()).isEqualTo(2)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `missing credentials keep the placeholder without failing`() {
        createProject()
        val counter = AtomicInteger(0)
        val server = stubServer(counter)
        try {
            val result =
                runner("generateArticleImages", "-Pbakery.images.cloudflareBaseUrl=${baseUrl(server)}")
                    .withEnvironment(
                        System.getenv().filterKeys { it != "CLOUDFLARE_ACCOUNT_ID" && it != "CLOUDFLARE_API_TOKEN" },
                    ).build()

            assertThat(result.output).contains("fallback=1")
            assertThat(projectDir.resolve("site/assets/og-images/fr/blog/a.png")).doesNotExist()
            assertThat(counter.get()).isZero()
        } finally {
            server.stop(0)
        }
    }

    private companion object {
        val CLOUDFLARE_ENV = mapOf("CLOUDFLARE_ACCOUNT_ID" to "account", "CLOUDFLARE_API_TOKEN" to "token")
    }
}
