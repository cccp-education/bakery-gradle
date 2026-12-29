package bakery

import arrow.core.Either
import bakery.BakeryConstants.BAKERY_GROUP
import bakery.ContentTaskRegistrar.registerBakeVariantsTask
import bakery.ContentTaskRegistrar.registerGenerateArticleTask
import bakery.ContentTaskRegistrar.registerGenerateSiteFromIntentionTask
import bakery.ContentTaskRegistrar.registerGenerateThemeTask
import bakery.ContentTaskRegistrar.registerInjectLangSwitchTask
import bakery.ContentTaskRegistrar.registerInjectSeoTask
import bakery.ContentTaskRegistrar.registerLocalizeSeoHeadTask
import bakery.ContentTaskRegistrar.registerMaterializeTemplatesTask
import bakery.ContentTaskRegistrar.registerMigrateContentI18nTask
import bakery.ContentTaskRegistrar.registerMigrateToI18nTask
import bakery.ContentTaskRegistrar.registerRtlDirectionInjectionTask
import bakery.ContentTaskRegistrar.registerScaffoldContactSecTask
import bakery.ContentTaskRegistrar.registerTranslateI18nClientTask
import bakery.ContentTaskRegistrar.registerTranslateTemplatesTask
import bakery.ContentTaskRegistrar.registerValidateFirebaseConfigTask
import bakery.DeployTaskRegistrar.registerCiMirrorTask
import bakery.DeployTaskRegistrar.registerDeployMaquetteTask
import bakery.DeployTaskRegistrar.registerDeployProfileTask
import bakery.DeployTaskRegistrar.registerDeploySiteTask
import bakery.DeployTaskRegistrar.registerPublishSiteTask
import bakery.DnsTaskRegistrar.registerProvisionDnsTask
import bakery.FileSystemManager.yamlMapper
import bakery.LensTaskRegistrar.registerCollectAugmentedContextTask
import bakery.LensTaskRegistrar.registerCollectSiteContextTask
import bakery.SiteManager.configureConfigPath
import bakery.SiteManager.createJBakeRuntimeConfiguration
import bakery.SiteScaffolder.resolveAndValidateSiteTarget
import bakery.SiteTaskRegistrar.configureBakeTask
import bakery.SiteTaskRegistrar.configureJBakePlugin
import bakery.SiteTaskRegistrar.registerCollectSiteConfigTask
import bakery.SiteTaskRegistrar.registerGenerateSiteTask
import bakery.SiteTaskRegistrar.registerPagefindTask
import bakery.SiteTaskRegistrar.registerServeTask
import bakery.SiteTaskRegistrar.registerValidateSearchIndexTask
import bakery.a11y.AccessibilityTaskRegistrar.registerAccessibilityAuditTask
import bakery.i18n.repair.VariantMaintenanceTaskRegistrar.registerVariantMaintenanceTasks
import bakery.i18n.variant.VariantConvergenceReportTaskRegistrar.registerVariantConvergenceReportTask
import bakery.i18n.variant.reopen.VariantReopenTaskRegistrar.registerVariantReopenTasks
import bakery.image.ImageTaskRegistrar.registerGenerateArticleImagesTask
import bakery.image.ImagesConfigResolver
import bakery.netlify.NetlifyConfigResolver
import bakery.netlify.NetlifyTaskRegistrar.registerNetlifyTasks
import bakery.pivot.PivotTaskRegistrar.registerGeneratePivotYamlTask
import bakery.site.appearance.AppearanceTaskRegistrar.registerAppearanceTasks
import bakery.site.deploy.VerifyDeployedSiteTaskRegistrar.registerVerifyDeployedSiteTask
import bakery.site.golden.BakedStructureTaskRegistrar.registerBakedStructureTasks
import bakery.site.structure.SiteStructureTaskRegistrar.registerSiteStructureTasks
import bakery.verify.VerifyBakedTaskRegistrar.registerVerifyBakedTasks
import com.fasterxml.jackson.module.kotlin.readValue
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import java.io.File

internal fun Project.registerVerifyConfigurationMappingTask(configPath: String) {
    tasks.register("verifyConfigurationMapping", VerifyConfigurationMappingTask::class.java) { task ->
        task.group = "verification"
        task.description = "Valide le mapping YAML site.yml → SiteConfiguration et masque les secrets"
        task.configPath.set(configPath)
    }
}

