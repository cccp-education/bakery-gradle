<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — Guide du Plugin

> Guide du runner de tâches et internes du plugin Gradle `bakery-plugin` — chaque tâche, sa configuration, les canaux de publication et l'organisation des modules. Pour la configuration du build script et l'exemple YAML consommateur, voir le [README racine](../../README.md).

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![Couverture](https://img.shields.io/static/v1?label=couverture&message=%E2%89%A585%25&color=green)]()
[![Licence](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=Licence)](../LICENCE)

- **Version** : `0.0.85` · **Groupe** : `education.cccp` · **ID plugin** : `education.cccp.bakery`
- **Toolchain** : Java 25 · Kotlin 2.5.0 · Gradle 9.9.4 · conventions `education.cccp.build.*` 0.0.32
- **Publication** : Maven Central (nmcp) **et** Gradle Plugin Portal (`publishPlugins`) — même commit, tag `vX.Y.Z`
- **Build** : `./gradlew build` · **Tests** : `./gradlew check` · **Gate couverture** : `koverThresholdCheck` (≥ 85 %)

🌐 Langues : [English](../README.md) | [中文](README.zh.md) | [हिन्दी](README.hi.md) | [Español](README.es.md) | **Français** | [العربية](README.ar.md) | [বাংলা](README.bn.md) | [Português](README.pt.md) | [Русский](README.ru.md) | [اردو](README.ur.md)

---

## Appliquer le plugin

```kotlin
plugins {
    id("education.cccp.bakery") version "0.0.85"
}

bakery {
    configPath = file("site.yml").absolutePath
    ia {
        baseUrl = "http://localhost:11434"
        modelName = "gpt-oss:120b-cloud"
    }
}
```

Avec un `configPath` valide, le pipeline complet est enregistré ; sans lui (ou si
le fichier est manquant/invalide), le plugin entre en **mode scaffold-only**
(`generateSite`, `generateSiteFromIntention`, `deployProfile`). Les tâches de
structure, d'apparence, de vérification du bake et de maintenance des variantes
sont enregistrées **inconditionnellement** : elles n'exigent jamais `site.yml`, le
site fournit ses données.

Ligne de commande : `./gradlew <tâche>` — ajouter `-P<propriété>=<valeur>` pour les
propriétés listées dans chaque section. `gradle.properties` est honoré pour
`bakery.config.path=site.yml`.

## Consommation via runner-gradle (N3)

[`runner-gradle`](../../../runner-gradle) est l'orchestrateur mince du workspace (N3) qui
applique le plugin publié et le pointe vers un site à la fois. Un dépôt de site est
**data-only** (`site.yml`, `site.model.yml`, `jbake/`, `maquette/`) — il ne porte pas de
build Gradle propre. Le runner résout le plugin via le catalogue workspace publié
(`ws.plugins.bakery`) et câble la configuration du site désigné par `-PsiteName` :

- `-PsiteName=<domain>` (requis) — sélectionne le site ; le chemin de config devient
  `$OFFICE_PATH/sites/<domain>/site.yml` (`OFFICE_PATH` vaut `~/workspace/office` par défaut).
- `-Pchannel=central|jitpack` — canal de publication utilisé pour la résolution
  catalogue/plugin (défaut `central`).
- Toute propriété bakery `-P` passe telle quelle (`-Pstructure=…`,
  `-PsiteStructureRoot=…`, `-PvariantLanguages=…`, `-PvariantTocTitleLabels=…`, …).
- Forwarding LLM opt-in : `-PllmSingleEndpoint=<url>` (avec `-PllmModel=<name>`) fixe un
  endpoint `ia { }` explicite, `-PllmPlantumlModel=<name>` route le modèle des diagrammes,
  et `-PiaParseRepairEnabled=true` active la réparation de parsing assistée.

Depuis `runner-gradle/` :

```bash
./gradlew -PsiteName=talaria verifySiteStructure
./gradlew -PsiteName=talaria bake
./gradlew -PsiteName=talaria serve
./gradlew -PsiteName=talaria publishSite
./gradlew -PsiteName=talaria scanVariantDefects
```

Le runner épingle le catalogue/BOM workspace afin que chaque site baké via N3 résolve le
même plugin publié et le même jeu de dépendances. Un build consommateur direct (l'exemple
du [README racine](../../README.md)) applique le plugin lui-même ; les deux chemins
exercent les mêmes tâches et le même contrat `site.yml` / `site.model.yml`.

## Catalogue des tâches

### Cycle de vie et livraison

| Tâche | Groupe | Ce qu'elle fait |
|-------|--------|-----------------|
| `bake` | — | Rendu de référence JBake |
| `bakeVariants` | transform | Bake chaque variante `i18n/{lang}/` déployable avec le moteur compatible diagrammes |
| `pagefind` | transform | Indexe l'arbre baké avec Pagefind (par langue) |
| `validateSearchIndex` | validate | Garde : un index non vide par langue mise en scène |
| `serve` | info | Serveur statique de l'arbre baké (référence + variantes). `-PservePort` (défaut `8820`) |
| `publishSite` | publish | Agrégat : `bake` + `deploySite` + `accessibilityAudit` |
| `deploySite` / `deployMaquette` / `deployProfile` | deploy | Push JGit de l'arbre baké / de la maquette / des fichiers de profil |
| `pushCiMirror` | deploy | Publie la source du site + l'overlay miroir CI (`pushCiMirror`) |
| `deployNetlify` | deploy | Déploiement par upload direct vers Netlify (digest-aware, `dryRun` disponible) |
| `publishSiteNetlify` | publish | `bake` + `deployNetlify` + `accessibilityAudit` |
| `publishSiteAll` | publish | Toutes les cibles configurées (Pages + Netlify) |
| `generateNetlifyToml` | deploy | Écrit `netlify.toml`, `_headers`, `_redirects` (sortie opt-in uniquement) |
| `provisionDns` | deploy | Réconcilie les enregistrements DNS OVH avec la section `dns:` (dry-run par défaut) |

### Structures de site et vérification data-only

| Tâche | Groupe | Contrat et configuration |
|-------|--------|--------------------------|
| `generateSite` | generate | Scaffold déterministe. `-Pstructure=basic\|blog\|personal-brand\|pos\|software-lib` |
| `captureSiteStructure` | — | Dérive un `site.model.yml` depuis chemins et `jbake.properties` (jamais les corps, jamais `site.yml`) |
| `verifySiteStructure` | — | Garde du contrat de structure. `-PsiteStructureRoot` (défaut `.`), `-PsiteStructureModel` (défaut `<root>/site.model.yml`), `-PsiteStructureForbiddenTerms` (CSV) |
| `applySiteAppearance` | — | Exécute les passes d'apparence déclarées dans `appearance:` de `site.model.yml` |
| `captureBakedStructure` / `compareBakedSite` | verification | Manifeste golden structurel et garde de dérive. `-PbakeDir` (défaut `build/bake`), `-PbakedStructureGolden` |
| `verifyBakedVariants` / `verifyBakedDiagrams` | — | Vérifie variantes bakées et diagrammes. `-PverifyBakeDir`, `-PverifyReferenceDir`, `-PverifyLanguages` (CSV), `-PverifyBaselineFile` |
| `verifyDeployedSite` / `reportDeployedSite` | — | Audite l'artefact déployé contre `deployment:` de `site.model.yml`. `-PsiteStructureRoot`, `-PsiteStructureModel`, `-PdeployedSiteReportDir`, `-PdeployedSiteWriteBaseline=true` |

### Contenu et i18n

| Tâche | Groupe | Ce qu'elle fait |
|-------|--------|-----------------|
| `generateSiteFromIntention` / `generateArticle` / `generateTheme` | generate | Scaffold, article et thème assistés par LLM depuis les intentions du DSL |
| `generateArticleImages` | generate | Cartes d'articles / `og:image` depuis la chaîne de providers (opt-in, en cache par manifeste) |
| `migrateToI18n` | transform | Migre les templates vers `i18n/{lang}/`, extrait les messages (`i18nMigration {}`) |
| `migrateContentI18n` | transform | Traduction delta des articles via `document-gradle` (`contentI18nMigration {}`), block-aware, retry des blocs `PENDING` |
| `translateTemplates` / `materializeTemplates` | transform | Localise les templates ; matérialise un arbre déployable depuis un bundle gelé (zéro LLM) |
| `translateI18nClient` | transform | Traduction delta des dictionnaires JS (`i18nClient {}`), catalogues imbriqués supportés |
| `injectLangSwitch` / `injectSeo` / `localizeSeoHead` | transform | Sélecteur de langue same-page, chrome SEO, `<head>` localisé par variante |
| `injectRtlDirection` | transform | Ajoute `:jbake-lang:` et la direction RTL (`ar`, `ur`, `fa`) aux articles traduits |
| `scaffoldContactSec` | transform | Scaffold durci du formulaire de contact (Turnstile, rate limit, honeypot, PoW) |
| `generatePivotYaml` | transform | Convertit un fichier AsciiDoc en pivot YAML (séparation structure/contenu) |

Garde de qualité des réponses LLM : un refus ou une fuite de raisonnement est un
échec de traduction, jamais un fichier écrit (`LlmResponseQuality`). Options `ia {}` :
`baseUrl`, `modelName`, `timeout`, `enabled`, `plantumlModelName`
(modèle dédié aux diagrammes), `parseRepairEnabled` (réparation de parsing assistée
opt-in).

### Maintenance et réouverture des variantes (déterministe, sans LLM)

| Paire de tâches | Prédicat |
|-----------------|----------|
| `scanVariantDefects` / `repairVariantDefects` | Frontmatter structurel, label PlantUML, macro toc, options de tableau, sentinelles LLM |
| `scanCorruptedTranslations` / `purgeCorruptedTranslations` | Fuite de référence / sentinelle modèle dans les articles **et** les templates |
| `scanFrozenProse` / `reopenFrozenProse` | Prose de référence encore verbatim |
| `scanBrokenDiagrams` / `reopenBrokenDiagrams` | Saut de ligne brut dans un label PlantUML quoté (retry chirurgical du bloc) |
| `scanRefusals` / `reopenRefusals` | Refus LLM (au niveau bloc quand la structure s'aligne) |
| `scanIncompleteDiagrams` / `reopenIncompleteDiagrams` | Diagramme encore dans la langue de référence ; articles divergents neutralisés |
| `reportConvergence` | Rapport de convergence par langue (`build/bakery/convergence-report.adoc`) |

Configuration : `-PvariantBakeRoot` (défaut `jbake`), `-PvariantLanguages` (CSV,
défaut : chaque variante), `-PreferenceLanguage` (défaut `fr`),
`-PvariantTocTitleLabels` (défaut `i18n/toc-title-labels.properties`),
`-PconvergenceSiteName`. Les rapports vont dans `build/bakery/*.txt` ; chaque
écriture est delta-only (loi d'économie d'encre). Un label `toc-title` manquant
échoue avec un message actionnable.

### Audits et validation

| Tâche | Groupe | Ce qu'elle fait |
|-------|--------|-----------------|
| `accessibilityAudit` | audit | Audit WCAG/RGAA du site baké (JSON/ASCII) — DSL `a11y {}` |
| `validateFirebaseConfig` | validate | Cohérence de la configuration Firebase |
| `verifyConfigurationMapping` | verification | Mapping YAML → `SiteConfiguration`, masquage des secrets, cohérence du mode i18n |
| `collectSiteConfig` | collect | Initialise la configuration Bakery |
| `collectSiteContext` | collect | Contexte du site → `build/bakery/metadata.json` |
| `collectAugmentedContext` | collect | Contexte augmenté (ségrégation + enrichissement + budget) → `build/bakery/augmented-context.json` |
| `installPlaywright` | verification | Installe Chromium pour les tests E2E |

## Référence DSL — `bakery { … }`

Propriétés de premier niveau : `configPath`, `sitesBaseDir`, `siteName`, `siteType`
(`blog`/`basic`), `language`, `supportedLanguages`. Sous-blocs :

```kotlin
bakery {
    configPath = file("site.yml").absolutePath
    language = "fr"
    supportedLanguages = listOf("fr", "en", "ar")

    ia { baseUrl = "http://localhost:11434"; modelName = "gpt-oss:120b-cloud"; timeout = java.time.Duration.ofSeconds(120); enabled = true }
    googleForms { /* formId, width, height, allowMultiple */ }
    firebaseAuth { /* apiKey, authDomain, projectId */ }
    commentsConfig { /* enabled, collection */ }
    analytics { /* provider, domain, scriptSrc */ }
    newsletter { /* enabled, provider, endpoint */ }
    theme { /* mode, primaryColor, secondaryColor, fontFamily, logoUrl, faviconUrl, variant, … */ }
    layout { /* layoutType: FULL_WIDTH | SIDEBAR_LEFT | SIDEBAR_RIGHT | CENTERED */ }
    articleIntention { /* topic, ton, audience, keywords, lang */ }
    augmentedContext { /* budget + injection */ }
    scaffoldIntention { /* description, siteType, lang, projectName */ }
    themeIntention { /* description, variante, surcharges */ }
    i18nMigration { /* siteDir, languages, defaultLanguage, dryRun */ }
    contentI18nMigration { /* sourceDir, outputDir, sourceLanguage, targetLanguages, dryRun, excludePaths, parallelism, validation, reopenDivergent */ }
    i18nClient { /* sourceDirs, referenceLanguage, targetLanguages, dryRun (default true), propagate (default true) */ }
    a11y { /* auditDir, reportPath, conformanceLevel, failOnNonCompliant */ }
    netlify { /* siteId, tokenEnv, verifyUrl, exclude, message, force, dryRun, toml* */ }
    images { /* enabled, provider, providerOrder, style, scope, maxPerRun, width, height, force, dryRun */ }
}
```

`dryRun = true` par défaut sur les intentions de traduction : une invocation
accidentelle n'appelle jamais le LLM facturé. Les surcharges `-P` reflètent ces
champs (`contentI18nSource`, `contentI18nOutput`, `contentI18nTargetLangs`,
`contentI18nDryRun`, `i18nClientSource`, `i18nClientTargetLangs`,
`materializeSourceLang`, `templateSourceLang`, `templateTargetLangs`, …).

## Structures de site (modes data-free)

Un **mode** vit dans `src/main/resources/site-<mode>/` (jbake.properties, contenu
de démo, templates paramétrés, `site.model.yml` à placeholders, assets). Une
**instance** versionne un `site.model.yml` data-free (mode, placeholders d'identité,
sections, templates, slots de chrome, forme i18n, gardes, `subsite`, `appearance`,
`deployment`, `pos` optionnels) à côté de son `site.yml` gitignoré.

| Mode | Forme typique |
|------|---------------|
| `basic` | site minimal (index, about, contact) |
| `blog` | blog avec articles, tags, archives |
| `personal-brand` | site personnel avec blog, sections et gardes de chrome |
| `pos` | site point de vente : catalogue, offre, checkout, payment-return, legal, contact ; bloc de données `pos:` |
| `software-lib` | site bibliothèque logicielle / documentation ; supporte les montages de sous-site |

Un sous-site (par exemple une documentation montée sous `/magic-stick/`) est un
**overlay d'instance** de `software-lib` (`subsite { id, mount, parent }`), pas un
nouveau mode. Les ressources de scaffold sont protégées par la vie privée
(`SiteStructurePrivacyGuard`) et `captureSiteStructure` ne lit jamais les corps de
contenu ni `site.yml`.

## Rapports et configuration de maintenance des variantes

Toutes les tâches de maintenance/réouverture honorent la disposition des variantes
(`VariantLayout`) : `referenceContent`, `blog`, `blockChecksums`, variantes sous
`{bake}/i18n/{lang}/`. Les règles sont data-driven (labels depuis le fichier
`toc-title-labels.properties` du site, langue de référence et racine de bake depuis
les propriétés), ainsi le même plugin sert les sites monolingues, i18n bakés et
i18n client.

## Version et canaux

- La version propre du plugin est dérivée du catalogue workspace publié
  (`ws.versions.bakery.plugin`) ; `-Pversion` la surcharge pour un build piloté par tag.
- `-Pchannel=central` (défaut) résout `education.cccp:*` via Maven Central et publie
  sur Central + Plugin Portal. `-Pchannel=jitpack` est la projection héritée,
  désactivée par défaut (jamais mélangée avec les coordonnées Central).
- Une version est **publiée** seulement quand elle existe sur le canal ; une version
  dérivée n'est pas une release (`BakeryPluginPublicationTest` le garantit).

## Contrats N0 (MEMPHIS)

Les contrats sont résolus depuis `education.cccp:workspace-catalog` (source unique
des versions) et consommés via le catalogue `ws` / la plateforme BOM :

| Contrat | Fournit |
|---------|---------|
| `agent-contracts` | Epic, UserStory, GradleTask, AgentState |
| `codebase-contracts` | ContextChannel, ChannelBudget, CompositeContext |
| `i18n-contracts` | SupportedLanguage, LanguageCatalog (22 langues), I18nConfig, LocaleResolver, MessageBundle |
| `ocr-contracts` | OcrEngine, OcrRequest, OcrResult |
| `plantuml-contracts` | propriété des diagrammes / port de traduction |
| `pipeline-contracts`, `runtime-contracts`, `llm-pool-contracts` | release notes, contrat de session runtime, pool LLM |

## Dépendances clés

- **JBake** `2.7.0` + `jbake-gradle-plugin` `5.5.0` — moteur de site statique
- **Thymeleaf** `3.0.14.RELEASE` — tests de rendu des templates
- **JGit** `7.8.0` (core + ssh + archive) + **xz** `1.12` — déploiement gh-pages
- **AsciidoctorJ Diagram** `3.2.1` + PlantUML `1.2026.2` — diagrammes
- **LangChain4j** `1.22.0` + Ollama — service LLM (intentions, traduction)
- **Arrow-kt** `2.3.0` — noyau fonctionnel (Either/NonEmptyList) aux seams
- **Rome** `2.1.0` — parsing RSS
- **Plugin Gradle Node** `7.1.0` (Node 26) — Pagefind + Playwright
- **Playwright** `1.52.0` — E2E
- **Jackson** `2.21.2` (kotlin + yaml) — YAML/JSON
- **Mockito** `6.2.3` / `5.23.0`, **AssertJ** `3.27.7`, **JUnit Platform** `1.14.3`,
  **Cucumber** `7.34.3`, **Kover** `0.9.8`

## Organisation des modules

```
bakery-plugin/
├── src/main/kotlin/bakery/
│   ├── BakeryPlugin.kt              # point d'entrée — enregistre les tâches (structure/vérification/maintenance inconditionnelles, le reste afterEvaluate)
│   ├── BakeryExtension.kt           # DSL (configPath, ia, theme, a11y, netlify, images, intentions…)
│   ├── BakeryConstants.kt           # groupes de tâches et catalogue de langues partagé
│   ├── SiteConfiguration.kt         # modèle site.yml (bake, push*, firebase, seo, netlify, dns, images, i18n, contact…)
│   ├── SiteTaskRegistrar.kt         # bake, generateSite, pagefind, serve, validateSearchIndex, collectSiteConfig
│   ├── ContentTaskRegistrar.kt      # generate*, migrate*, translate*, inject*, materialize*, scaffoldContactSec, bakeVariants
│   ├── DeployTaskRegistrar.kt       # deploySite/Maquette/Profile, pushCiMirror, publishSite
│   ├── LensTaskRegistrar.kt         # collectSiteContext / collectAugmentedContext
│   ├── DnsTaskRegistrar.kt          # provisionDns (OVH)
│   ├── site/structure/              # modes data-free : modèle, validateur, capture, vérification, garde privacy, tâches
│   ├── site/appearance/             # applySiteAppearance (chrome, pagefind scope, search wiring, hreflang, langswitch, seo)
│   ├── site/golden/                 # captureBakedStructure / compareBakedSite
│   ├── site/deploy/                 # verifyDeployedSite / reportDeployedSite
│   ├── verify/                      # verifyBakedVariants / verifyBakedDiagrams
│   ├── pos/                         # modèle point de vente (PosSpec, validateur, specs brand/commerce/firebase)
│   ├── i18n/
│   │   ├── repair/                  # réparations déterministes + VariantMaintenanceTaskRegistrar
│   │   ├── variant/                 # VariantLayout, VariantWorkState, VariantDeployability, bakeVariants, rapport de convergence
│   │   │   └── reopen/              # FrozenProseReopener, BrokenDiagramReopener, RefusalReopener, IncompleteDiagramReopener
│   │   ├── audit/                   # ArtifactIntegrity, ChromeContract, LanguageCoverageAuditor, DraftExclusionAudit, ReferenceLanguageAudit, RefusalCatalog
│   │   ├── client/                  # i18n client (dictionnaires, audits clé/couverture/template/catalogue)
│   │   ├── shared/                  # LabelCatalogReader
│   │   └── model/                   # I18nMode, SiteModel, SiteModelResolver
│   ├── seo/ search/ langswitch/     # hreflang/canonical, câblage/scope Pagefind, switcher page-aware + reachability
│   ├── image/                       # chaîne de providers (Cloudflare FLUX, HuggingFace, Gemini, Qwen-Image, Pollinations)
│   ├── netlify/                     # cible de déploiement additive (planner, client API, toml)
│   ├── a11y/                        # audit WCAG/RGAA (règles, contraste, DSL)
│   ├── llm/                         # LlmService / pool Ollama, IaConfig
│   ├── article/ theme/ scaffold/    # DSL d'intention
│   ├── contact/ dns/ tree/ pivot/ serve/ # durcissement contact, client OVH, arbre de site, pivot, serveur statique
│   └── util/                        # Slugify, JsonEscape, DSL analytics/firebase/forms
├── src/functionalTest/kotlin/       # tests fonctionnels Gradle TestKit (shards A–F en CI)
├── src/e2eTest/kotlin/              # E2E Playwright
├── src/test/{kotlin,features,scenarios}  # JUnit 5 + Cucumber BDD (8 shards BDD en CI)
└── gradle/libs.versions.toml        # catalogue local (auto-version + projection de canal)
```

## CI

- `test.yml` lance `ci/run.sh test` (unit) + **8 shards BDD** + **6 shards
  functional** + un job fixture POS + Node + E2E + un job coverage Kover fusionné ;
  les gardes de couverture des shards et de lint sont dérivées du build script
  (`BakeryCucumberShardCoverageTest`).
- Lint : `ktlintCheck` avec baseline **vide** ; une violation est un vrai échec.
- Règle locale : **compiler/baker en local, les tests en CI** ; une CI rouge est la seule preuve.

## Endpoint LLM

Les tâches de traduction et de rédaction utilisent un endpoint compatible Ollama configuré
via `bakery { ia { baseUrl, modelName, timeout, enabled } }` (endpoint par défaut d'Ollama :
`http://localhost:11434`). Le choix du modèle et les credentials sont de la configuration
d'instance et restent hors du dépôt.

## Cibles de déploiement (Pages + Netlify)

`deploySite` (push Git, servi par GitHub Pages) est inchangé. Netlify est une cible
**additive** : un site sans section `netlify:` ne voit aucune nouvelle tâche.

```yaml
# site.yml — optionnel
netlify:
  siteId: "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"   # jamais un secret
  tokenEnv: NETLIFY_AUTH_TOKEN                      # NOM de la variable d'env
  deploy:
    exclude: ["**/*.bak"]
    message: "bakery deploy"
    force: false
    dryRun: false
  verifyUrl: "https://example.org/"                 # smoke live optionnel
  toml:
    enabled: false                                  # netlify.toml + _headers/_redirects
```

Règles :
- Le payload est **partagé** : `build/<bake.destDirPath>` survit à `deploySite`
  (seul le dépôt Git temporaire est supprimé), donc les deux cibles livrent le même arbre.
- `CNAME`, `**/*.bak` et tout répertoire `.git` ne font jamais partie d'un payload Netlify.
- Cascade : CLI (`-Pbakery.netlify.*`) > `gradle.properties` > DSL > `site.yml`
  > défauts ; le jeton est un **nom** de variable d'environnement, jamais une valeur.

## Build, tests et publication

```bash
./gradlew build                                   # compile + unit + functional + BDD
./gradlew test                                    # tests unitaires JUnit 5
./gradlew functionalTest                          # tests fonctionnels Gradle TestKit
./gradlew cucumberTest                            # Cucumber BDD
./gradlew e2eTest                                 # E2E Playwright (installe Chromium)
./gradlew check                                   # functional + cucumber + kover (≥ 85 %)
./gradlew publishToMavenLocal -Pchannel=central   # publication locale
./gradlew publishAggregationToCentralPortal -Pchannel=central   # Maven Central
./gradlew publishPlugins -Pchannel=central        # Gradle Plugin Portal
```

## Licence

Apache License 2.0 — voir [`LICENCE`](../LICENCE).

---

_Fait partie de l'écosystème CCCP Education — `groupId: education.cccp`._
