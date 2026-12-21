<!-- master source — other languages are translations of this file -->
# bakery-gradle — Consumer Example

> Cloneable consumer of the `bakery-gradle` plugin — build-script setup and `site.yml` configuration for a static site generator built on **JBake 2.7.0 + Thymeleaf**, with data-free site structures, 22-language i18n, deterministic variant maintenance, LLM-assisted authoring and multi-target delivery.

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![License](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=License)](bakery-plugin/LICENCE)

- **Plugin version**: `0.0.85` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4
- **Publication**: Maven Central **and** Gradle Plugin Portal — same commit, tag `vX.Y.Z`

🌐 Languages: **EN** | [中文](README.consommateurs/README.zh.md) | [हिन्दी](README.consommateurs/README.hi.md) | [Español](README.consommateurs/README.es.md) | [Français](README.consommateurs/README.fr.md) | [العربية](README.consommateurs/README.ar.md) | [বাংলা](README.consommateurs/README.bn.md) | [Português](README.consommateurs/README.pt.md) | [Русский](README.consommateurs/README.ru.md) | [اردو](README.consommateurs/README.ur.md)

---

## What this repository is

This repository is a **ready-to-clone consumer example**: the root build applies the
published plugin exactly as an external project would, and shows the expected
`site.yml` configuration. The plugin itself lives in its own **independent build**
under [`bakery-plugin/`](bakery-plugin/README.md) (its own wrapper, settings,
version catalog, sources, tests and CI). The root never builds the plugin: it
consumes a published version.

```
.
├── build.gradle.kts              # consumer build — applies education.cccp.bakery
├── settings.gradle.kts           # rootProject.name = "bakery-gradle"
├── gradle/libs.versions.toml     # minimal consumer catalog (plugin versions)
├── site.yml                      # instance values and secrets (gitignored — never commit)
├── site/                         # JBake content, templates and assets (demo site)
├── maquette/                     # UI mock and client assets
└── bakery-plugin/                # independent plugin build (see its README for the task runner guide)
```

`site.yml` is **gitignored** and carries instance values (host, brand, repository,
tokens, providers). Versioned structure belongs in `site.model.yml` (see below).

## Quick start

```bash
git clone <repository-url>
cd bakery-gradle

./gradlew tasks                       # the consumer build resolves the published plugin
./gradlew bake                        # render the demo site with JBake
./gradlew serve                       # serve the baked site locally (port 8820)
```

To exercise a local build of the plugin instead of the published one:

```bash
cd bakery-plugin && ./gradlew publishToMavenLocal && cd ..
./gradlew tasks
```

## Consuming the plugin in a build script

`settings.gradle.kts` resolves the plugin from the standard repositories
(`mavenLocal()` lets a locally published build take precedence):

```kotlin
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        mavenLocal()
    }
}
```

`build.gradle.kts` applies the plugin and points it at the YAML configuration:

```kotlin
plugins {
    id("education.cccp.bakery") version "0.0.85"
}

bakery {
    configPath = file("site.yml").absolutePath
    language = "fr"
    ia {
        baseUrl = "http://localhost:11464"
        modelName = "gpt-oss:120b-cloud"
    }
}
```

`configPath` can also come from `gradle.properties` (`bakery.config.path=site.yml`)
or the command line (`-Pbakery.config.path=site.yml`). When `configPath` is
absent, missing or invalid, the plugin falls back to **scaffold-only mode**:
`generateSite`, `generateSiteFromIntention` and `deployProfile` stay available.
All other paths in `site.yml` (`bake.srcPath`, `pushPage.from`, `pushMaquette.from`,
`pushProfile.from`) are resolved relative to the configuration file directory.

## YAML configuration — `site.yml`

Top-level sections are optional: a site enables only what it declares. Secrets
belong here (the file is gitignored) and are masked in logs and reports.

### Baking and deployment

```yaml
bake:
  srcPath: "site"          # JBake source root (content, templates, assets)
  destDirPath: "bake"      # baked output, relative to the build directory
  cname: ""                # CNAME written into the Pages payload

pushPage:                  # GitHub Pages deployment (git push, JGit)
  from: "bake"
  to: "cvs"
  repo:
    name: "site-pages"
    repository: "https://github.com/<org>/<repo>.git"
    credentials:
      username: "<user>"
      password: "<token>"
  branch: "gh-pages"
  message: "publish site"

pushMaquette:              # optional: push the UI mock
  from: "maquette"
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "maquette"

pushProfile:               # optional: push profile files (README.adoc, …)
  from: "."
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "profile"
profileFiles: ["README.adoc"]

pushCiMirror:              # optional: publish site source + CI mirror to another repo
  from: "."
  to: "ci-mirror-push"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "ci mirror"
```

### Language and i18n

```yaml
language: "fr"             # active reference language
supportedLanguages: [fr, en, ar]   # optional restriction (N0 catalog: 22 languages)

i18n:
  mode: auto               # auto | baked | client | none
  sourceLanguage: "fr"
  languages: [fr, en, ar]  # empty = N0 catalog
  dictionaries: []         # client mode: i18n*.js paths (auto-detected by convention)
```

