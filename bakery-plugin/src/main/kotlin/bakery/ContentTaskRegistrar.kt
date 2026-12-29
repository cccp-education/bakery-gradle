package bakery

import bakery.article.GenerateArticleTask
import bakery.contact.ScaffoldContactSecTask
import bakery.firebase.ValidateFirebaseConfigTask
import bakery.i18n.ContentMigrationIntentionDsl
import bakery.i18n.GemmaParseRepairAdapter
import bakery.i18n.I18nMigrationIntentionDsl
import bakery.i18n.LlmServiceTranslationAdapter
import bakery.i18n.MaterializeTemplatesTask
import bakery.i18n.MigrateContentI18nTask
import bakery.i18n.MigrateToI18nTask
import bakery.i18n.TranslateTemplatesTask
import bakery.i18n.js.I18nClientMigrationIntentionDsl
import bakery.i18n.js.TranslateI18nClientTask
import bakery.i18n.rtl.RtlDirectionInjectionTask
import bakery.langswitch.InjectLangSwitchTask
import bakery.llm.IaConfig
import bakery.llm.IaConfigResolver
import bakery.llm.LlmService
import bakery.llm.OllamaLlmService
import bakery.llm.PooledOllamaLlmService
import bakery.scaffold.GenerateSiteFromIntentionTask
import bakery.scaffold.ScaffoldIntentionDsl
import bakery.seo.InjectSeoTask
import bakery.seo.LocalizeSeoHeadTask
import bakery.theme.GenerateThemeTask
import bakery.theme.ThemeIntentionDsl
import org.gradle.api.Project
import java.io.File

public object ContentTaskRegistrar {
    /**
     * Enregistre la tâche `generateArticle` pour un site configuré.
     *
     * @param site Configuration du site (utilise bake.srcPath pour le content root)
     * @param iaConfig Configuration IA (Ollama baseUrl, modelName) depuis `bakery { ia { ... } }`
     * @param articleIntentionDsl Configuration intention article depuis `bakery { articleIntention { ... } }`
     */
    internal fun Project.registerGenerateArticleTask(
        site: SiteConfiguration,
        iaConfig: IaConfig = IaConfig(),
        articleIntentionDsl: bakery.article.ArticleIntentionDsl? = null,
    ) {
        val contentRoot = project.projectDir.resolve(site.bake.srcPath)
        tasks.register("generateArticle", GenerateArticleTask::class.java) { task ->
            task.group = BakeryConstants.GENERATE_GROUP
            task.description = "Génère un article de blog assisté IA via Ollama — injecte dans content/blog/YYYY/MM/"
            task.contentRootDir = contentRoot
            task.topic.set(project.providers.gradleProperty("topic").orElse(""))
            task.articleTon.set(project.providers.gradleProperty("articleTon").orElse(""))
            task.articleAudience.set(project.providers.gradleProperty("articleAudience").orElse(""))
            task.articleKeywords.set(project.providers.gradleProperty("articleKeywords").orElse(""))
            task.articleLang.set(project.providers.gradleProperty("articleLang").orElse("fr"))

            resolveIntention(
                dsl = articleIntentionDsl,
                isConfigured = { it.topic.isNotBlank() },
                toIntention = { it.toIntention() },
                taskLabel = "article",
                setIntention = { task.dslIntention = it },
            )

            createLlmServiceIfEnabled(iaConfig) { task.llmService = it }
            project.logger.info("[BakeryPlugin] generateArticle IA ${if (iaConfig.enabled) "activé" else "désactivé (ia.enabled = false)"}")
        }
    }

