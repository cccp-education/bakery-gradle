package bakery

import bakery.i18n.model.I18nMode
import bakery.i18n.model.SiteLayout
import com.fasterxml.jackson.module.kotlin.readValue
import org.assertj.core.api.Assertions.assertThat
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * US-61a — Tests unitaires pour [VerifyConfigurationMappingTask].
 *
 * Valide le parsing YAML, le masquage des secrets, et les erreurs
 * de configuration.
 */
class VerifyConfigurationMappingTaskTest {
    @TempDir
    lateinit var tempDir: File

    private fun createTask(): VerifyConfigurationMappingTask {
        val project =
            ProjectBuilder
                .builder()
                .withProjectDir(tempDir)
                .withName("test-verify-mapping")
                .build()
        project.pluginManager.apply("java-base")
        return project.tasks
            .register(
                "verifyConfigurationMapping",
                VerifyConfigurationMappingTask::class.java,
            ).get()
    }

    private fun writeValidSiteYml(file: File) {
        file.writeText(
            """
            bake:
              srcPath: "site"
              destDirPath: "build/bake"
              cname: "test.example.com"
            pushPage:
              from: "site"
              to: "cvs"
              repo:
                name: "test-site"
                repository: "https://github.com/user/repo.git"
                credentials:
                  username: "user"
                  password: "secret-token-42"
              branch: "main"
              message: "Deploy test"
            pushMaquette:
              from: "maquette"
              to: "cvs"
              repo:
                name: "test-maquette"
                repository: "https://github.com/user/maquette.git"
                credentials:
                  username: "user"
                  password: "another-secret"
              branch: "main"
              message: "Deploy maquette"
            firebase:
              project:
                projectId: "test-project"
                apiKey: "AIzaSy-test-api-key"
              firestore:
                contacts:
                  name: "contacts"
                  fields:
                    - name: "name"
                      type: "string"
                  rulesEnabled: false
                messages:
                  name: "messages"
                  fields:
                    - name: "body"
                      type: "string"
                  rulesEnabled: false
              callable:
                name: "handleContact"
                params:
                  - name: "p_name"
                    type: "string"
            firebaseAuth:
              apiKey: "AIzaSy-auth-api-key"
              authDomain: "test-project.firebaseapp.com"
              projectId: "test-project"
            """.trimIndent(),
        )
    }

    private fun writeSiteYmlWithFirebaseAuth(file: File) {
        file.writeText(
            """
            bake:
              srcPath: "site"
              destDirPath: "build/bake"
            pushPage:
              from: "site"
              to: "cvs"
              repo:
                name: "test-site"
                repository: "https://github.com/user/repo.git"
                credentials:
                  username: "user"
                  password: "secret"
              branch: "main"
              message: "Deploy test"
            pushMaquette:
              from: "maquette"
              to: "cvs"
              repo:
                name: "test-maquette"
                repository: "https://github.com/user/maquette.git"
                credentials:
                  username: "user"
                  password: "secret2"
              branch: "main"
              message: "Deploy maquette"
            firebaseAuth:
              apiKey: "AIzaSy-auth-api-key"
              authDomain: "test-project.firebaseapp.com"
              projectId: "test-project"
            """.trimIndent(),
        )
    }

    @Nested
    inner class ValidConfigurationTest {
        @Test
        fun `task reads valid site yml and produces masked config summary`() {
            val siteYml = tempDir.resolve("site.yml")
            writeValidSiteYml(siteYml)

            val task = createTask()
            val summary =
                task.buildMaskedSummary(
                    FileSystemManager.yamlMapper.readValue(siteYml),
                )

            assertThat(summary).contains("srcPath=site")
            assertThat(summary).contains("destDirPath=build/bake")
            assertThat(summary).contains("cname=test.example.com")
            assertThat(summary).contains("repo=test-site")
            assertThat(summary).contains("branch=main")
        }

        @Test
        fun `task masks credentials password in output`() {
            val siteYml = tempDir.resolve("site.yml")
            writeValidSiteYml(siteYml)

            val task = createTask()
            val summary =
                task.buildMaskedSummary(
                    FileSystemManager.yamlMapper.readValue(siteYml),
                )

            assertThat(summary).contains("credentials.password=***")
            assertThat(summary).doesNotContain("secret-token-42")
        }

        @Test
        fun `task masks firebase apiKey with first and last 4 chars`() {
            val siteYml = tempDir.resolve("site.yml")
            writeValidSiteYml(siteYml)

            val task = createTask()
            val summary =
                task.buildMaskedSummary(
                    FileSystemManager.yamlMapper.readValue(siteYml),
                )

            assertThat(summary).contains("firebase.apiKey=AIza***-key")
            assertThat(summary).doesNotContain("AIzaSy-test-api-key")
        }

        @Test
        fun `task masks firebaseAuth apiKey with first and last 4 chars`() {
            val siteYml = tempDir.resolve("site.yml")
            writeSiteYmlWithFirebaseAuth(siteYml)

            val task = createTask()
            val summary =
                task.buildMaskedSummary(
                    FileSystemManager.yamlMapper.readValue(siteYml),
                )

            assertThat(summary).contains("firebaseAuth.apiKey=AIza***-key")
            assertThat(summary).doesNotContain("AIzaSy-auth-api-key")
        }

        @Test
        fun `task logs ollama device key count in masked summary`() {
            val siteYml = tempDir.resolve("site.yml")
            writeValidSiteYml(siteYml)
            val yamlWithOllama =
                siteYml.readText().trimEnd() +
                    """
                    
                    ollama:
                      model: gemma4:31b-cloud
                      portStart: 11437
                      portEnd: 11465
                      timeoutSeconds: 300
                      deviceKeys:
                        - keyName: ollama-11437
                          privateKey: ssh-ed25519-fake-key-11437
                        - keyName: ollama-11438
                          privateKey: ssh-ed25519-fake-key-11438
                    """.trimIndent()
            siteYml.writeText(yamlWithOllama)

            val task = createTask()
            val summary =
                task.buildMaskedSummary(
                    FileSystemManager.yamlMapper.readValue(siteYml),
                )

            assertThat(summary).contains("ollama.model=gemma4:31b-cloud")
            assertThat(summary).contains("ollama.ports=11437-11465")
            assertThat(summary).contains("ollama.deviceKeys=2")
            assertThat(summary).doesNotContain("fake-key-11437")
        }

        @Test
        fun `task succeeds with valid configuration`() {
            val siteYml = tempDir.resolve("site.yml")
            writeValidSiteYml(siteYml)

            val task = createTask()
            task.configPath.set(siteYml.absolutePath)
            task.verify()
        }

        @Test
        fun `task resolves a variant tree as baked with no i18n section`() {
            tempDir.resolve("site/i18n/en/content").mkdirs()
            val siteYml = tempDir.resolve("site.yml")
            writeValidSiteYml(siteYml)

            val task = createTask()
            val site = FileSystemManager.yamlMapper.readValue<SiteConfiguration>(siteYml)

            val model = task.resolveI18nModel(site)

            assertThat(model.mode).isEqualTo(I18nMode.BAKED)
            assertThat(model.layout).isEqualTo(SiteLayout.VARIANTS)
        }

        @Test
        fun `task resolves client dictionaries declared in site yml`() {
            val siteYml = tempDir.resolve("site.yml")
            writeValidSiteYml(siteYml)
            tempDir.resolve("maquette/js").mkdirs()
            tempDir.resolve("maquette/js/i18n.js").writeText("// dictionary")
            siteYml.appendText("\ni18n:\n  mode: \"client\"\n  sourceLanguage: \"fr\"\n")

            val task = createTask()
            val site = FileSystemManager.yamlMapper.readValue<SiteConfiguration>(siteYml)

            val model = task.resolveI18nModel(site)

            assertThat(model.mode).isEqualTo(I18nMode.CLIENT)
            assertThat(model.dictionaries).containsExactly("maquette/js/i18n.js")
        }
    }