- `baked` — one variant tree per language under `{bake}/i18n/{lang}/`, each baked
  with its own head, Pagefind bundle and language switcher.
- `client` — a single tree plus JS dictionaries switched at runtime, with key
  coverage and publication parity.
- `none` — monolingual site.
- `auto` (default) — the layout decides (variants → `baked`, dictionaries →
  `client`, neither → `none`). An explicit mode that contradicts the tree is a
  configuration error (`verifyConfigurationMapping`).

### SEO, Netlify, DNS

```yaml
seo:                       # opt-in: inject canonical, hreflang, OG, Twitter, JSON-LD
  siteName: "<site name>"
  brand: "<brand>"
  defaultOgImage: "/img/og-default.png"
  twitterHandle: "@handle"
  websiteUrl: "https://example.org/"
  inLanguage: "fr"
  person:
    name: "<author>"
    url: "https://example.org/about/"
    jobTitle: "<title>"
    sameAs: ["https://github.com/<user>"]

netlify:                   # opt-in additive target (direct upload API)
  siteId: "<site-id>"      # never a secret
  tokenEnv: NETLIFY_AUTH_TOKEN   # NAME of the environment variable, never its value
  deploy:
    exclude: ["**/*.bak"]
    message: "bakery deploy"
    force: false
    dryRun: false
  verifyUrl: "https://example.org/"
  toml:
    enabled: false
    publishDir: ""
    notFound: "/404.html"
    securityHeaders: true
    redirects: false

dns:                       # opt-in OVH provisioning (dry-run by default)
  provider: "ovh"
  domain: "example.org"
  dryRun: true
  records:
    - { type: "A", name: "@", value: "185.199.108.153", ttl: 3600 }
    - { type: "CNAME", name: "www", value: "<org>.github.io.", ttl: 3600 }
  credentials: { applicationKey: "", applicationSecret: "", consumerKey: "" }
```

### Article images, contact security, site chrome

```yaml
images:                    # opt-in AI article cards / og:image (provider chain)
  enabled: false
  provider: "auto"         # auto | cloudflare-flux | huggingface | gemini | qwen-image | pollinations
  providerOrder: [cloudflare-flux, huggingface, gemini, qwen-image, pollinations]
  style: "editorial illustration, flat, clean"
  scope: "homepage"
  maxPerRun: 25
  width: 1024
  height: 1024
  force: false
  dryRun: false
  timeoutSeconds: 60
  # provider credentials are env-var NAMES (cloudflareAccountIdEnv, cloudflareTokenEnv,
  # huggingFaceTokenEnv, geminiApiKeyEnv, qwenApiKeyEnv) — never inline values

contact:                   # opt-in contact-form hardening scaffold
  enabled: false
  endpointUrl: ""
  firestoreCollection: "contacts"
  turnstile: { siteKey: "" }
  maxHpFields: 1
  minRenderTimeMs: 2500
  rateLimit: { perHour: 3, perDay: 30 }
  dailyGlobalCap: 50

theme:
  mode: "auto"             # auto | light | dark
  primaryColor: "#0d6efd"
  secondaryColor: "#6c757d"
  fontFamily: ""
  logoUrl: ""
  faviconUrl: ""

layout:
  layoutType: FULL_WIDTH   # FULL_WIDTH | SIDEBAR_LEFT | SIDEBAR_RIGHT | CENTERED
```

The legacy sections `firebase`, `googleForms`, `firebaseAuth`, `comments`,
`analytics`, `newsletter` and `ollama` remain supported with the same shape
(see `SiteConfiguration.kt`). `ollama` carries the LLM endpoint/model used by
translation tasks; the `bakery { ia { … } }` DSL is the preferred entry point.

## Data-free site structure — `site.model.yml`

A site can version a **structure contract** next to its gitignored `site.yml`.
The model contains no prose and no secret: identity values are `{{placeholders}}`
resolved from `site.yml` at execution time. Parsing is strict — an unknown key
fails loudly.

```yaml
schemaVersion: 1
mode: personal-brand      # basic | blog | personal-brand | pos | software-lib
identity:
  name: "{{site.name}}"
  host: "{{site.host}}"
  defaultLocale: fr
i18n:
  mode: baked             # auto | baked | client | none
  source: fr
  languages: [fr, en]
structure:
  bakeRoot: jbake
  content: content
  templates: templates
  assets: assets
  i18n: i18n
  maquette: maquette
sections:
  - { id: home, path: "", type: page, template: index }
  - { id: blog, path: blog, type: index, template: blog, content: blog.adoc }
templates:
  required: [index, page, post, blog, header, menu, footer, sitemap, feed]
  fragments: []
chrome:
  slots:
    header: { keys: [nav.blog, nav.contact] }
guards:
  artifactIntegrity: true
  languageCoverage: true
  referenceLanguage: true
  draftExclusion: true
  langSwitchReachability: true
```