    /**
     * Enregistre la tâche `generateSiteFromIntention` pour le scaffolding IA.
     *
     * @param targetDir Répertoire cible du site
     * @param iaConfig Configuration IA (Ollama baseUrl, modelName) depuis `bakery { ia { ... } }`
     * @param scaffoldIntentionDsl Configuration intention scaffold depuis `bakery { scaffoldIntention { ... } }`
     */
    internal fun Project.registerGenerateSiteFromIntentionTask(
        targetDir: File,
        iaConfig: IaConfig = IaConfig(),
        scaffoldIntentionDsl: ScaffoldIntentionDsl? = null,
    ) {
        tasks.register("generateSiteFromIntention", GenerateSiteFromIntentionTask::class.java) { task ->
            task.group = BakeryConstants.GENERATE_GROUP
            task.description = "Génère la structure d'un site assistée par IA — scaffold interactif"
            task.targetDir = targetDir
            task.scaffoldDescription.set(project.providers.gradleProperty("scaffoldDescription").orElse(""))
            task.siteType.set(project.providers.gradleProperty("siteType").orElse(""))
            task.scaffoldLang.set(project.providers.gradleProperty("scaffoldLang").orElse("fr"))
            task.projectName.set(project.providers.gradleProperty("projectName").orElse(""))

            resolveIntention(
                dsl = scaffoldIntentionDsl,
                isConfigured = { it.description.isNotBlank() },
                toIntention = { it.toIntention() },
                taskLabel = "scaffold",
                setIntention = { task.dslIntention = it },
            )

            createLlmServiceIfEnabled(iaConfig) { task.llmService = it }
            project.logger.info("[BakeryPlugin] generateSiteFromIntention IA ${if (iaConfig.enabled) "activé" else "désactivé (ia.enabled = false)"}")
        }
    }

    /**
     * Enregistre la tâche `generateTheme` pour la sélection de variante de thème.
     *
     * @param site Configuration du site (utilise bake.srcPath pour le répertoire cible)
     * @param themeIntentionDsl Configuration intention thème depuis `bakery { themeIntention { ... } }`
     */
    internal fun Project.registerGenerateThemeTask(
        site: SiteConfiguration,
        themeIntentionDsl: bakery.theme.ThemeIntentionDsl? = null,
    ) {
        val contentRoot = project.projectDir.resolve(site.bake.srcPath)
        tasks.register("generateTheme", GenerateThemeTask::class.java) { task ->
            task.group = BakeryConstants.GENERATE_GROUP
            task.description = "Génère un thème à partir du catalogue — résolution variante + surcharges"
            task.targetDir = contentRoot

            task.themeVariant.set(project.providers.gradleProperty("themeVariant").orElse(""))
            task.themeDescription.set(project.providers.gradleProperty("themeDescription").orElse(""))
            task.themePrimaryColor.set(project.providers.gradleProperty("themePrimaryColor").orElse(""))
            task.themeSecondaryColor.set(project.providers.gradleProperty("themeSecondaryColor").orElse(""))
            task.themeAccentColor.set(project.providers.gradleProperty("themeAccentColor").orElse(""))
            task.themeBackgroundColor.set(project.providers.gradleProperty("themeBackgroundColor").orElse(""))
            task.themeTextColor.set(project.providers.gradleProperty("themeTextColor").orElse(""))
            task.themeFontFamily.set(project.providers.gradleProperty("themeFontFamily").orElse(""))
            task.themeHeadingFont.set(project.providers.gradleProperty("themeHeadingFont").orElse(""))

            resolveIntention(
                dsl = themeIntentionDsl,
                isConfigured = { it.description.isNotBlank() },
                toIntention = { it.toIntention() },
                taskLabel = "theme",
                setIntention = { task.dslIntention = it },
            )

            project.logger.info("[BakeryPlugin] generateTheme tâche enregistrée (variante=${themeIntentionDsl?.variant ?: "par défaut"})")
        }
    }

    /**
     * Enregistre la tâche `validateFirebaseConfig` pour la validation de la configuration Firebase.
     *
     * @param site Configuration du site (résolution ConfigResolver pour les deux configs)
     * @param iaConfig Configuration IA (injecte LLM si ia.enabled = true via DSL ou CLI)
     * @param props Properties issues de loadProperties (CLI + gradle.properties)
     */
    internal fun Project.registerValidateFirebaseConfigTask(
        site: SiteConfiguration,
        iaConfig: IaConfig = IaConfig(),
        firebaseAuthDsl: FirebaseAuthDsl = FirebaseAuthDsl(),
        props: Map<String, String> = emptyMap(),
    ) {
        tasks.register("validateFirebaseConfig", ValidateFirebaseConfigTask::class.java) { task ->
            task.group = BakeryConstants.VALIDATE_GROUP
            task.description = "Valide la cohérence de la configuration Firebase (mécanique + IA optionnelle)"

            // Résoudre les configs via ConfigResolver 4-layer cascade
            val resolvedFirebaseAuth =
                ConfigResolver.resolveFirebaseAuthConfig(
                    props,
                    firebaseAuthDsl,
                    site.firebaseAuth,
                )
            val resolvedFirebaseContact = site.firebase

            task.resolvedAuthConfig = resolvedFirebaseAuth
            task.resolvedContactConfig = resolvedFirebaseContact

            createLlmServiceIfEnabled(iaConfig) { task.llmService = it }
            project.logger.info("[BakeryPlugin] validateFirebaseConfig IA ${if (iaConfig.enabled) "activé" else "désactivé (ia.enabled = false)"}")
        }
    }

