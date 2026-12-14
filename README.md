<!-- master source — other languages are translations of this file -->
# bakery-gradle — Consumer Guide

> Gradle plugin for static site generation — JBake + Thymeleaf, data-free site structures, i18n variants, deterministic repairs, Firebase Auth, Analytics, Knowledge Graph and LLM-assisted authoring.

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![License](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=License)](LICENCE)

- **Version**: `0.0.74` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4
- **Build**: `./gradlew build` · **Tests**: `./gradlew check` (JUnit 5 + Gradle TestKit + Cucumber + Playwright E2E)
- **Coverage**: ≥ 85 % (Kover `koverThresholdCheck`, wired into `check`)
- **Publication**: Maven Central **and** Gradle Plugin Portal — same commit, tag `vX.Y.Z`

🌐 Languages: **EN** | [中文](README.consommateurs/README.zh.md) | [हिन्दी](README.consommateurs/README.hi.md) | [Español](README.consommateurs/README.es.md) | [Français](README.consommateurs/README.fr.md) | [العربية](README.consommateurs/README.ar.md) | [বাংলা](README.consommateurs/README.bn.md) | [Português](README.consommateurs/README.pt.md) | [Русский](README.consommateurs/README.ru.md) | [اردو](README.consommateurs/README.ur.md)

---

## What it does

`bakery-gradle` generates, verifies and deploys a static site with **JBake 2.7.0**
(Thymeleaf templates, AsciiDoc/Markdown content). Beyond rendering it carries:

- **site structures** — reusable, data-free modes (`personal-brand`, `software-lib`,
  `pos`, `basic`, `blog`) that an instance describes in a versioned `site.model.yml`
  (identity in `{{placeholders}}`, never prose or secrets); `verifySiteStructure`
  is the guarantor, `generateSite -Pstructure=…` scaffolds deterministically;
- **i18n** — 22 languages (`contracts.i18n.LanguageCatalog`), variants under
  `i18n/{lang}/`, translation of articles/templates/client dictionaries, frozen
  bundles materialisation (`materializeTemplates`), SEO/Pagefind/lang-switch wiring;
- **deterministic repairs** — frontmatter (`:toc-title:`, `:jbake-lang:`, RTL),
  PlantUML labels, toc macro, table options, LLM sentinels, corrupted translations,
  and **work-state reopening** (frozen prose, broken/incomplete diagrams, refusals)
  so a converged delta retries exactly what is still wrong (Ink Economy Law);
- **delivery** — gh-pages (JGit) and an **additive** Netlify target, CI mirror,
  DNS provisioning, accessibility audit (WCAG/RGAA), Pagefind search, image cards;
- **LLM-assisted authoring** — article/theme/scaffold intentions through the
  shared LLM hub (LangChain4j + Ollama), opt-in and delta-only.

Part of the CCCP Education plugin ecosystem:

```
content (AsciiDoc/Markdown) ─► [bakery-gradle] bake ─► deploy (gh-pages / Netlify)
                                    ▲
     codebase-gradle (RAG) + graphify-gradle (KG) + LLM (Ollama) + plantuml/document
```

## Quick start

### 1. Apply the plugin (Central or Portal)

```kotlin
plugins {
    id("education.cccp.bakery") version "0.0.74"
}
```

### 2. Point at `site.yml`

```kotlin
bakery {
    configPath = file("site.yml").absolutePath
    language   = "fr"
    ia {
        baseUrl   = "http://localhost:11464"
        modelName = "gpt-oss:120b-cloud"
    }
}
```

`site.yml` (gitignored) carries the instance values and secrets (host, brand,
repository, tokens, providers). A **data-only site** also versions a
`site.model.yml` (mode, sections, templates, language shape, guards); the values
stay in `site.yml`, the structure is reviewable.

### 3. Generate, verify, bake, deploy

```bash
./gradlew generateSite -Pstructure=pos      # deterministic scaffold from a mode
./gradlew verifySiteStructure -PsiteStructureRoot=.   # structure contract guard
./gradlew bake                              # JBake render only
./gradlew publishSite                       # aggregate: bake + deploy gh-pages
```

## Available tasks

### Lifecycle and delivery

| Task | Group | Description |
|------|-------|-------------|
| `bake` | — | JBake render (reference tree) |
| `bakeVariants` | transform | Bake every deployable `i18n/{lang}/` variant |
| `publishSite` | publish | Aggregate: bake (+ variants, pagefind) + deploy gh-pages |
| `deploySite` / `deployMaquette` / `deployProfile` | deploy | Git push of baked output / maquette / profile |
| `generateNetlifyToml`, `deployNetlify`, `publishSiteNetlify`, `publishSiteAll` | deploy/publish | Additive Netlify target (direct API upload, shared payload) |
| `serve` | info | Serve the baked site locally |
| `provisionDns` | deploy | OVH DNS provisioning (idempotent, slots as data) |

### Site structures (data-free modes)

| Task | Group | Description |
|------|-------|-------------|
| `captureSiteStructure` | collect | Derive a `site.model.yml` from a site (no content bodies, no `site.yml`) |
| `verifySiteStructure` | verification | Contract guard: directories, templates, content, i18n layout, sub-site mount, privacy |
| `generateSite -Pstructure=…` | generate | Deterministic scaffold (`basic`, `blog`, `personal-brand`, `pos`, `software-lib`) |

### Content and i18n

