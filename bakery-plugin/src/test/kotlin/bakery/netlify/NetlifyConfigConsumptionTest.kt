package bakery.netlify

import bakery.FileSystemManager
import bakery.SiteConfiguration
import com.fasterxml.jackson.module.kotlin.readValue
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * EPIC BKY-NETLIFY — configuration consumption without any secret in the OSS
 * project. The YAML carries public site data and the *name* of the environment
 * variable; a token value is never a configuration field and is ignored if it
 * is accidentally present.
 */
class NetlifyConfigConsumptionTest {
    private fun parse(yaml: String): SiteConfiguration = FileSystemManager.yamlMapper.readValue(yaml)

    private fun resolved(yaml: String): NetlifyConfig {
        val site = parse(yaml)
        return NetlifyConfigResolver.resolve(emptyMap(), NetlifyDsl(), site.netlify)
    }

    private val documentedYaml =
        """
        bake:
          srcPath: site
          destDirPath: build/site
        pushMaquette:
          from: maquette
          to: cvs
        netlify:
          siteId: "site-123"
          tokenEnv: NETLIFY_AUTH_TOKEN
          verifyUrl: "https://example.org/"
          deploy:
            message: "example deploy"
            dryRun: false
            force: false
            exclude: ["**/*.bak"]
        """.trimIndent()

    @Test
    @DisplayName("the documented Netlify YAML section is consumed into the pure configuration")
    fun documentedYamlIsConsumed() {
        val resolved = resolved(documentedYaml)

        assertThat(resolved.isConfigured).isTrue
        assertThat(resolved.siteId).isEqualTo("site-123")
        assertThat(resolved.tokenEnv).isEqualTo("NETLIFY_AUTH_TOKEN")
        assertThat(resolved.verifyUrl).isEqualTo("https://example.org/")
        assertThat(resolved.deploy.message).isEqualTo("example deploy")
        assertThat(resolved.deploy.exclude).containsExactly("**/*.bak")
    }

    @Test
    @DisplayName("a synthetic token misplaced in YAML is ignored and never reaches the configuration")
    fun yamlSecretIsIgnored() {
        val yaml =
            """
            bake:
              srcPath: site
              destDirPath: build/site
            pushMaquette:
              from: maquette
              to: cvs
            netlify:
              siteId: "site-123"
              tokenEnv: NETLIFY_AUTH_TOKEN
              token: "synthetic-yaml-secret"
              authToken: "synthetic-yaml-secret"
            """.trimIndent()

        val resolved = resolved(yaml)

        assertThat(resolved.siteId).isEqualTo("site-123")
        assertThat(resolved.tokenEnv).isEqualTo("NETLIFY_AUTH_TOKEN")
        assertThat(resolved.toString()).doesNotContain("synthetic-yaml-secret")
    }

    @Test
    @DisplayName("the token is referenced only by its environment variable name")
    fun tokenIsOnlyAnEnvironmentVariableName() {
        val resolved = resolved(documentedYaml)

        assertThat(resolved.tokenEnv).matches("[A-Z][A-Z0-9_]+")
        assertThat(resolved.tokenEnv).isEqualTo("NETLIFY_AUTH_TOKEN")
        assertThat(resolved.toString()).contains("tokenEnv=NETLIFY_AUTH_TOKEN")
    }
}