public class BakeryPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        project.pluginManager.apply("com.github.node-gradle.node")
        val jbakeRuntime = project.createJBakeRuntimeConfiguration()
        val bakeryExtension =
            project.extensions.create(
                BAKERY_GROUP,
                BakeryExtension::class.java,
            )

        // Session 159 — generatePivotYaml est indépendante du pipeline JBake
        // (pas de site.yml requis). Enregistrée avant afterEvaluate pour être
        // disponible dans tous les modes (scaffold + full pipeline).
        project.registerGeneratePivotYamlTask()
        project.registerSiteStructureTasks()
        project.registerBakedStructureTasks()
        project.registerAppearanceTasks()
        project.registerVerifyBakedTasks()
        project.registerVerifyDeployedSiteTask()
        project.registerVariantMaintenanceTasks()
        project.registerVariantReopenTasks()
        project.registerVariantConvergenceReportTask()

        project.afterEvaluate {
            // CS-FIN-1 (CS-16) — `isGradlePropertiesEnabled` doit être évalué ICI,
            // après que le DSL utilisateur ait été appliqué, sinon il reste
            // toujours `false` et `configureConfigPath` peut écraser silencieusement
            // la config DSL via gradle.properties.
            val isGradlePropertiesEnabled = bakeryExtension.configPath.isPresent

            project
                .configureConfigPath(bakeryExtension, isGradlePropertiesEnabled)
                .fold(
                    ifLeft = { project.logger.info("[bakery] $it") },
                    ifRight = { /* configPath loaded from gradle.properties — logged in SiteManager */ },
                )

            // US-61a — verifyConfigurationMapping est enregistrée AVANT le
            // branchement scaffold/fullPipeline pour être disponible dans les
            // deux modes. Si configPath est absent, on n'enregistre pas la tâche
            // (elle n'a pas de fichier à vérifier).
            if (bakeryExtension.configPath.isPresent) {
                project.registerVerifyConfigurationMappingTask(
                    bakeryExtension.configPath.get(),
                )
            }

            // CS-FIN-1 (CS-21) — Guard `isPresent` avant `get()`.
            // Si l'utilisateur n'a défini `configPath` NI dans le DSL, NI dans
            // `gradle.properties`, NI via `-P`, on ne peut pas exécuter le
            // pipeline JBake. On bascule en mode "scaffold only" (tâches de
            // génération de site) et on prévient l'utilisateur.
            if (!bakeryExtension.configPath.isPresent) {
                project.logger.warn(
                    "[bakery] configPath is not set — only scaffold tasks will be available. " +
                        "Define it via DSL (`bakery { configPath = \"site.yml\" }`), " +
                        "`gradle.properties` (`bakery.config.path=site.yml`), or `-Pbakery.config.path=...`.",
                )
                registerScaffoldOnlyTasks(project, bakeryExtension, jbakeRuntime)
                return@afterEvaluate
            }

            val configFile =
                project.layout
                    .projectDirectory.asFile
                    .toPath()
                    .resolve(bakeryExtension.configPath.get())
                    .toFile()
            val configDir = configFile.parentFile

            if (!configFile.exists()) {
                project.logger.lifecycle("Config file does not exist at $configFile — switching to scaffold only.")
                registerScaffoldOnlyTasks(project, bakeryExtension, jbakeRuntime)
            } else {
                val parseResult =
                    Either.catch {
                        yamlMapper.readValue<SiteConfiguration>(configFile)
                    }
                parseResult.fold(
                    ifLeft = { error ->
                        project.logger.warn(
                            "Failed to parse configuration file '${configFile.absolutePath}': ${error.message}. " +
                                "Falling back to scaffold only.",
                        )
                        registerScaffoldOnlyTasks(project, bakeryExtension, jbakeRuntime)
                    },
                    ifRight = { site ->
                        if (!configDir.resolve(site.bake.srcPath).exists() &&
                            !configDir.resolve(site.pushMaquette.from).exists()
                        ) {
                            project.logger.lifecycle(
                                "Site and maquette directories do not exist — switching to scaffold only.",
                            )
                            registerScaffoldOnlyTasks(project, bakeryExtension, jbakeRuntime)
                        } else {
                            registerFullPipelineTasks(project, bakeryExtension, jbakeRuntime, isGradlePropertiesEnabled, site)
                        }
                    },
                )
            }
        }
    }

    /**
     * CS-FIN-1 — Enregistre uniquement les tâches de scaffold (generateSite,
     * generateSiteFromIntention). Utilisé quand :
     * . configPath est absent (mode dégradé — l'utilisateur doit configurer)
     * . configFile pointe vers un fichier inexistant (projet neuf à scaffolder)
     */
    private fun registerScaffoldOnlyTasks(
        project: Project,
        bakeryExtension: BakeryExtension,
        @Suppress("UNUSED_PARAMETER") jbakeRuntime: Configuration,
    ) {
        val targetDir = project.resolveAndValidateSiteTarget()
        val siteType = SiteScaffolder.resolveSiteType(bakeryExtension)
        project.registerGenerateSiteTask(targetDir, siteType, bakeryExtension)
        project.registerGenerateSiteFromIntentionTask(
            targetDir,
            bakeryExtension.ia,
            bakeryExtension.scaffoldIntention,
        )
        // BKY-FIX-1 : deployProfile est toujours enregistrée pour donner une
        // erreur métier explicite au runtime si site.yml est absent/invalide,
        // plutôt que le message Gradle "Task 'deployProfile' not found".
        project.registerDeployProfileTask()
    }

    /**
     * Pipeline complet : JBake + déploiement + utilities. Utilisé quand un
     * fichier de configuration valide pointe vers un site existant.
     *
     * Tâches indépendantes (parallélisables par Gradle, pas de `dependsOn`) :
     * - collectSiteContext ∥ generateTheme ∥ generateArticle ∥ migrateToI18n ∥ accessibilityAudit
     * - deployMaquette ∥ deployProfile
     * - pagefind ∥ validateFirebaseConfig ∥ serve
     *
     * Chaîne séquentielle déjà configurée via `dependsOn` :
     * bake → pagefind → deploySite → deploySite (via registerDeploySiteTask)
     * publishSite (convenience aggregate) → bake + deploySite
     */
    private fun registerFullPipelineTasks(
        project: Project,
        bakeryExtension: BakeryExtension,
        jbakeRuntime: Configuration,
        isGradlePropertiesEnabled: Boolean,
        site: SiteConfiguration,
    ) {
        val configDir =
            project.layout
                .projectDirectory.asFile
                .toPath()
                .resolve(bakeryExtension.configPath.get())
                .toFile()
                .parentFile
        val resolvedSite = site.resolvePaths(configDir)
        project.configureJBakePlugin(resolvedSite)
        project.configureBakeTask(resolvedSite)
        project.registerDeploySiteTask(resolvedSite)
        project.registerCiMirrorTask(resolvedSite, configDir)
        project.registerPublishSiteTask()
        // BKY-NETLIFY (D1) — additive target, registered only when configured.
        val netlifyConfig =
            NetlifyConfigResolver.resolve(
                ConfigResolver.loadProperties(project),
                bakeryExtension.netlify,
                site.netlify,
            )
        if (site.netlify != null || netlifyConfig.siteId.isNotBlank() || netlifyConfig.toml.enabled) {
            project.registerNetlifyTasks(resolvedSite, netlifyConfig)
        }
        project.registerDeployMaquetteTask(resolvedSite)
        // BKY-DNS-4 — provisionDns seulement si section dns présente, chaînée
        // avant deploySite (registrar enregistre la dépendance lazy).
        project.registerProvisionDnsTask(resolvedSite)
        project.registerPagefindTask(resolvedSite)
        project.registerValidateSearchIndexTask(resolvedSite)
        // BKY-FIX-1 : deployProfile est enregistrée sans condition ; la tâche
        // valide elle-même la présence de pushProfile au runtime.
        project.registerDeployProfileTask()
        project.registerServeTask(resolvedSite)
        project.registerCollectSiteConfigTask(resolvedSite, isGradlePropertiesEnabled)
        project.registerCollectSiteContextTask(resolvedSite, bakeryExtension.augmentedContext)
        project.registerCollectAugmentedContextTask(resolvedSite, bakeryExtension.augmentedContext)
        project.registerGenerateArticleTask(resolvedSite, bakeryExtension.ia, bakeryExtension.articleIntention)
        project.registerGenerateThemeTask(resolvedSite, bakeryExtension.themeIntention)
        project.registerValidateFirebaseConfigTask(resolvedSite, bakeryExtension.ia, bakeryExtension.firebaseAuth)
        project.registerMigrateToI18nTask(resolvedSite, bakeryExtension.ia, bakeryExtension.i18nMigration)
        project.registerMigrateContentI18nTask(resolvedSite, bakeryExtension.ia, bakeryExtension.contentI18nMigration)
        project.registerTranslateI18nClientTask(resolvedSite, bakeryExtension.ia, bakeryExtension.i18nClient)
        project.registerTranslateTemplatesTask(resolvedSite, bakeryExtension.ia)
        project.registerMaterializeTemplatesTask(resolvedSite)
        project.registerBakeVariantsTask(resolvedSite, jbakeRuntime)
        project.registerRtlDirectionInjectionTask(resolvedSite)
        project.registerAccessibilityAuditTask(bakeryExtension, resolvedSite)
        project.registerInjectLangSwitchTask(resolvedSite)
        project.registerInjectSeoTask(resolvedSite)
        project.registerLocalizeSeoHeadTask(resolvedSite)
        project.registerScaffoldContactSecTask(resolvedSite)
        val imagesConfig =
            ImagesConfigResolver.resolve(
                ConfigResolver.loadProperties(project),
                bakeryExtension.images,
                site.images,
            )
        if (site.images != null || imagesConfig.enabled) {
            project.registerGenerateArticleImagesTask(resolvedSite, imagesConfig)
        }
        wireI18nDeployTaskOrdering(project)
    }

    /**
     * Câble l'ordre d'exécution des tâches i18n-deploy (DEPLOY-7, BKY-LANG-NAV-8).
     *
     * - `injectRtlDirection` doit tourner après `migrateContentI18n` (lit ses outputs)
     * - `injectLangSwitch` doit tourner après `migrateContentI18n` (lit les variantes localisées)
     * - `bakeVariants` bake les variantes déployables ; il doit tourner après `bake`
     *   (qui purge son répertoire de sortie) et avant `pagefind`/`deploySite` qui
     *   indexent et publient l'arbre complet `{lang}/`.
     *
     * `mustRunAfter` (doux) : n'inclut pas la tâche amont dans le graph si elle
     * n'est pas explicitement demandée. L'utilisateur peut toujours lancer une
     * tâche seule. Quand les deux sont demandées, l'ordre est garanti.
     */
    private fun wireI18nDeployTaskOrdering(project: Project) {
        project.tasks.named("injectRtlDirection").configure { task ->
            task.mustRunAfter("migrateContentI18n")
        }
        project.tasks.named("injectLangSwitch").configure { task ->
            task.mustRunAfter("migrateContentI18n")
            // BKY-LANG-NAV-8 — a frozen-bundle variant is materialised under
            // `i18n/{lang}/templates/`; the selector is injected into that
            // materialised menu, so materialisation must run first.
            task.mustRunAfter("materializeTemplates")
        }
        // BKY-LANG-NAV-8 — the deployable `{lang}/` tree must be baked into the
        // published output, after `bake` (which purges it) and before the index
        // and the push.
        project.tasks.named("bakeVariants").configure { task ->
            task.mustRunAfter(BakeryConstants.BAKE_TASK)
        }
        // `bake` renders the reference tree: it must run after the i18n chain so
        // the injected selector is part of the baked HTML (never an empty
        // container). Soft ordering — a site that does not request the chain is
        // unaffected.
        project.tasks.named(BakeryConstants.BAKE_TASK).configure { task ->
            task.mustRunAfter("materializeTemplates")
            task.mustRunAfter("injectLangSwitch")
        }
        // BKY-OUT-1 — a variant head is a *copy* of the reference head: it must be
        // localised after the template chain produced it (translation or
        // materialisation) and after `injectSeo` injected its fragment, else the
        // French canonical/og:locale of the reference wins. Soft ordering: a site
        // that does not request `localizeSeoHead` is unaffected.
        project.tasks.named("localizeSeoHead").configure { task ->
            task.mustRunAfter("translateTemplates")
            task.mustRunAfter("materializeTemplates")
            task.mustRunAfter("injectSeo")
        }
        project.tasks.named("pagefind").configure { task ->
            task.mustRunAfter("bakeVariants")
        }
        project.tasks.named("deploySite").configure { task ->
            task.dependsOn("bakeVariants")
        }
    }
}

internal fun SiteConfiguration.resolvePaths(base: File): SiteConfiguration =
    copy(
        bake = bake.copy(srcPath = resolvePath(base, bake.srcPath)),
        pushMaquette = pushMaquette.copy(from = resolvePath(base, pushMaquette.from)),
        pushPage = pushPage.copy(from = resolvePath(base, pushPage.from)),
        pushProfile = pushProfile?.copy(from = resolvePath(base, pushProfile.from)),
    )

internal fun resolvePath(
    base: File,
    path: String,
): String = if (path.isBlank() || File(path).isAbsolute) path else base.resolve(path).absolutePath