    @Nested
    inner class ErrorHandlingTest {
        @Test
        fun `task fails when configPath file does not exist`() {
            val task = createTask()
            task.configPath.set(tempDir.resolve("nonexistent.yml").absolutePath)

            val exception =
                assertThrows<GradleException> {
                    task.verify()
                }
            assertThat(exception.message).contains("Configuration file not found")
        }

        @Test
        fun `task fails when YAML is malformed`() {
            val siteYml = tempDir.resolve("site.yml")
            siteYml.writeText("this is not: valid yaml: : :")

            val task = createTask()
            task.configPath.set(siteYml.absolutePath)

            val exception =
                assertThrows<GradleException> {
                    task.verify()
                }
            assertThat(exception.message).contains("Failed to parse configuration file")
        }

        @Test
        fun `task fails when the declared i18n mode contradicts the tree`() {
            tempDir.resolve("site/i18n/en/content").mkdirs()
            val siteYml = tempDir.resolve("site.yml")
            writeValidSiteYml(siteYml)
            siteYml.appendText("\ni18n:\n  mode: \"client\"\n")

            val task = createTask()
            task.configPath.set(siteYml.absolutePath)

            val exception =
                assertThrows<GradleException> {
                    task.verify()
                }
            assertThat(exception.message).contains("i18n.mode=client requires")
        }

        @Test
        fun `task fails when required field bake is missing`() {
            val siteYml = tempDir.resolve("site.yml")
            siteYml.writeText(
                """
                pushPage:
                  from: "site"
                  to: "cvs"
                  repo:
                    name: "test-site"
                    repository: "https://github.com/user/repo.git"
                    credentials:
                      username: "user"
                      password: "token"
                  branch: "main"
                  message: "Deploy test"
                pushMaquette:
                  from: "maquette"
                  to: "cvs"
                  repo:
                    name: "test-maquette"
                    repository: "https://github.com/user/maquette.git"
                    credentials:
                      username: "user"
                      password: "token"
                  branch: "main"
                  message: "Deploy maquette"
                """.trimIndent(),
            )

            val task = createTask()
            task.configPath.set(siteYml.absolutePath)

            val exception =
                assertThrows<GradleException> {
                    task.verify()
                }
            assertThat(exception.message).contains("Missing required configuration fields")
            assertThat(exception.message).contains("bake.srcPath")
        }
    }

    @Nested
    inner class MaskingUnitTest {
        @Test
        fun `maskSecret Password returns not set for blank`() {
            assertThat(maskSecret(SecretField.Password(""))).isEqualTo("(not set)")
            assertThat(maskSecret(SecretField.Password("   "))).isEqualTo("(not set)")
        }

        @Test
        fun `maskSecret Password returns stars for non blank`() {
            assertThat(maskSecret(SecretField.Password("secret"))).isEqualTo("***")
        }

        @Test
        fun `maskSecret ApiKey shows first and last 4 chars`() {
            assertThat(maskSecret(SecretField.ApiKey("AIzaSy-test-api-key"))).isEqualTo("AIza***-key")
        }

        @Test
        fun `maskSecret Token shows char count`() {
            assertThat(maskSecret(SecretField.Token("ghp_longtoken123456"))).isEqualTo("***[19 chars]")
        }
    }
}
