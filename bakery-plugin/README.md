<!-- master source — other languages are translations of this file -->
# bakery-gradle — Plugin Internals

> Developer & contributor guide for the `bakery-plugin` Gradle plugin.

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![Coverage](https://img.shields.io/static/v1?label=coverage&message=%E2%89%A585%25&color=green)]()
[![License](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=License)](LICENCE)

- **Version**: `0.0.74` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4 · conventions `education.cccp.build.*` 0.0.29
- **Publication**: Maven Central (nmcp) **and** Gradle Plugin Portal (`publishPlugins`) — same commit/tag
- **Build**: `./gradlew build` · **Tests**: `./gradlew check` · **Coverage gate**: `koverThresholdCheck` (≥ 85 %)

🌐 Languages: **EN** | [中文](README.plugin/README.zh.md) | [हिन्दी](README.plugin/README.hi.md) | [Español](README.plugin/README.es.md) | [Français](README.plugin/README.fr.md) | [العربية](README.plugin/README.ar.md) | [বাংলা](README.plugin/README.bn.md) | [Português](README.plugin/README.pt.md) | [Русский](README.plugin/README.ru.md) | [اردو](README.plugin/README.ur.md)

---

## Module layout

```
bakery-plugin/
├── src/main/kotlin/bakery/
│   ├── BakeryPlugin.kt              # entry point — registers tasks (structure/maintenance/reopen unconditional, rest afterEvaluate)
│   ├── BakeryExtension.kt           # DSL (configPath, ia, theme, a11y, article/scaffold/i18n intentions, augmentedContext…)
│   ├── BakeryConstants.kt           # task groups (generate/deploy/publish/transform/info/collect/validate/audit)
│   ├── SiteConfiguration.kt         # site.yml model (bake, pushPage, pushMaquette, netlify, ollama…)
│   ├── SiteTaskRegistrar.kt         # bake, generateSite, pagefind, serve, validateSearchIndex, collectSiteConfig
│   ├── ContentTaskRegistrar.kt      # generateArticle/Theme/FromIntention, migrateToI18n, migrateContentI18n,
│   │                                #   translateTemplates, materializeTemplates, translateI18nClient, injectLangSwitch/Seo
│   ├── DeployTaskRegistrar.kt       # deploySite/Maquette/Profile, publishSite, ci-mirror
│   ├── LensTaskRegistrar.kt         # collectSiteContext / collectAugmentedContext (LENtille)
│   ├── DnsTaskRegistrar.kt          # provisionDns (OVH)
│   ├── site/structure/              # data-free site modes: model YAML, validator, capturer, verifier,
│   │                                #   captureSiteStructure / verifySiteStructure / generateSite -Pstructure
│   ├── i18n/
│   │   ├── repair/                  # deterministic repairs + Gradle entry points:
│   │   │                            #   VariantFrontMatterRepairer, VariantDefectRepairer, PlantumlLabelJoiner,
│   │   │                            #   PlantumlProseFragmentExtractor, CorruptedTranslation{Detector,Scanner,Purger},
│   │   │                            #   HeaderChromeRepair (+ markers in data), VariantMaintenanceTaskRegistrar
│   │   ├── variant/                 # VariantLayout, VariantWorkState, VariantDeployability, bakeVariants…
│   │   │   └── reopen/              # FrozenProseReopener, BrokenDiagramReopener, RefusalReopener,
│   │   │                            #   IncompleteDiagramReopener, BrokenPlantumlBlock, VariantReopenTaskRegistrar
│   │   ├── audit/                   # ArtifactIntegrity, ChromeContract, LanguageCoverageAuditor,
│   │   │                            #   DraftExclusionAudit, ReferenceLanguageAudit, RefusalCatalog,
│   │   │                            #   PlantumlFrenchResidue
│   │   ├── client/                  # client i18n (dictionaries, key/coverage/template/catalogue audits)
│   │   ├── shared/                  # LabelCatalogReader
│   │   └── model/                   # I18nMode, SiteModel, SiteModelResolver
│   ├── seo/ search/ langswitch/     # hreflang/canonical, Pagefind wiring/scope, page-aware switcher + reachability
│   ├── image/                       # provider chain (Cloudflare FLUX, HuggingFace, Gemini, Qwen-Image, Pollinations)
│   ├── netlify/                     # additive deploy target (planner, API client, toml)
│   ├── a11y/                        # WCAG/RGAA audit (rules, contrast, DSL)
│   ├── llm/                         # LlmService / Ollama pool, IaConfig (rotation)
│   ├── article/ theme/ scaffold/    # intention DSLs
│   ├── tree/ pivot/ serve/ dns/     # site tree, pivot parsing, static server, OVH client
│   └── util/                        # Slugify, JsonEscape, analytics/firebase/forms DSLs
├── src/functionalTest/kotlin/       # Gradle TestKit functional tests (sharded A–F in CI)
├── src/e2eTest/kotlin/              # Playwright E2E
├── src/test/{kotlin,features,scenarios}  # JUnit 5 + Cucumber BDD (8 BDD shards in CI)
└── gradle/libs.versions.toml        # local catalog (self version + channel projection)
```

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

## Site structures (data-free modes)

A **mode** lives in `src/main/resources/site-<mode>/` (jbake.properties, demo
content, parameterised templates, `site.model.yml` with placeholders, assets).
An **instance** versions a data-free `site.model.yml` (mode, sections, templates,
chrome slots, i18n shape, guards) next to its gitignored `site.yml`.

| Task | Contract |
|------|----------|
| `captureSiteStructure` | derive the model from paths + `jbake.properties` (never content bodies, never `site.yml`) |
| `verifySiteStructure` | guarantor: contract, directories, templates/content, i18n layout, sub-site mount, privacy |
| `generateSite -Pstructure=…` | deterministic scaffold (no LLM) |

Sub-site (e.g. magic-stick under `/magic-stick/`) is an **instance** of
`software-lib`, not a new mode.

## Variant maintenance and reopening

All tasks are registered **unconditionally** (no `site.yml` required); the site
supplies its data, never the rule.

| Task pair | Predicate |
|-----------|-----------|
| `scanVariantDefects` / `repairVariantDefects` | structural frontmatter, PlantUML label, toc macro, table options, LLM sentinels |
| `scanCorruptedTranslations` / `purgeCorruptedTranslations` | reference leak / model sentinel, articles **and** templates |
| `scanFrozenProse` / `reopenFrozenProse` | reference prose still verbatim |
| `scanBrokenDiagrams` / `reopenBrokenDiagrams` | raw newline in a quoted PlantUML label (surgical block retry) |
| `scanRefusals` / `reopenRefusals` | LLM refusal (block-level when the structure aligns) |
| `scanIncompleteDiagrams` / `reopenIncompleteDiagrams` | diagram still in the reference language; divergent articles neutralised |

Configuration: `-PvariantBakeRoot` (default `jbake`), `-PvariantLanguages` (CSV),
`-PreferenceLanguage` (default `fr`), `-PvariantTocTitleLabels` (site data file).
Reports go to `build/bakery/*.txt`; every write is delta-only (Ink Economy Law).

## CI

- `test.yml` runs `ci/run.sh test` (unit) + **8 BDD shards** + **6 functional
  shards** + Node + E2E + a merged Kover coverage job; shard coverage and lint
  gates are derived from the build script (`BakeryCucumberShardCoverageTest`).
- Lint: `ktlintCheck` with an **empty** baseline; a violation is a real failure.
- Local rule: **compile/bake locally, tests in CI**; a red CI is the only proof.

## Ollama instances (global constraint)

- `11435–11436`: forbidden. `11434`: reserved (explicit pilot dogfooding only).
- Rotation: `11437–11465`. CI integration tests: `11466–11467` + `qwen3:0.6b`
  (`OLLAMA_TEST_PORT` / `OLLAMA_TEST_MODEL`).
- Models allowed: `gpt-oss:120b-cloud`, `gemma4:31b-cloud`,
  `deepseek-v4.1-flash:cloud`. Bakery default: `http://localhost:11464`.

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

| Task | What it does |
|------|--------------|
| `deployNetlify` | Ships the baked tree to the Netlify API (direct upload, no rebuild). |
| `publishSiteNetlify` | `bake` + `deployNetlify` + `accessibilityAudit`. |
| `publishSiteAll` | `publishSite` + `publishSiteNetlify` (only when a Git target is configured). |
| `generateNetlifyToml` | Writes `netlify.toml` / `_headers` / `_redirects` (output only, opt-in). |

Rules:
- The payload is **shared**: `build/<bake.destDirPath>` survives `deploySite`
  (only the temporary Git repo is removed), so both targets ship the same tree.
- `CNAME`, `**/*.bak` and any `.git` directory are never part of a Netlify payload.