| Task | Group | Description |
|------|-------|-------------|
| `generateSiteFromIntention` | generate | AI-assisted scaffold (opt-in) |
| `generateArticle` / `generateTheme` | generate | AI-assisted article / theme from an intention |
| `generateArticleImages` | generate | Article cards / `og:image` via a provider chain (Cloudflare, HuggingFace, Gemini, Qwen-Image, Pollinations) |
| `migrateToI18n` | transform | Migrate a site to `i18n/{lang}/` (extract hardcoded text, `messages_{lang}.properties`) |
| `migrateContentI18n` | transform | Delta translation of articles via `document-gradle` (block-aware) |
| `translateTemplates` / `materializeTemplates` | transform | Localise templates; materialise a deployable tree from a frozen bundle (zero LLM) |
| `translateI18nClient` | transform | Delta translation of client dictionaries (`i18n*.js`, nested catalogues) |
| `injectLangSwitch` / `injectSeo` / `localizeSeoHead` | transform | Same-page language selector, SEO chrome, per-variant head |
| `pagefind` / `validateSearchIndex` | transform / validate | Full-text search index and its guard |

### Variant maintenance (deterministic, no LLM)

| Task | Group | Description |
|------|-------|-------------|
| `scanVariantDefects` / `repairVariantDefects` | audit / transform | Frontmatter, PlantUML labels, toc macro, table options, sentinels (dry-run / write, idempotent) |
| `scanCorruptedTranslations` / `purgeCorruptedTranslations` | audit / transform | Reference-leak and LLM-sentinel corruption in articles **and** templates |
| `scanFrozenProse` / `reopenFrozenProse` | audit / transform | Articles still carrying reference prose verbatim |
| `scanBrokenDiagrams` / `reopenBrokenDiagrams` | audit / transform | Broken PlantUML labels (surgical: only the diagram block is retried) |
| `scanRefusals` / `reopenRefusals` | audit / transform | LLM refusals (block-level when the structure aligns) |
| `scanIncompleteDiagrams` / `reopenIncompleteDiagrams` | audit / transform | Diagrams still in the reference language; divergent articles neutralised |

`toc-title` labels are **site data** (`-PvariantTocTitleLabels=<file.properties>`);
a missing label fails with an actionable message.

### Audits and validation

| Task | Group | Description |
|------|-------|-------------|
| `accessibilityAudit` | audit | WCAG/RGAA audit of the baked site (JSON/ASCII) |
| `validateFirebaseConfig` | validate | Firebase configuration coherence |
| `verifyConfigurationMapping` | verification | YAML → `SiteConfiguration` mapping and secret masking |
| `installPlaywright` | verification | Install Chromium for E2E |

> **Scaffold-only mode**: when `configPath` is absent/invalid, `generateSite`,
> `generateSiteFromIntention` and `deployProfile` remain available. Set `configPath`
> via DSL, `gradle.properties` (`bakery.config.path=site.yml`) or
> `-Pbakery.config.path=...`.

## Prerequisites

- **Java** 25 (toolchain)
- **Gradle** 9.9.4+ (wrapper shipped in each consumer)
- **Node.js** 26 (Pagefind, Playwright, via the Gradle Node plugin `7.1.0`)
- **Ollama** — rotation `11437–11465`; `11435–11436` forbidden; `11434` reserved
  (explicit pilot dogfooding only). Models allowed: `gpt-oss:120b-cloud`,
  `gemma4:31b-cloud`, `deepseek-v4.1-flash:cloud`. CI uses dedicated ports
  `11466–11467` with `qwen3:0.6b`.
- **GPG** (Maven Central publication only)

## Build and test

```bash
./gradlew build                     # compile + test + functional + cucumber
./gradlew test                      # JUnit 5 unit tests
./gradlew functionalTest           # Gradle TestKit functional tests
./gradlew cucumberTest              # Cucumber BDD
./gradlew e2eTest                   # Playwright E2E (installs Chromium)
./gradlew check                     # functional + cucumber + kover (≥ 85 %)
./gradlew publishToMavenLocal       # local publication
./gradlew publishAggregationToCentralPortal --no-daemon   # Maven Central
./gradlew publishPlugins            # Gradle Plugin Portal
```

## Troubleshooting

| Symptom | Fix |
|---------|-----|
| `configPath is not set` | Set `bakery { configPath = "site.yml" }`, `gradle.properties`, or `-Pbakery.config.path=...` |
| `Failed to read site.yml` | Check the YAML; the plugin falls back to scaffold-only |
| `Java heap space` | `export GRADLE_OPTS="-Xmx2g"` |
| Playwright Chromium missing | `./gradlew installPlaywright` (auto-run by `e2eTest`) |
| Ollama connection refused | Check the port (`11437–11465`); `11435–11436` are forbidden |
| gh-pages push denied | Check the JGit SSH key and `site.yml` `pushPage` |
| Catalogue/plugin not found | The version must be **published** (Central + Portal) and pinned; a derived version is not a release |

See [`bakery-plugin/AGENT.adoc`](bakery-plugin/AGENT.adoc) for governance and
[`bakery-plugin/README.md`](bakery-plugin/README.md) for plugin internals.

## License

Apache License 2.0 — see [`bakery-plugin/LICENCE`](bakery-plugin/LICENCE).

---

_Part of the CCCP Education ecosystem — `groupId: education.cccp`._