    /**
     * Enregistre la tâche `migrateToI18n` pour la migration i18n d'un site existant.
     *
     * @param site Configuration du site (utilise bake.srcPath pour le content root)
     * @param iaConfig Configuration IA (Ollama baseUrl, modelName) depuis `bakery { ia { ... } }`
     * @param i18nMigrationDsl Configuration intention migration depuis `bakery { i18nMigration { ... } }`
     */
    internal fun Project.registerMigrateToI18nTask(
        site: SiteConfiguration,
        iaConfig: IaConfig = IaConfig(),
        i18nMigrationDsl: I18nMigrationIntentionDsl? = null,
    ) {
        val contentRoot = project.projectDir.resolve(site.bake.srcPath)
        // CHE-I18N-22 US-1 — a `site.yml` `ollama:` section activates the pool for
        // every translation task, not only `translateI18nClient`. Without this the
        // rotating pool (11437-11465) stays unreachable for the very tasks that
        // translate a site (Ink Economy Law applies to *what* is sent, not *who*
        // may call).
        val resolvedIaConfig = IaConfigResolver.resolve(iaConfig, site.ollama)
        tasks.register("migrateToI18n", MigrateToI18nTask::class.java) { task ->
            task.group = BakeryConstants.TRANSFORM_GROUP
            task.description = "Migre un site bakery existant vers l'i18n — scanne les templates, extrait le texte hardcodé, génère messages_{lang}.properties"
            task.contentRootDir = contentRoot
            task.i18nSite.set(project.providers.gradleProperty("i18nSite").orElse(""))
            task.i18nLangs.set(project.providers.gradleProperty("i18nLangs").orElse(""))
            task.i18nDefaultLang.set(project.providers.gradleProperty("i18nDefaultLang").orElse(""))
            task.i18nDryRun.set(project.providers.gradleProperty("i18nDryRun").orElse(""))

            resolveIntention(
                dsl = i18nMigrationDsl,
                isConfigured = { it.siteDir.isNotBlank() },
                toIntention = { it.toIntention() },
                taskLabel = "i18nMigration",
                setIntention = { task.dslIntention = it },
            )

            createLlmServiceIfEnabled(resolvedIaConfig) { task.llmService = it }
            task.translationService = task.llmService?.let(::LlmServiceTranslationAdapter)
            project.logger.info("[BakeryPlugin] migrateToI18n IA ${if (resolvedIaConfig.enabled) "activé" else "désactivé (ia.enabled = false)"}")
        }
    }