Optional blocks:

- `subsite: { id, mount, parent }` — a sub-site mounted under a path (for example
  a documentation site under `/magic-stick/`) is an **instance** of an existing
  mode, not a new mode.
- `appearance:` — declares the appearance passes (contact legend, Pagefind scope,
  search wiring, hreflang, language switcher, header chrome, chrome surfaces,
  sitemap/robots SEO). Labels, slots, anchors and markers are site data.
- `deployment:` — deployment audit policy and artifact/diagram/language-coverage
  baselines consumed by `verifyDeployedSite`.
- `pos:` — only for `mode: pos`; holds the point-of-sale data (commerce pricing,
  trainings, workflows, brand book, Firebase/Firestore contracts), validated
  fail-fast.

Structure tasks (no `site.yml` required):

| Task | Purpose |
|------|---------|
| `generateSite -Pstructure=<mode>` | Deterministic scaffold from a mode (`basic`, `blog`, `personal-brand`, `pos`, `software-lib`) |
| `captureSiteStructure` | Derive a `site.model.yml` from a site (paths + `jbake.properties`, never content bodies, never `site.yml`) |
| `verifySiteStructure` | Contract guard: directories, templates, content, i18n layout, sub-site mount, privacy |
| `applySiteAppearance` | Apply the appearance passes declared in `appearance:` |
| `captureBakedStructure` / `compareBakedSite` | Fingerprint a baked tree and fail on structural drift (roles/slots, never prose) |
| `verifyBakedVariants` / `verifyBakedDiagrams` | Verify baked variants and rendered diagrams against the reference tree |
| `verifyDeployedSite` / `reportDeployedSite` | Audit the deployed artifact against the `deployment:` policy and baselines |

Useful properties: `-PsiteStructureRoot=<dir>` (default `.`),
`-PsiteStructureModel=<file>`, `-PsiteStructureForbiddenTerms=<csv>`,
`-PbakedStructureGolden=<file>`, `-PdeployedSiteReportDir=<dir>`,
`-PdeployedSiteWriteBaseline=true`.

## Everyday commands

```bash
./gradlew generateSite -Pstructure=pos            # deterministic scaffold
./gradlew verifySiteStructure -PsiteStructureRoot=.
./gradlew bake                                    # JBake reference tree
./gradlew bakeVariants                            # every deployable i18n variant
./gradlew pagefind                                # full-text search index
./gradlew serve                                   # local static server (port 8820, -PservePort)
./gradlew publishSite                             # bake (+ variants, pagefind) + deploy gh-pages
./gradlew publishSiteAll                          # every configured target (Pages + Netlify)
```

The complete task catalog (i18n translation, variant maintenance and reopening,
audits, images, Netlify, DNS) and every `-P` property are documented in the
[plugin guide](bakery-plugin/README.md).

## Prerequisites

- **Java** 25 (toolchain)
- **Gradle** 9.9.4+ (wrapper shipped in each consumer)
- **Node.js** 26 (Pagefind, Playwright, via the Gradle Node plugin `7.1.0`)
- **Ollama** for translation and authoring tasks — rotation `11437–11465`;
  `11435–11436` are forbidden; `11434` is reserved (explicit dogfooding only).
  Allowed models: `gpt-oss:120b-cloud`, `gemma4:31b-cloud`,
  `deepseek-v4.1-flash:cloud`. CI uses dedicated ports `11466–11467` with
  `qwen3:0.6b`.

## Troubleshooting

| Symptom | Fix |
|---------|-----|
| `configPath is not set` | Set `bakery { configPath = "site.yml" }`, `bakery.config.path` in `gradle.properties`, or `-Pbakery.config.path=...` |
| `Failed to parse configuration file` | Fix the YAML; the plugin falls back to scaffold-only |
| `Unknown site structure '<mode>'` | Use `basic`, `blog`, `personal-brand`, `pos` or `software-lib` |
| `i18n.mode=baked requires a variants tree` | Create `{bake}/i18n/{lang}/` or use `mode: auto` |
| `missing toc-title label` | Provide the site data file via `-PvariantTocTitleLabels=<file.properties>` |
| Netlify token missing | Export the environment variable named by `netlify.tokenEnv` |
| `Java heap space` | `export GRADLE_OPTS="-Xmx2g"` |
| Playwright Chromium missing | `./gradlew installPlaywright` |
| gh-pages push denied | Check the JGit credentials and `pushPage` in `site.yml` |

See [`bakery-plugin/AGENT.adoc`](bakery-plugin/AGENT.adoc) for governance and
[`bakery-plugin/README.md`](bakery-plugin/README.md) for the plugin task-runner
guide and internals.

## License

Apache License 2.0 — see [`bakery-plugin/LICENCE`](bakery-plugin/LICENCE).

---

_Part of the CCCP Education ecosystem — `groupId: education.cccp`._
