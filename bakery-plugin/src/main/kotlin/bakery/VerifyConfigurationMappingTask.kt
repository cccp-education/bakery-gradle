package bakery

import bakery.FileSystemManager.yamlMapper
import bakery.i18n.model.SiteModel
import bakery.i18n.model.SiteModelResolver
import com.fasterxml.jackson.module.kotlin.readValue
import contracts.i18n.LanguageCatalog
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * US-61a — Tâche de vérification du mapping YAML ↔ Gradle properties sécurisé.
 *
 * Valide que `site.yml` se parse en `SiteConfiguration`, masque les secrets
 * dans les logs, et rapporte les erreurs de parsing ou de champs manquants.
 *
 * Pipeline :
 * ```
 * verifyConfigurationMapping → parse YAML → validate champs requis → log masqué
 * ```
 *
 * Usage CLI :
 * ```
 * ./gradlew verifyConfigurationMapping
 * ```
 */
@DisableCachingByDefault(because = "Validation YAML — résultat dépendant du fichier de configuration")
public abstract class VerifyConfigurationMappingTask : DefaultTask() {
    /** Chemin vers le fichier de configuration YAML (input requis). */
    @get:Input
    public abstract val configPath: Property<String>

    init {
        group = "verification"
        description = "Valide le mapping YAML site.yml → SiteConfiguration et masque les secrets"
    }

    @TaskAction
    public fun verify() {
        val path = configPath.get()
        val configFile = project.projectDir.resolve(path)

        if (!configFile.exists()) {
            throw GradleException("Configuration file not found: $path")
        }

        val site =
            try {
                yamlMapper.readValue<SiteConfiguration>(configFile)
            } catch (e: Exception) {
                throw GradleException(
                    "Failed to parse configuration file '$path': ${e.message}",
                    e,
                )
            }

        validateRequiredFields(site)

        val model = resolveI18nModel(site)
        logger.lifecycle(
            "[verifyConfigurationMapping] i18n=${model.mode.wire}/${model.layout.name.lowercase()} " +
                "source=${model.sourceLanguage} languages=${model.languages.size}" +
                if (model.dictionaries.isEmpty()) "" else " dictionaries=${model.dictionaries.size}",
        )

        val maskedSummary = buildMaskedSummary(site)
        logger.lifecycle("[verifyConfigurationMapping] ✅ Configuration OK: $maskedSummary")
    }

    /**
     * CHE-SITE-MODELS US-9b — resolves the site model and fails on a declared
     * mode that contradicts the tree (never a silent fallback).
     */
    internal fun resolveI18nModel(site: SiteConfiguration): SiteModel {
        val projectDir = project.projectDir
        val bakeRoot = projectDir.resolve(site.bake.srcPath)
        val supported =
            site.supportedLanguages.ifEmpty { LanguageCatalog.ALL.map { it.code } }
        return try {
            SiteModelResolver.resolve(site.i18n, projectDir, bakeRoot, supported)
        } catch (e: IllegalArgumentException) {
            throw GradleException("[verifyConfigurationMapping] ${e.message}", e)
        }
    }

    internal fun validateRequiredFields(site: SiteConfiguration) {
        val missing = mutableListOf<String>()

        if (site.bake.srcPath.isBlank()) missing.add("bake.srcPath")
        if (site.bake.destDirPath.isBlank()) missing.add("bake.destDirPath")
        // BKY-NETLIFY (D1/D10) — a Netlify-only site has no Git push target.
        if (site.netlify?.isConfigured != true) {
            if (site.pushPage.from.isBlank()) missing.add("pushPage.from")
            if (site.pushPage.to.isBlank()) missing.add("pushPage.to")
        }
        if (site.pushMaquette.from.isBlank()) missing.add("pushMaquette.from")
        if (site.pushMaquette.to.isBlank()) missing.add("pushMaquette.to")

        if (missing.isNotEmpty()) {
            throw GradleException(
                "Missing required configuration fields: ${missing.joinToString(", ")}",
            )
        }
    }

    internal fun buildMaskedSummary(site: SiteConfiguration): String {
        val srcPath = site.bake.srcPath
        val destDirPath = site.bake.destDirPath
        val cname = site.bake.cname
        val repo = site.pushPage.repo.name
        val branch = site.pushPage.branch

        val credentialsPassword = maskSecret(SecretField.Password(site.pushPage.repo.credentials.password))
        val pushMaquettePassword = maskSecret(SecretField.Password(site.pushMaquette.repo.credentials.password))
        val firebaseApiKey = maskSecret(SecretField.ApiKey(site.firebase?.project?.apiKey ?: ""))
        val firebaseAuthApiKey = maskSecret(SecretField.ApiKey(site.firebaseAuth?.apiKey ?: ""))

        return buildString {
            append("srcPath=$srcPath, destDirPath=$destDirPath")
            if (cname.isNotBlank()) append(", cname=$cname")
            append(", repo=$repo, branch=$branch")
            append(", credentials.password=$credentialsPassword")
            append(", pushMaquette.password=$pushMaquettePassword")
            if (firebaseApiKey.isNotBlank()) append(", firebase.apiKey=$firebaseApiKey")
            if (firebaseAuthApiKey.isNotBlank()) append(", firebaseAuth.apiKey=$firebaseAuthApiKey")
            val ollama = site.ollama
            if (ollama != null) {
                append(", ollama.model=${ollama.model}")
                append(", ollama.ports=${ollama.portStart}-${ollama.portEnd}")
                append(", ollama.deviceKeys=${ollama.deviceKeys.size}")
            }
            val netlify = site.netlify
            if (netlify != null && netlify.isConfigured) {
                // siteId is public; the token is never part of the configuration.
                append(", netlify.siteId=${netlify.siteId}")
                append(", netlify.tokenEnv=${netlify.tokenEnv}")
                append(", netlify.dryRun=${netlify.deploy.dryRun}")
            }
        }
    }
}