    /**
     * Enregistre la tâche `migrateContentI18n` pour la migration i18n du contenu AsciiDoc.
     *
     * Copie le contenu source dans outputDir/{lang}/, puis traduit les fichiers .adoc
     * via le [TranslationService]. Les fichiers non-adoc sont copiés sans modification.
     *
     * @param site Configuration du site (utilise bake.srcPath pour le content root)
     * @param iaConfig Configuration IA
     * @param contentMigrationDsl Configuration intention depuis `bakery { contentI18nMigration { ... } }`
     */
    internal fun Project.registerMigrateContentI18nTask(
        site: SiteConfiguration,
        iaConfig: IaConfig = IaConfig(),
        contentMigrationDsl: ContentMigrationIntentionDsl? = null,
    ) {
        val contentRoot = project.projectDir.resolve(site.bake.srcPath)
        // CHE-I18N-22 US-1 — same pool resolution as `translateI18nClient`: the
        // `ollama:` section of `site.yml` makes the rotating codebase N1 socle
        // reachable for the AsciiDoc article translation.
        val resolvedIaConfig = IaConfigResolver.resolve(iaConfig, site.ollama)
        tasks.register("migrateContentI18n", MigrateContentI18nTask::class.java) { task ->
            task.group = BakeryConstants.TRANSFORM_GROUP
            task.description =
                "Migre le contenu AsciiDoc d'un site bakery vers l'i18n — copie le contenu source, traduit les fichiers .adoc, preserve les fichiers non-adoc"
            task.contentRootDir = contentRoot
            task.contentSrcPath =
                if (contentRoot.startsWith(project.projectDir)) {
                    contentRoot.relativeTo(project.projectDir).path
                } else {
                    null
                }
            task.contentI18nSource.set(project.providers.gradleProperty("contentI18nSource").orElse(""))
            task.contentI18nOutput.set(project.providers.gradleProperty("contentI18nOutput").orElse(""))
            task.contentI18nTargetLangs.set(project.providers.gradleProperty("contentI18nTargetLangs").orElse(""))
            task.contentI18nSourceLang.set(project.providers.gradleProperty("contentI18nSourceLang").orElse(""))
            task.contentI18nDryRun.set(project.providers.gradleProperty("contentI18nDryRun").orElse(""))
            task.contentI18nReopenDivergent.set(project.providers.gradleProperty("contentI18nReopenDivergent").orElse(""))

            resolveIntention(
                dsl = contentMigrationDsl,
                isConfigured = { it.sourceDir.isNotBlank() },
                toIntention = { it.toIntention() },
                taskLabel = "contentI18nMigration",
                setIntention = { task.dslIntention = it },
            )

            createLlmServiceIfEnabled(resolvedIaConfig) { llm ->
                task.translationService = LlmServiceTranslationAdapter(llm)
                // US-5 (suite) DOC-TRANSLATION-PIPELINE — opt-in assisted parse
                // repair (default off): only when `ia.parseRepairEnabled` is set does
                // a strict parse ERROR trigger a gemma4 patch proposal.
                if (resolvedIaConfig.parseRepairEnabled) {
                    task.parseRepairPort = GemmaParseRepairAdapter(llm)
                }
            }
            // CHE-DIAGRAM D2 / GBL-010 branche B — an optional dedicated model for
            // the plantuml leaf. Sourced from the code DSL (`ia.plantumlModelName`)
            // or the `-PllmPlantumlModel` project property, so the *shared runner*
            // need not reference the DSL property (it must keep compiling against
            // the published bakery). Absent (default) = the content model, so the
            // plantuml port keeps a single provider (strict backward compat).
            val diagramModel =
                resolvedIaConfig.plantumlModelName
                    ?: (project.findProperty("llmPlantumlModel") as String?)
            if (!diagramModel.isNullOrBlank() && diagramModel != resolvedIaConfig.modelName) {
                createLlmServiceIfEnabled(resolvedIaConfig, diagramModel) {
                    task.plantumlTranslationService = it.let(::LlmServiceTranslationAdapter)
                }
            }
            project.logger.info("[BakeryPlugin] migrateContentI18n IA ${if (resolvedIaConfig.enabled) "activé" else "désactivé (ia.enabled = false)"}")
        }
    }

    /**
     * Enregistre la tâche `translateTemplates` (CHE-I18N-22 US-7).
     *
     * Traduit les templates Thymeleaf du site pour chaque langue cible par la
     * stratégie **swap de copies complètes** : `jbake-core:2.7.0` n'installe pas
     * de MessageResolver, donc les `messages_{lang}.properties` de `migrateToI18n`
     * ne seraient jamais résolus au bake. Chaque langue reçoit une copie
     * intégralement traduite sous `i18n/{lang}/templates/`.
     *
     * Le pool LLM est résolu comme pour les autres tâches de traduction
     * (`IaConfigResolver.resolve(iaConfig, site.ollama)`).
     */
    internal fun Project.registerTranslateTemplatesTask(
        site: SiteConfiguration,
        iaConfig: IaConfig = IaConfig(),
    ) {
        val resolvedIaConfig = IaConfigResolver.resolve(iaConfig, site.ollama)
        // `bake.srcPath` is already resolved to the `jbake/` directory (absolute)
        // by `resolvePaths(configDir)`. `i18n/{lang}/` lives next to `jbake/`.
        val bakeRoot = project.file(site.bake.srcPath)
        tasks.register("translateTemplates", TranslateTemplatesTask::class.java) { task ->
            task.group = BakeryConstants.TRANSFORM_GROUP
            task.description =
                "Traduit les templates Thymeleaf dans chaque langue cible (swap de copies complètes, JBake sans MessageResolver)"
            task.siteDir = bakeRoot
            // GBL-010 G-1b — deterministic audit report consumed by the unified
            // translation tree (G-4). It is produced in dry-run too.
            task.templateTreeReport =
                project.layout.buildDirectory
                    .file("bakery/template-tree.adoc")
                    .get()
                    .asFile
            task.templateTargetLangs.set(project.providers.gradleProperty("templateTargetLangs").orElse(""))
            task.templateSourceLang.set(project.providers.gradleProperty("templateSourceLang").orElse(""))
            task.templateDryRun.set(project.providers.gradleProperty("templateDryRun").orElse(""))
            task.templateForceLangs.set(project.providers.gradleProperty("templateForceLangs").orElse(""))
            task.templateParallelism.set(project.providers.gradleProperty("templateParallelism").orElse(""))
            createLlmServiceIfEnabled(resolvedIaConfig) { task.translationService = it.let(::LlmServiceTranslationAdapter) }
            project.logger.info("[BakeryPlugin] translateTemplates IA ${if (resolvedIaConfig.enabled) "activé" else "désactivé (ia.enabled = false)"}")
        }
    }

