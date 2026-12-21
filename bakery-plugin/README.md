<!-- master source — other languages are translations of this file -->
# bakery-gradle — Plugin Guide

> Task-runner guide and internals for the `bakery-plugin` Gradle plugin — every task, its configuration, publication channels and module layout. For the build-script setup and the YAML consumer example, see the [root README](../README.md).

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![Coverage](https://img.shields.io/static/v1?label=coverage&message=%E2%89%A585%25&color=green)]()
[![License](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=License)](LICENCE)

- **Version**: `0.0.85` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4 · conventions `education.cccp.build.*` 0.0.32
- **Publication**: Maven Central (nmcp) **and** Gradle Plugin Portal (`publishPlugins`) — same commit, tag `vX.Y.Z`
- **Build**: `./gradlew build` · **Tests**: `./gradlew check` · **Coverage gate**: `koverThresholdCheck` (≥ 85 %)

🌐 Languages: **EN** | [中文](README.plugin/README.zh.md) | [हिन्दी](README.plugin/README.hi.md) | [Español](README.plugin/README.es.md) | [Français](README.plugin/README.fr.md) | [العربية](README.plugin/README.ar.md) | [বাংলা](README.plugin/README.bn.md) | [Português](README.plugin/README.pt.md) | [Русский](README.plugin/README.ru.md) | [اردو](README.plugin/README.ur.md)

---

## Applying the plugin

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

With a valid `configPath` the full pipeline is registered; without it (or when
the file is missing/invalid) the plugin enters **scaffold-only mode**
(`generateSite`, `generateSiteFromIntention`, `deployProfile`). Structure,
appearance, baked-verification and variant-maintenance tasks are registered
**unconditionally**: they never require `site.yml`, the site supplies its data.

Command line: `./gradlew <task>` — add `-P<property>=<value>` for the properties
listed in each section. `gradle.properties` is honoured for
`bakery.config.path=site.yml`.

## Consuming through runner-gradle (N3)

[`runner-gradle`](../../runner-gradle) is the thin workspace orchestrator (N3) that applies
the published plugin and points it at one site at a time. A site repository is
**data-only** (`site.yml`, `site.model.yml`, `jbake/`, `maquette/`) — it carries no Gradle
build of its own. The runner resolves the plugin through the published workspace catalog
(`ws.plugins.bakery`) and wires the configuration for the site named by `-PsiteName`:

- `-PsiteName=<domain>` (required) — selects the site; the config path becomes
  `$OFFICE_PATH/sites/<domain>/site.yml` (`OFFICE_PATH` defaults to `~/workspace/office`).
- `-Pchannel=central|jitpack` — publication channel used for catalog/plugin resolution
  (default `central`).
- Every bakery `-P` property passes through untouched (`-Pstructure=…`,
  `-PsiteStructureRoot=…`, `-PvariantLanguages=…`, `-PvariantTocTitleLabels=…`, …).
- Opt-in LLM forwarding: `-PllmSingleEndpoint=<url>` (with `-PllmModel=<name>`) sets an
  explicit `ia { }` endpoint, `-PllmPlantumlModel=<name>` routes the diagram model, and
  `-PiaParseRepairEnabled=true` enables assisted parse repair.

Run from `runner-gradle/`:

```bash
./gradlew -PsiteName=talaria verifySiteStructure
./gradlew -PsiteName=talaria bake
./gradlew -PsiteName=talaria serve
./gradlew -PsiteName=talaria publishSite
./gradlew -PsiteName=talaria scanVariantDefects
```

The runner pins the workspace catalog/BOM so every site baked through N3 resolves the same
published plugin and dependency set. A direct consumer build (the [root README](../README.md)
example) applies the plugin itself; both paths exercise the same tasks and the same
`site.yml` / `site.model.yml` contract.

## Task catalog

### Lifecycle and delivery

| Task | Group | What it does |
|------|-------|--------------|
| `bake` | — | JBake reference render |
| `bakeVariants` | transform | Bake every deployable `i18n/{lang}/` variant with the diagram-capable engine |
| `pagefind` | transform | Index the baked tree with Pagefind (per language) |
| `validateSearchIndex` | validate | Guard: one non-empty index per staged language |
| `serve` | info | Static server for the baked tree (reference + variants). `-PservePort` (default `8820`) |
| `publishSite` | publish | Aggregate: `bake` + `deploySite` + `accessibilityAudit` |
| `deploySite` / `deployMaquette` / `deployProfile` | deploy | JGit push of the baked tree / UI mock / profile files |
| `pushCiMirror` | deploy | Publish the site source + CI mirror overlay (`pushCiMirror` section) |
| `deployNetlify` | deploy | Direct-upload deploy to Netlify (digest-aware, `dryRun` available) |
| `publishSiteNetlify` | publish | `bake` + `deployNetlify` + `accessibilityAudit` |
| `publishSiteAll` | publish | Every configured target (Pages + Netlify) |
| `generateNetlifyToml` | deploy | Write `netlify.toml`, `_headers`, `_redirects` (opt-in output only) |
| `provisionDns` | deploy | Reconcile OVH DNS records against the `dns:` section (dry-run by default) |

### Site structures and data-only verification

| Task | Group | Contract and configuration |
|------|-------|----------------------------|
| `generateSite` | generate | Deterministic scaffold. `-Pstructure=basic\|blog\|personal-brand\|pos\|software-lib` |
| `captureSiteStructure` | — | Derive a `site.model.yml` from paths and `jbake.properties` (never bodies, never `site.yml`) |
| `verifySiteStructure` | — | Structure contract guard. `-PsiteStructureRoot` (default `.`), `-PsiteStructureModel` (default `<root>/site.model.yml`), `-PsiteStructureForbiddenTerms` (CSV) |
| `applySiteAppearance` | — | Run the appearance passes declared in `site.model.yml` `appearance:` |
| `captureBakedStructure` / `compareBakedSite` | verification | Structural golden manifest and drift guard. `-PbakeDir` (default `build/bake`), `-PbakedStructureGolden` |
| `verifyBakedVariants` / `verifyBakedDiagrams` | — | Verify baked variants and diagrams. `-PverifyBakeDir`, `-PverifyReferenceDir`, `-PverifyLanguages` (CSV), `-PverifyBaselineFile` |
| `verifyDeployedSite` / `reportDeployedSite` | — | Audit the deployed artifact against `site.model.yml` `deployment:`. `-PsiteStructureRoot`, `-PsiteStructureModel`, `-PdeployedSiteReportDir`, `-PdeployedSiteWriteBaseline=true` |

### Content and i18n

| Task | Group | What it does |
|------|-------|--------------|
| `generateSiteFromIntention` / `generateArticle` / `generateTheme` | generate | LLM-assisted scaffold, article and theme from the DSL intentions |
| `generateArticleImages` | generate | Article cards / `og:image` from the provider chain (opt-in, manifest-cached) |
| `migrateToI18n` | transform | Migrate templates to `i18n/{lang}/`, extract messages (`i18nMigration {}`) |
| `migrateContentI18n` | transform | Delta translation of articles via `document-gradle` (`contentI18nMigration {}`), block-aware, block retry on `PENDING` |
| `translateTemplates` / `materializeTemplates` | transform | Localise templates; materialise a deployable tree from a frozen bundle (zero LLM) |
| `translateI18nClient` | transform | Delta translation of JS dictionaries (`i18nClient {}`), nested catalogues supported |
| `injectLangSwitch` / `injectSeo` / `localizeSeoHead` | transform | Same-page language selector, SEO chrome, per-variant localised `<head>` |
| `injectRtlDirection` | transform | Add `:jbake-lang:` and RTL direction (`ar`, `ur`, `fa`) to translated articles |
| `scaffoldContactSec` | transform | Hardened contact form scaffold (Turnstile, rate limit, honeypot, PoW) |
| `generatePivotYaml` | transform | Convert an AsciiDoc file to the YAML pivot (structure/content split) |

LLM response quality guard: a refusal or reasoning leak is a translation failure,
never a written file (`LlmResponseQuality`). `ia {}` options: `baseUrl`,
`modelName`, `timeout`, `enabled`, `plantumlModelName` (dedicated
diagram model), `parseRepairEnabled` (opt-in assisted parse repair).

### Variant maintenance and reopening (deterministic, no LLM)

| Task pair | Predicate |
|-----------|-----------|
| `scanVariantDefects` / `repairVariantDefects` | Structural frontmatter, PlantUML label, toc macro, table options, LLM sentinels |
| `scanCorruptedTranslations` / `purgeCorruptedTranslations` | Reference leak / model sentinel in articles **and** templates |
| `scanFrozenProse` / `reopenFrozenProse` | Reference prose still verbatim |
| `scanBrokenDiagrams` / `reopenBrokenDiagrams` | Raw newline in a quoted PlantUML label (surgical block retry) |
| `scanRefusals` / `reopenRefusals` | LLM refusal (block-level when the structure aligns) |
| `scanIncompleteDiagrams` / `reopenIncompleteDiagrams` | Diagram still in the reference language; divergent articles neutralised |
| `reportConvergence` | Per-language convergence report (`build/bakery/convergence-report.adoc`) |

Configuration: `-PvariantBakeRoot` (default `jbake`), `-PvariantLanguages` (CSV,
default: every variant), `-PreferenceLanguage` (default `fr`),
`-PvariantTocTitleLabels` (default `i18n/toc-title-labels.properties`),
`-PconvergenceSiteName`. Reports go to `build/bakery/*.txt`; every write is
delta-only (Ink Economy Law). A missing `toc-title` label fails with an
actionable message.

### Audits and validation

| Task | Group | What it does |
|------|-------|--------------|
| `accessibilityAudit` | audit | WCAG/RGAA audit of the baked site (JSON/ASCII) — `a11y {}` DSL |
| `validateFirebaseConfig` | validate | Firebase configuration coherence |
| `verifyConfigurationMapping` | verification | YAML → `SiteConfiguration` mapping, secret masking, i18n mode coherence |
| `collectSiteConfig` | collect | Initialise Bakery configuration |
| `collectSiteContext` | collect | Site context → `build/bakery/metadata.json` |
| `collectAugmentedContext` | collect | Augmented context (segregation + enrichment + budget) → `build/bakery/augmented-context.json` |
| `installPlaywright` | verification | Install Chromium for E2E |

## DSL reference — `bakery { … }`

Top-level properties: `configPath`, `sitesBaseDir`, `siteName`, `siteType`
(`blog`/`basic`), `language`, `supportedLanguages`. Sub-blocks:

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

Default `dryRun = true` on translation intentions: an accidental invocation never
calls the metered LLM. The `-P` overrides mirror these fields
(`contentI18nSource`, `contentI18nOutput`, `contentI18nTargetLangs`,
`contentI18nDryRun`, `i18nClientSource`, `i18nClientTargetLangs`,
`materializeSourceLang`, `templateSourceLang`, `templateTargetLangs`, …).

## Site structures (data-free modes)

A **mode** lives in `src/main/resources/site-<mode>/` (jbake.properties, demo
content, parameterised templates, `site.model.yml` with placeholders, assets).
An **instance** versions a data-free `site.model.yml` (mode, identity
placeholders, sections, templates, chrome slots, i18n shape, guards, optional
`subsite`, `appearance`, `deployment`, `pos`) next to its gitignored `site.yml`.

| Mode | Typical shape |
|------|---------------|
| `basic` | minimal site (index, about, contact) |
| `blog` | blog with articles, tags, archives |
| `personal-brand` | personal site with blog, sections and chrome guards |
| `pos` | point-of-sale site: catalogue, offer, checkout, payment-return, legal, contact; `pos:` data block |
| `software-lib` | software library / documentation site; supports sub-site mounts |

Sub-site (for example a documentation site mounted under `/magic-stick/`) is an
**instance** overlay of `software-lib` (`subsite { id, mount, parent }`), not a
new mode. The scaffold resources are privacy-guarded (`SiteStructurePrivacyGuard`)
and `captureSiteStructure` never reads content bodies or `site.yml`.

## Variant maintenance reports and configuration

All maintenance/reopen tasks honour the variant layout (`VariantLayout`):
`referenceContent`, `blog`, `blockChecksums`, variants under `{bake}/i18n/{lang}/`.
The rules are data-driven (labels from the site's `toc-title-labels.properties`,
reference language and bake root from properties), so the same plugin serves
monolingual, baked-i18n and client-i18n sites.

## Version and channels

- The plugin self-version is derived from the published workspace catalogue
  (`ws.versions.bakery.plugin`); `-Pversion` overrides it for a tag-driven build.
- `-Pchannel=central` (default) resolves `education.cccp:*` via Maven Central and
  publishes to Central + Plugin Portal. `-Pchannel=jitpack` is the legacy,
  disabled-by-default projection (never mixed with Central coordinates).
- A version is **published** only when it exists on the channel; a derived
  version is not a release (`BakeryPluginPublicationTest` guards this).

## N0 contracts (MEMPHIS)

Contracts are resolved from `education.cccp:workspace-catalog` (single source of
versions) and consumed through the `ws` catalog / BOM platform:

| Contract | Provides |
|----------|----------|
| `agent-contracts` | Epic, UserStory, GradleTask, AgentState |
| `codebase-contracts` | ContextChannel, ChannelBudget, CompositeContext |
| `i18n-contracts` | SupportedLanguage, LanguageCatalog (22 languages), I18nConfig, LocaleResolver, MessageBundle |
| `ocr-contracts` | OcrEngine, OcrRequest, OcrResult |
| `plantuml-contracts` | diagram ownership / translation port |
| `pipeline-contracts`, `runtime-contracts`, `llm-pool-contracts` | release notes, runtime session contract, LLM pool |

## Key dependencies

- **JBake** `2.7.0` + `jbake-gradle-plugin` `5.5.0` — static site engine
- **Thymeleaf** `3.0.14.RELEASE` — template rendering tests
- **JGit** `7.8.0` (core + ssh + archive) + **xz** `1.12` — gh-pages deployment
- **AsciidoctorJ Diagram** `3.2.1` + PlantUML `1.2026.2` — diagrams
- **LangChain4j** `1.22.0` + Ollama — LLM service (intentions, translation)
- **Arrow-kt** `2.3.0` — functional core (Either/NonEmptyList) at the seams
- **Rome** `2.1.0` — RSS parsing
- **Node Gradle plugin** `7.1.0` (Node 26) — Pagefind + Playwright
- **Playwright** `1.52.0` — E2E
- **Jackson** `2.21.2` (kotlin + yaml) — YAML/JSON
- **Mockito** `6.2.3` / `5.23.0`, **AssertJ** `3.27.7`, **JUnit Platform** `1.14.3`,
  **Cucumber** `7.34.3`, **Kover** `0.9.8`

## Module layout

```
bakery-plugin/
├── src/main/kotlin/bakery/
│   ├── BakeryPlugin.kt              # entry point — registers tasks (structure/verification/maintenance unconditional, rest afterEvaluate)
│   ├── BakeryExtension.kt           # DSL (configPath, ia, theme, a11y, netlify, images, intentions…)
│   ├── BakeryConstants.kt           # task groups and the shared language catalog
│   ├── SiteConfiguration.kt         # site.yml model (bake, push*, firebase, seo, netlify, dns, images, i18n, contact…)
│   ├── SiteTaskRegistrar.kt         # bake, generateSite, pagefind, serve, validateSearchIndex, collectSiteConfig
│   ├── ContentTaskRegistrar.kt      # generate*, migrate*, translate*, inject*, materialize*, scaffoldContactSec, bakeVariants
│   ├── DeployTaskRegistrar.kt       # deploySite/Maquette/Profile, pushCiMirror, publishSite
│   ├── LensTaskRegistrar.kt         # collectSiteContext / collectAugmentedContext
│   ├── DnsTaskRegistrar.kt          # provisionDns (OVH)
│   ├── site/structure/              # data-free modes: model, validator, capturer, verifier, privacy guard, tasks
│   ├── site/appearance/             # applySiteAppearance (chrome, pagefind scope, search wiring, hreflang, langswitch, seo)
│   ├── site/golden/                 # captureBakedStructure / compareBakedSite
│   ├── site/deploy/                 # verifyDeployedSite / reportDeployedSite
│   ├── verify/                      # verifyBakedVariants / verifyBakedDiagrams
│   ├── pos/                         # point-of-sale model (PosSpec, validator, brand/commerce/firebase specs)
│   ├── i18n/
│   │   ├── repair/                  # deterministic repairs + VariantMaintenanceTaskRegistrar
│   │   ├── variant/                 # VariantLayout, VariantWorkState, VariantDeployability, bakeVariants, convergence report
│   │   │   └── reopen/              # FrozenProseReopener, BrokenDiagramReopener, RefusalReopener, IncompleteDiagramReopener
│   │   ├── audit/                   # ArtifactIntegrity, ChromeContract, LanguageCoverageAuditor, DraftExclusionAudit, ReferenceLanguageAudit, RefusalCatalog
│   │   ├── client/                  # client i18n (dictionaries, key/coverage/template/catalogue audits)
│   │   ├── shared/                  # LabelCatalogReader
│   │   └── model/                   # I18nMode, SiteModel, SiteModelResolver
│   ├── seo/ search/ langswitch/     # hreflang/canonical, Pagefind wiring/scope, page-aware switcher + reachability
│   ├── image/                       # provider chain (Cloudflare FLUX, HuggingFace, Gemini, Qwen-Image, Pollinations)
│   ├── netlify/                     # additive deploy target (planner, API client, toml)
│   ├── a11y/                        # WCAG/RGAA audit (rules, contrast, DSL)
│   ├── llm/                         # LlmService / Ollama pool, IaConfig
│   ├── article/ theme/ scaffold/    # intention DSLs
│   ├── contact/ dns/ tree/ pivot/ serve/ # contact hardening, OVH client, site tree, pivot, static server
│   └── util/                        # Slugify, JsonEscape, analytics/firebase/forms DSLs
├── src/functionalTest/kotlin/       # Gradle TestKit functional tests (sharded A–F in CI)
├── src/e2eTest/kotlin/              # Playwright E2E
├── src/test/{kotlin,features,scenarios}  # JUnit 5 + Cucumber BDD (8 BDD shards in CI)
└── gradle/libs.versions.toml        # local catalog (self version + channel projection)
```

## CI

- `test.yml` runs `ci/run.sh test` (unit) + **8 BDD shards** + **6 functional
  shards** + a POS fixture job + Node + E2E + a merged Kover coverage job; shard
  coverage and lint gates are derived from the build script
  (`BakeryCucumberShardCoverageTest`).
- Lint: `ktlintCheck` with an **empty** baseline; a violation is a real failure.
- Local rule: **compile/bake locally, tests in CI**; a red CI is the only proof.

## LLM endpoint

Translation and authoring tasks use an Ollama-compatible endpoint configured through
`bakery { ia { baseUrl, modelName, timeout, enabled } }` (Ollama's default endpoint is
`http://localhost:11434`). The model choice and credentials are instance-level
configuration and stay out of the repository.

## Deployment targets (Pages + Netlify)

`deploySite` (Git push, served by GitHub Pages) is unchanged. Netlify is an
**additive** target: a site without a `netlify:` section sees no new task.

```yaml
# site.yml — optional
netlify:
  siteId: "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"   # never a secret
  tokenEnv: NETLIFY_AUTH_TOKEN                      # NAME of the env variable
  deploy:
    exclude: ["**/*.bak"]
    message: "bakery deploy"
    force: false
    dryRun: false
  verifyUrl: "https://example.org/"                 # optional live smoke
  toml:
    enabled: false                                  # netlify.toml + _headers/_redirects
```

Rules:
- The payload is **shared**: `build/<bake.destDirPath>` survives `deploySite`
  (only the temporary Git repo is removed), so both targets ship the same tree.
- `CNAME`, `**/*.bak` and any `.git` directory are never part of a Netlify
  payload.
- Cascade: CLI (`-Pbakery.netlify.*`) > `gradle.properties` > DSL > `site.yml`
  > defaults; the token is an environment variable **name**, never a value.

## Build, test and publish

```bash
./gradlew build                                   # compile + unit + functional + BDD
./gradlew test                                    # JUnit 5 unit tests
./gradlew functionalTest                          # Gradle TestKit functional tests
./gradlew cucumberTest                            # Cucumber BDD
./gradlew e2eTest                                 # Playwright E2E (installs Chromium)
./gradlew check                                   # functional + cucumber + kover (≥ 85 %)
./gradlew publishToMavenLocal -Pchannel=central   # local publication
./gradlew publishAggregationToCentralPortal -Pchannel=central   # Maven Central
./gradlew publishPlugins -Pchannel=central        # Gradle Plugin Portal
```

## License

Apache License 2.0 — see [`LICENCE`](LICENCE).

---

_Part of the CCCP Education ecosystem — `groupId: education.cccp`._