    /**
     * Enregistre la tâche `translateI18nClient` pour la traduction des
     * dictionnaires i18n JS client (`var DICT` chrome + patch
     * `TALARIA.I18N.extend`).
     *
     * Delta idempotent (Loi de l'Économie d'Encre) : seules les clés manquantes
     * partent au modèle. Réutilise le socle LLM bakery via
     * [LlmServiceTranslationAdapter] (port N0 `contracts.i18n.TranslationService`).
     *
     * Le pool LLM effectif est résolu par [IaConfigResolver] : une section
     * `ollama:` de `site.yml` active la rotation 11437-11465 avec son modèle et
     * son timeout — le consommateur n'a donc pas à modifier le build du runner
     * partagé (T-I18N-BAKERY US-2). Un `ia.enabled = true` explicite reste
     * prioritaire (backward compat).
     *
     * @param site Configuration du site (utilise bake.srcPath pour le content root)
     * @param iaConfig Configuration IA
     * @param i18nClientDsl Configuration intention depuis `bakery { i18nClient { ... } }`
     */
    internal fun Project.registerMaterializeTemplatesTask(site: SiteConfiguration) {
        // `bake.srcPath` is resolved to the `jbake/` directory (absolute) by
        // `resolvePaths(configDir)`. i18n/{lang}/ lives next to the reference.
        val bakeRoot = project.file(site.bake.srcPath)
        tasks.register("materializeTemplates", MaterializeTemplatesTask::class.java) { task ->
            task.group = BakeryConstants.TRANSFORM_GROUP
            task.description =
                "Matérialise un arbre de templates {lang} déployable depuis un bundle gelé (zéro LLM, JBake sans MessageResolver)"
            task.siteDir = bakeRoot
            task.materializeTargetLangs.set(project.providers.gradleProperty("materializeTargetLangs").orElse(""))
            task.materializeSourceLang.set(project.providers.gradleProperty("materializeSourceLang").orElse(""))
            task.materializeDryRun.set(project.providers.gradleProperty("materializeDryRun").orElse(""))
        }
    }

    internal fun Project.registerTranslateI18nClientTask(
        site: SiteConfiguration,
        iaConfig: IaConfig = IaConfig(),
        i18nClientDsl: I18nClientMigrationIntentionDsl? = null,
    ) {
        val resolvedIaConfig = IaConfigResolver.resolve(iaConfig, site.ollama)
        tasks.register("translateI18nClient", TranslateI18nClientTask::class.java) { task ->
            task.group = BakeryConstants.TRANSFORM_GROUP
            task.description =
                "Traduit les dictionnaires i18n JS client (DICT chrome + patch) — delta des clés manquantes, economie d'encre"
            task.i18nClientSource.set(project.providers.gradleProperty("i18nClientSource").orElse(""))
            task.i18nClientTargetLangs.set(project.providers.gradleProperty("i18nClientTargetLangs").orElse(""))
            task.i18nClientSourceLang.set(project.providers.gradleProperty("i18nClientSourceLang").orElse(""))
            task.i18nClientDryRun.set(project.providers.gradleProperty("i18nClientDryRun").orElse(""))
            task.i18nClientPropagate.set(project.providers.gradleProperty("i18nClientPropagate").orElse(""))

            resolveIntention(
                dsl = i18nClientDsl,
                isConfigured = { it.sourceDirs.isNotEmpty() },
                toIntention = { it.toIntention() },
                taskLabel = "i18nClient",
                setIntention = { task.dslIntention = it },
            )

            createLlmServiceIfEnabled(resolvedIaConfig) { task.translationService = it.let(::LlmServiceTranslationAdapter) }
            project.logger.info("[BakeryPlugin] translateI18nClient IA ${if (resolvedIaConfig.enabled) "activé" else "désactivé (ia.enabled = false)"}")
        }
    }

    /**
     * Enregistre la tâche `injectLangSwitch` pour injecter le sélecteur de langue
     * dans menu.thyme pour chaque langue supportée.
     *
     * @param site Configuration du site (utilise bake.srcPath pour le content root,
     *             site.language comme langue par défaut, site.supportedLanguages)
     */
    internal fun Project.registerInjectLangSwitchTask(site: SiteConfiguration) {
        val contentRoot = project.projectDir.resolve(site.bake.srcPath)
        tasks.register("injectLangSwitch", InjectLangSwitchTask::class.java) { task ->
            task.group = BakeryConstants.TRANSFORM_GROUP
            task.description = "Injects the language switcher fragment into menu.thyme for each configured language"
            task.siteDir = contentRoot
            task.supportedLanguages = site.supportedLanguages
            task.defaultLanguage = site.language
        }
    }

    /**
     * Enregistre la tâche `injectSeo` pour injecter les balises SEO
     * (canonical, hreflang, OG, Twitter, JSON-LD) dans header.thyme
     * pour chaque langue supportée. No-op si `site.seo` est null.
     */
    internal fun Project.registerInjectSeoTask(site: SiteConfiguration) {
        val contentRoot = project.projectDir.resolve(site.bake.srcPath)
        tasks.register("injectSeo", InjectSeoTask::class.java) { task ->
            task.group = BakeryConstants.TRANSFORM_GROUP
            task.description = "Injects SEO tags (canonical, hreflang, OG, Twitter, JSON-LD) into header.thyme"
            task.siteDir = contentRoot
            task.seoConfig = site.seo
            task.defaultLanguage = site.language
            task.supportedLanguages = site.supportedLanguages
            task.languages = site.supportedLanguages
        }
    }

    /**
     * Enregistre la tâche `localizeSeoHead` (BKY-OUT-1) qui localise le head des
     * templates de variante : canonical et og:url préfixés `{lang}/`, `og:locale`
     * de la langue, `og:images/{lang}/` quand les cartes existent. Déterministe,
     * idempotent, sans LLM.
     *
     *  site Configuration du site (bake.srcPath, site.language, site.supportedLanguages)
     */
    internal fun Project.registerLocalizeSeoHeadTask(site: SiteConfiguration) {
        val contentRoot = project.projectDir.resolve(site.bake.srcPath)
        tasks.register("localizeSeoHead", LocalizeSeoHeadTask::class.java) { task ->
            task.group = BakeryConstants.TRANSFORM_GROUP
            task.description =
                "Localises every variant head: canonical/og:url/og:locale/og:image language and dir=rtl for ar/fa/ur"
            task.siteDir = contentRoot
            task.defaultLanguage = site.language
            task.languages = site.supportedLanguages
        }
    }

    /**
     * Enregistre la tâche `scaffoldContactSec` pour générer un formulaire
     * de contact sécurisé (Turnstile, PoW, honeypot, rate limit) dans
     * footer.thyme + contact.js + firestore.rules pour chaque langue.
     * No-op si `site.contact` est null ou `enabled = false`.
     */
    internal fun Project.registerScaffoldContactSecTask(site: SiteConfiguration) {
        val contentRoot = project.projectDir.resolve(site.bake.srcPath)
        tasks.register("scaffoldContactSec", ScaffoldContactSecTask::class.java) { task ->
            task.group = BakeryConstants.TRANSFORM_GROUP
            task.description = "Scaffolds a hardened contact form into footer.thyme + contact.js + firestore.rules"
            task.siteDir = contentRoot
            task.contactConfig = site.contact
            task.defaultLanguage = site.language
            task.languages = site.supportedLanguages
        }
    }

    /**
     * Enregistre la tâche `injectRtlDirection` qui applique
     * [bakery.i18n.rtl.RtlDirectionInjector] à tous les `.adoc` du répertoire
     * `content-i18n/{lang}/` (sortie persistante de `migrateContentI18n`,
     * hors `build/` — Loi de l'Économie d'Encre). Exécutée après traduction,
     * avant `bake`. Intégrée après `registerMigrateContentI18nTask`.
     *
     * @param site Configuration du site (utilise bake.srcPath pour le content root)
     */
    internal fun Project.registerRtlDirectionInjectionTask(site: SiteConfiguration) {
        tasks.register("injectRtlDirection", RtlDirectionInjectionTask::class.java) { task ->
            task.group = BakeryConstants.TRANSFORM_GROUP
            task.description = "Injects :jbake-lang: and :lang: rtl directives into translated articles frontmatter (ar/ur RTL, others LTR)"
            task.contentI18nOutput.set(project.providers.gradleProperty("contentI18nOutput").orElse(""))
            task.contentI18nTargetLangs.set(project.providers.gradleProperty("contentI18nTargetLangs").orElse(""))
        }
    }

    /**
     * Enregistre la tâche `bakeVariants` (BKY-LANG-NAV-8) qui bake chaque
     * variante `i18n/{lang}` déployable dans `{destDirPath}/{lang}/`, avec le
     * même moteur JBake que la référence. Une variante non déployable (template
     * de référence manquant) est ignorée, jamais bakée (leçon S-049).
     *
     * @param site Configuration du site (bake.srcPath = racine jbake, language,
     *             supportedLanguages)
     * @param jbakeRuntime Classpath JBake (pattern `serve`)
     */
    internal fun Project.registerBakeVariantsTask(
        site: SiteConfiguration,
        jbakeRuntime: org.gradle.api.artifacts.Configuration,
    ) {
        val contentRoot = project.projectDir.resolve(site.bake.srcPath)
        tasks.register("bakeVariants", bakery.i18n.variant.BakeVariantsTask::class.java) { task ->
            task.group = BakeryConstants.TRANSFORM_GROUP
            task.description =
                "Bake chaque variante i18n/{lang} déployable dans {dest}/{lang}/ (JBake, garde de déployabilité S-049)"
            task.siteDir = contentRoot
            task.languages.set(site.supportedLanguages)
            task.referenceLanguage.set(site.language)
            val destDir = site.bake.destDirPath.takeIf { it.isNotBlank() } ?: "bake"
            task.destDir.set(layout.buildDirectory.dir(destDir))
            task.jbakeRuntime = jbakeRuntime
            // BKY-LANG-NAV-8 — `bake` wipes its output tree, and the variant tree
            // is produced by `materializeTemplates` + `injectLangSwitch`. Soft
            // ordering only (the task stays independently runnable).
            task.mustRunAfter(BakeryConstants.BAKE_TASK)
            task.mustRunAfter("materializeTemplates")
            task.mustRunAfter("injectLangSwitch")
        }
    }

    /** Construit un [LlmService] si l'IA est activée et l'injecte via [applyService]. */
    private fun createLlmServiceIfEnabled(
        iaConfig: IaConfig,
        modelName: String = iaConfig.modelName,
        applyService: (LlmService) -> Unit,
    ) {
        if (iaConfig.enabled) {
            val service =
                if (iaConfig.portRange != null) {
                    PooledOllamaLlmService.create(
                        portRange = iaConfig.portRange!!,
                        modelName = modelName,
                        timeout = iaConfig.timeout,
                    )
                } else {
                    OllamaLlmService.create(
                        baseUrl = iaConfig.baseUrl,
                        modelName = modelName,
                        timeout = iaConfig.timeout,
                    )
                }
            applyService(service)
        }
    }

    /** Résout une intention DSL avec le pattern CLI>DSL>defaults et l'injecte dans la tâche. */
    private inline fun <D, T> Project.resolveIntention(
        dsl: D?,
        isConfigured: (D) -> Boolean,
        toIntention: (D) -> T,
        taskLabel: String,
        setIntention: (T?) -> Unit,
    ) {
        dsl?.let { d ->
            if (isConfigured(d)) {
                setIntention(
                    try {
                        toIntention(d)
                    } catch (e: IllegalArgumentException) {
                        logger.warn("[BakeryPlugin] Failed to parse $taskLabel intention from DSL: ${e.message}")
                        null
                    },
                )
            }
        }
    }
}
