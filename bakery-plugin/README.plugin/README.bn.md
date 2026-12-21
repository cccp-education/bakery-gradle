<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — প্লাগইন গাইড

> Gradle প্লাগইন `bakery-plugin`-এর টাস্ক-রানার গাইড ও internals — প্রতিটি কাজ, তার কনফিগারেশন, প্রকাশনা চ্যানেল ও মডিউল লেআউট। বিল্ড-স্ক্রিপ্ট সেটআপ ও YAML কনজিউমার উদাহরণের জন্য [রুট README](../../README.md) দেখুন।

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![Coverage](https://img.shields.io/static/v1?label=coverage&message=%E2%89%A585%25&color=green)]()
[![License](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=License)](../LICENCE)

- **সংস্করণ**: `0.0.85` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4 · conventions `education.cccp.build.*` 0.0.32
- **প্রকাশনা**: Maven Central (nmcp) **এবং** Gradle Plugin Portal (`publishPlugins`) — একই commit, tag `vX.Y.Z`
- **Build**: `./gradlew build` · **Tests**: `./gradlew check` · **Coverage gate**: `koverThresholdCheck` (≥ 85 %)

🌐 ভাষা: [English](../README.md) | [中文](README.zh.md) | [हिन्दी](README.hi.md) | [Español](README.es.md) | [Français](README.fr.md) | [العربية](README.ar.md) | **বাংলা** | [Português](README.pt.md) | [Русский](README.ru.md) | [اردو](README.ur.md)

---

## প্লাগইন প্রয়োগ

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

বৈধ `configPath` থাকলে সম্পূর্ণ pipeline নিবন্ধিত হয়; না থাকলে (বা ফাইল অনুপস্থিত/অবৈধ হলে)
প্লাগইন **scaffold-only মোডে** যায় (`generateSite`, `generateSiteFromIntention`,
`deployProfile`)। কাঠামো, appearance, baked-verification ও ভ্যারিয়েন্ট-রক্ষণাবেক্ষণ কাজ
**শর্তহীনভাবে** নিবন্ধিত হয়: তারা কখনো `site.yml` চায় না, সাইট তার ডেটা দেয়।

কমান্ড লাইন: `./gradlew <task>` — প্রতিটি সেকশনে তালিকাভুক্ত properties-এর জন্য
`-P<property>=<value>` যোগ করুন। `gradle.properties`-এ `bakery.config.path=site.yml` সম্মানিত।

## runner-gradle (N3) দিয়ে ব্যবহার

[`runner-gradle`](../../../runner-gradle) হলো workspace-এর পাতলা অর্কেস্ট্রেটর (N3), যা
প্রকাশিত প্লাগইন প্রয়োগ করে এবং একবারে একটি সাইটের দিকে নির্দেশ করে। একটি সাইট রিপোজিটরি
**data-only** (`site.yml`, `site.model.yml`, `jbake/`, `maquette/`) — এর নিজস্ব কোনো
Gradle build থাকে না। runner প্রকাশিত workspace ক্যাটালগ (`ws.plugins.bakery`) থেকে
প্লাগইন resolve করে এবং `-PsiteName`-নির্দিষ্ট সাইটের কনফিগারেশন ওয়্যার করে:

- `-PsiteName=<domain>` (আবশ্যক) — সাইট বেছে নেয়; কনফিগ পথ হয়
  `$OFFICE_PATH/sites/<domain>/site.yml` (`OFFICE_PATH` ডিফল্ট `~/workspace/office`)।
- `-Pchannel=central|jitpack` — ক্যাটালগ/প্লাগইন resolution-এর প্রকাশনা চ্যানেল (ডিফল্ট `central`)।
- প্রতিটি bakery `-P` property অপরিবর্তিত পাস হয় (`-Pstructure=…`,
  `-PsiteStructureRoot=…`, `-PvariantLanguages=…`, `-PvariantTocTitleLabels=…`, …)।
- Opt-in LLM forwarding: `-PllmSingleEndpoint=<url>` (সাথে `-PllmModel=<name>`) স্পষ্ট
  `ia { }` endpoint সেট করে, `-PllmPlantumlModel=<name>` diagrams মডেল রাউট করে, এবং
  `-PiaParseRepairEnabled=true` assisted parse repair সক্রিয় করে।

`runner-gradle/` থেকে চালান:

```bash
./gradlew -PsiteName=talaria verifySiteStructure
./gradlew -PsiteName=talaria bake
./gradlew -PsiteName=talaria serve
./gradlew -PsiteName=talaria publishSite
./gradlew -PsiteName=talaria scanVariantDefects
```

runner workspace ক্যাটালগ/BOM পিন করে যাতে N3 দিয়ে বেক করা প্রতিটি সাইট একই প্রকাশিত
প্লাগইন ও একই নির্ভরতা resolve করে। সরাসরি কনজিউমার build ([রুট README](../../README.md)
উদাহরণ) প্লাগইন নিজেই প্রয়োগ করে; দুই পথই একই কাজ ও একই `site.yml` / `site.model.yml`
চুক্তি চালায়।

## টাস্ক ক্যাটালগ

### জীবনচক্র ও ডেলিভারি

| কাজ | গ্রুপ | কী করে |
|-----|-------|---------|
| `bake` | — | JBake রেফারেন্স render |
| `bakeVariants` | transform | প্রতিটি ডিপ্লয়যোগ্য `i18n/{lang}/` ভ্যারিয়েন্ট diagram-সক্ষম ইঞ্জিনে বেক করে |
| `pagefind` | transform | বেক করা ট্রি Pagefind দিয়ে index করে (প্রতি ভাষা) |
| `validateSearchIndex` | validate | Guard: প্রতিটি staged ভাষার জন্য একটি non-empty index |
| `serve` | info | বেক করা ট্রির (রেফারেন্স + ভ্যারিয়েন্ট) স্ট্যাটিক সার্ভার। `-PservePort` (ডিফল্ট `8820`) |
| `publishSite` | publish | Aggregated: `bake` + `deploySite` + `accessibilityAudit` |
| `deploySite` / `deployMaquette` / `deployProfile` | deploy | বেক করা ট্রি / UI মকআপ / প্রোফাইল ফাইলের JGit push |
| `pushCiMirror` | deploy | সাইট সোর্স + CI mirror overlay প্রকাশ করে (`pushCiMirror`) |
| `deployNetlify` | deploy | Netlify-তে direct-upload deploy (digest-aware, `dryRun` উপলব্ধ) |
| `publishSiteNetlify` | publish | `bake` + `deployNetlify` + `accessibilityAudit` |
| `publishSiteAll` | publish | সব কনফিগার করা টার্গেট (Pages + Netlify) |
| `generateNetlifyToml` | deploy | `netlify.toml`, `_headers`, `_redirects` লেখে (শুধু opt-in আউটপুট) |
| `provisionDns` | deploy | `dns:` সেকশনের বিরুদ্ধে OVH DNS records reconcile করে (ডিফল্ট dry-run) |

### সাইট কাঠামো ও data-only যাচাইকরণ

| কাজ | গ্রুপ | চুক্তি ও কনফিগারেশন |
|-----|-------|---------------------|
| `generateSite` | generate | নির্ধারক scaffold। `-Pstructure=basic\|blog\|personal-brand\|pos\|software-lib` |
| `captureSiteStructure` | — | পথ + `jbake.properties` থেকে `site.model.yml` বের করে (কখনো body বা `site.yml` নয়) |
| `verifySiteStructure` | — | কাঠামো চুক্তি guard। `-PsiteStructureRoot` (`.`), `-PsiteStructureModel` (`<root>/site.model.yml`), `-PsiteStructureForbiddenTerms` (CSV) |
| `applySiteAppearance` | — | `appearance:`-এ ঘোষিত appearance passes চালায় |
| `captureBakedStructure` / `compareBakedSite` | verification | কাঠামোগত golden manifest ও drift guard। `-PbakeDir` (`build/bake`), `-PbakedStructureGolden` |
| `verifyBakedVariants` / `verifyBakedDiagrams` | — | বেক করা ভ্যারিয়েন্ট ও diagrams যাচাই করে। `-PverifyBakeDir`, `-PverifyReferenceDir`, `-PverifyLanguages` (CSV), `-PverifyBaselineFile` |
| `verifyDeployedSite` / `reportDeployedSite` | — | `deployment:`-এর বিরুদ্ধে ডিপ্লয় করা artifact অডিট। `-PsiteStructureRoot`, `-PsiteStructureModel`, `-PdeployedSiteReportDir`, `-PdeployedSiteWriteBaseline=true` |

### কনটেন্ট ও i18n

| কাজ | গ্রুপ | কী করে |
|-----|-------|---------|
| `generateSiteFromIntention` / `generateArticle` / `generateTheme` | generate | DSL intentions থেকে LLM-সহায়ক scaffold, নিবন্ধ ও থিম |
| `generateArticleImages` | generate | provider চেইন থেকে নিবন্ধ কার্ড / `og:image` (opt-in, manifest-cached) |
| `migrateToI18n` | transform | টেমপ্লেটকে `i18n/{lang}/`-এ migrate করে, বার্তা বের করে (`i18nMigration {}`) |
| `migrateContentI18n` | transform | `document-gradle`-এর মাধ্যমে নিবন্ধের delta অনুবাদ (`contentI18nMigration {}`), block-aware, `PENDING` block retry |
| `translateTemplates` / `materializeTemplates` | transform | টেমপ্লেট localise করে; frozen bundle থেকে ডিপ্লয়যোগ্য ট্রি materialise করে (শূন্য LLM) |
| `translateI18nClient` | transform | JS অভিধানের delta অনুবাদ (`i18nClient {}`), nested catalogue সমর্থিত |
| `injectLangSwitch` / `injectSeo` / `localizeSeoHead` | transform | same-page ভাষা সুইচার, SEO chrome, প্রতি-ভ্যারিয়েন্ট localised `<head>` |
| `injectRtlDirection` | transform | অনূদিত নিবন্ধে `:jbake-lang:` ও RTL দিক (`ar`, `ur`, `fa`) যোগ করে |
| `scaffoldContactSec` | transform | সুদৃঢ় যোগাযোগ ফর্ম scaffold (Turnstile, rate limit, honeypot, PoW) |
| `generatePivotYaml` | transform | AsciiDoc ফাইলকে YAML pivot-এ রূপান্তর (কাঠামো/কনটেন্ট বিভাজন) |

LLM প্রতিক্রিয়া মান guard: refusal বা reasoning leak অনুবাদ ব্যর্থতা, কখনো লেখা ফাইল নয়
(`LlmResponseQuality`)। `ia {}` বিকল্প: `baseUrl`, `modelName`, `timeout`, `enabled`,
`plantumlModelName` (diagrams-এর ডেডিকেটেড মডেল), `parseRepairEnabled`
(opt-in assisted parse repair)।

### ভ্যারিয়েন্ট রক্ষণাবেক্ষণ ও পুনরায় খোলা (নির্ধারক, কোনো LLM নয়)

| কাজ জোড়া | predicate |
|-----------|-----------|
| `scanVariantDefects` / `repairVariantDefects` | কাঠামোগত frontmatter, PlantUML label, toc macro, table options, LLM sentinels |
| `scanCorruptedTranslations` / `purgeCorruptedTranslations` | নিবন্ধ **ও** টেমপ্লেটে reference leak / model sentinel |
| `scanFrozenProse` / `reopenFrozenProse` | রেফারেন্স prose এখনো verbatim |
| `scanBrokenDiagrams` / `reopenBrokenDiagrams` | quoted PlantUML label-এ raw newline (surgical block retry) |
| `scanRefusals` / `reopenRefusals` | LLM refusal (কাঠামো মিললে block-level) |
| `scanIncompleteDiagrams` / `reopenIncompleteDiagrams` | diagram এখনো রেফারেন্স ভাষায়; divergent article neutralised |
| `reportConvergence` | প্রতি-ভাষা convergence রিপোর্ট (`build/bakery/convergence-report.adoc`) |

কনফিগারেশন: `-PvariantBakeRoot` (`jbake`), `-PvariantLanguages` (CSV, ডিফল্ট: প্রতিটি
ভ্যারিয়েন্ট), `-PreferenceLanguage` (`fr`), `-PvariantTocTitleLabels`
(`i18n/toc-title-labels.properties`), `-PconvergenceSiteName`। রিপোর্ট
`build/bakery/*.txt`-এ যায়; প্রতিটি লেখা delta-only (Ink Economy Law)। অনুপস্থিত
`toc-title` label কার্যকরী বার্তাসহ ব্যর্থ হয়।

### অডিট ও যাচাইকরণ

| কাজ | গ্রুপ | কী করে |
|-----|-------|---------|
| `accessibilityAudit` | audit | বেক করা সাইটের WCAG/RGAA অডিট (JSON/ASCII) — `a11y {}` DSL |
| `validateFirebaseConfig` | validate | Firebase কনফিগারেশনের সামঞ্জস্য |
| `verifyConfigurationMapping` | verification | YAML → `SiteConfiguration` mapping, secret masking, i18n mode সামঞ্জস্য |
| `collectSiteConfig` | collect | Bakery কনফিগারেশন শুরু করে |
| `collectSiteContext` | collect | সাইট প্রসঙ্গ → `build/bakery/metadata.json` |
| `collectAugmentedContext` | collect | সমৃদ্ধ প্রসঙ্গ (segregation + enrichment + budget) → `build/bakery/augmented-context.json` |
| `installPlaywright` | verification | E2E-র জন্য Chromium ইনস্টল করে |

## DSL রেফারেন্স — `bakery { … }`

শীর্ষ-স্তরের properties: `configPath`, `sitesBaseDir`, `siteName`, `siteType`
(`blog`/`basic`), `language`, `supportedLanguages`। উপ-ব্লক:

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

অনুবাদ intentions-এ ডিফল্ট `dryRun = true`: আকস্মিক আহ্বান কখনো মিটারড LLM ডাকে না।
`-P` overrides এই ফিল্ডগুলোকে প্রতিফলিত করে (`contentI18nSource`, `contentI18nOutput`,
`contentI18nTargetLangs`, `contentI18nDryRun`, `i18nClientSource`,
`i18nClientTargetLangs`, `materializeSourceLang`, `templateSourceLang`,
`templateTargetLangs`, …)।

## সাইট কাঠামো (data-free মোড)

একটি **মোড** `src/main/resources/site-<mode>/`-এ থাকে (jbake.properties, ডেমো কনটেন্ট,
প্যারামিটারাইজড টেমপ্লেট, placeholder-সহ `site.model.yml`, assets)। একটি **instance** তার
gitignored `site.yml`-এর পাশে data-free `site.model.yml` ভার্সনকৃত করে (মোড, identity
placeholder, sections, templates, chrome slots, i18n আকার, guards, এবং ঐচ্ছিক `subsite`,
`appearance`, `deployment`, `pos`)।

| মোড | সাধারণ রূপ |
|-----|-----------|
| `basic` | ন্যূনতম সাইট (index, about, contact) |
| `blog` | নিবন্ধ, tags, archives-সহ ব্লগ |
| `personal-brand` | ব্লগ, sections ও chrome guards-সহ ব্যক্তিগত সাইট |
| `pos` | point-of-sale সাইট: catalogue, offer, checkout, payment-return, legal, contact; `pos:` ডেটা ব্লক |
| `software-lib` | সফটওয়্যার লাইব্রেরি / ডকুমেন্টেশন সাইট; sub-site mount সমর্থিত |

sub-site (যেমন `/magic-stick/`-এর নিচে ডকুমেন্টেশন) হলো `software-lib`-এর **instance
overlay** (`subsite { id, mount, parent }`), নতুন মোড নয়। Scaffold রিসোর্স privacy-রক্ষিত
(`SiteStructurePrivacyGuard`) এবং `captureSiteStructure` কখনো content body বা `site.yml`
পড়ে না।

## ভ্যারিয়েন্ট রক্ষণাবেক্ষণ রিপোর্ট ও কনফিগারেশন

সব রক্ষণাবেক্ষণ/পুনরায় খোলা কাজ ভ্যারিয়েন্ট লেআউট (`VariantLayout`) মেনে চলে:
`referenceContent`, `blog`, `blockChecksums`, `{bake}/i18n/{lang}/`-এর নিচে ভ্যারিয়েন্ট।
নিয়ম data-driven (labels সাইটের `toc-title-labels.properties` থেকে, রেফারেন্স ভাষা ও
bake root properties থেকে), তাই একই প্লাগইন একভাষী, baked-i18n ও client-i18n সাইটের
সেবা করে।

## সংস্করণ ও চ্যানেল

- প্লাগইনের স্ব-সংস্করণ প্রকাশিত workspace ক্যাটালগ (`ws.versions.bakery.plugin`) থেকে
  আসে; `-Pversion` tag-driven বিল্ডের জন্য সেটি override করে।
- `-Pchannel=central` (ডিফল্ট) Maven Central-এর মাধ্যমে `education.cccp:*` resolve করে এবং
  Central + Plugin Portal-এ প্রকাশ করে। `-Pchannel=jitpack` উত্তরাধিকারী projection,
  ডিফল্টে নিষ্ক্রিয় (Central স্থানাঙ্কের সাথে কখনো মেশানো হয় না)।
- একটি সংস্করণ কেবল তখনই **প্রকাশিত** যখন তা চ্যানেলে থাকে; নিষ্পন্ন সংস্করণ release নয়
  (`BakeryPluginPublicationTest` এটি রক্ষা করে)।

## N0 চুক্তি (MEMPHIS)

চুক্তিগুলো `education.cccp:workspace-catalog` (সংস্করণের একক উৎস) থেকে resolve হয় এবং
`ws` catalog / BOM platform-এর মাধ্যমে ব্যবহৃত হয়:

| চুক্তি | প্রদান করে |
|--------|-----------|
| `agent-contracts` | Epic, UserStory, GradleTask, AgentState |
| `codebase-contracts` | ContextChannel, ChannelBudget, CompositeContext |
| `i18n-contracts` | SupportedLanguage, LanguageCatalog (22 ভাষা), I18nConfig, LocaleResolver, MessageBundle |
| `ocr-contracts` | OcrEngine, OcrRequest, OcrResult |
| `plantuml-contracts` | diagram ownership / translation port |
| `pipeline-contracts`, `runtime-contracts`, `llm-pool-contracts` | release notes, runtime session contract, LLM pool |

## মূল নির্ভরতা

- **JBake** `2.7.0` + `jbake-gradle-plugin` `5.5.0` — স্ট্যাটিক সাইট ইঞ্জিন
- **Thymeleaf** `3.0.14.RELEASE` — টেমপ্লেট rendering পরীক্ষা
- **JGit** `7.8.0` (core + ssh + archive) + **xz** `1.12` — gh-pages deployment
- **AsciidoctorJ Diagram** `3.2.1` + PlantUML `1.2026.2` — diagrams
- **LangChain4j** `1.22.0` + Ollama — LLM সেবা (intentions, অনুবাদ)
- **Arrow-kt** `2.3.0` — functional core (Either/NonEmptyList) seams-এ
- **Rome** `2.1.0` — RSS parsing
- **Gradle Node plugin** `7.1.0` (Node 26) — Pagefind + Playwright
- **Playwright** `1.52.0` — E2E
- **Jackson** `2.21.2` (kotlin + yaml) — YAML/JSON
- **Mockito** `6.2.3` / `5.23.0`, **AssertJ** `3.27.7`, **JUnit Platform** `1.14.3`,
  **Cucumber** `7.34.3`, **Kover** `0.9.8`

## মডিউল লেআউট

```
bakery-plugin/
├── src/main/kotlin/bakery/
│   ├── BakeryPlugin.kt              # প্রবেশপথ — কাজ নিবন্ধন করে (structure/verification/maintenance শর্তহীন, বাকি afterEvaluate)
│   ├── BakeryExtension.kt           # DSL (configPath, ia, theme, a11y, netlify, images, intentions…)
│   ├── BakeryConstants.kt           # কাজের গ্রুপ ও শেয়ার্ড ভাষা ক্যাটালগ
│   ├── SiteConfiguration.kt         # site.yml মডেল (bake, push*, firebase, seo, netlify, dns, images, i18n, contact…)
│   ├── SiteTaskRegistrar.kt         # bake, generateSite, pagefind, serve, validateSearchIndex, collectSiteConfig
│   ├── ContentTaskRegistrar.kt      # generate*, migrate*, translate*, inject*, materialize*, scaffoldContactSec, bakeVariants
│   ├── DeployTaskRegistrar.kt       # deploySite/Maquette/Profile, pushCiMirror, publishSite
│   ├── LensTaskRegistrar.kt         # collectSiteContext / collectAugmentedContext
│   ├── DnsTaskRegistrar.kt          # provisionDns (OVH)
│   ├── site/structure/              # data-free মোড: model, validator, capturer, verifier, privacy guard, tasks
│   ├── site/appearance/             # applySiteAppearance (chrome, pagefind scope, search wiring, hreflang, langswitch, seo)
│   ├── site/golden/                 # captureBakedStructure / compareBakedSite
│   ├── site/deploy/                 # verifyDeployedSite / reportDeployedSite
│   ├── verify/                      # verifyBakedVariants / verifyBakedDiagrams
│   ├── pos/                         # point-of-sale মডেল (PosSpec, validator, brand/commerce/firebase specs)
│   ├── i18n/
│   │   ├── repair/                  # নির্ধারক repairs + VariantMaintenanceTaskRegistrar
│   │   ├── variant/                 # VariantLayout, VariantWorkState, VariantDeployability, bakeVariants, convergence report
│   │   │   └── reopen/              # FrozenProseReopener, BrokenDiagramReopener, RefusalReopener, IncompleteDiagramReopener
│   │   ├── audit/                   # ArtifactIntegrity, ChromeContract, LanguageCoverageAuditor, DraftExclusionAudit, ReferenceLanguageAudit, RefusalCatalog
│   │   ├── client/                  # client i18n (dictionaries, key/coverage/template/catalogue audits)
│   │   ├── shared/                  # LabelCatalogReader
│   │   └── model/                   # I18nMode, SiteModel, SiteModelResolver
│   ├── seo/ search/ langswitch/     # hreflang/canonical, Pagefind wiring/scope, page-aware switcher + reachability
│   ├── image/                       # provider চেইন (Cloudflare FLUX, HuggingFace, Gemini, Qwen-Image, Pollinations)
│   ├── netlify/                     # অতিরিক্ত deploy টার্গেট (planner, API client, toml)
│   ├── a11y/                        # WCAG/RGAA অডিট (rules, contrast, DSL)
│   ├── llm/                         # LlmService / Ollama pool, IaConfig
│   ├── article/ theme/ scaffold/    # intention DSLs
│   ├── contact/ dns/ tree/ pivot/ serve/ # contact hardening, OVH client, site tree, pivot, static server
│   └── util/                        # Slugify, JsonEscape, analytics/firebase/forms DSLs
├── src/functionalTest/kotlin/       # Gradle TestKit functional tests (CI-তে shards A–F)
├── src/e2eTest/kotlin/              # Playwright E2E
├── src/test/{kotlin,features,scenarios}  # JUnit 5 + Cucumber BDD (CI-তে 8 BDD shards)
└── gradle/libs.versions.toml        # local catalog (self version + channel projection)
```

## CI

- `test.yml` চালায় `ci/run.sh test` (unit) + **8 BDD shards** + **6 functional shards**
  + POS fixture job + Node + E2E + merged Kover coverage job; shard coverage ও lint gates
  build script থেকে নিষ্পন্ন (`BakeryCucumberShardCoverageTest`)।
- Lint: `ktlintCheck` **খালি** baseline-সহ; লঙ্ঘন প্রকৃত ব্যর্থতা।
- স্থানীয় নিয়ম: **স্থানীয়ভাবে compile/bake, পরীক্ষা CI-তে**; লাল CI-ই একমাত্র প্রমাণ।

## LLM endpoint

অনুবাদ ও লেখার কাজগুলো Ollama-সামঞ্জস্যপূর্ণ endpoint ব্যবহার করে, যা
`bakery { ia { baseUrl, modelName, timeout, enabled } }`-এর মাধ্যমে কনফিগার করা হয়
(Ollama-র ডিফল্ট endpoint: `http://localhost:11434`)। মডেলের পছন্দ ও credentials
instance-স্তরের কনফিগারেশন এবং রিপোজিটরির বাইরে থাকে।

## ডিপ্লয়মেন্ট টার্গেট (Pages + Netlify)

`deploySite` (git push, GitHub Pages-দ্বারা served) অপরিবর্তিত। Netlify একটি **অতিরিক্ত**
টার্গেট: `netlify:` সেকশন না থাকা সাইট কোনো নতুন কাজ দেখে না।

```yaml
# site.yml — ঐচ্ছিক
netlify:
  siteId: "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"   # কখনো গোপনীয়তা নয়
  tokenEnv: NETLIFY_AUTH_TOKEN                      # env variable-এর নাম
  deploy:
    exclude: ["**/*.bak"]
    message: "bakery deploy"
    force: false
    dryRun: false
  verifyUrl: "https://example.org/"                 # ঐচ্ছিক live smoke
  toml:
    enabled: false                                  # netlify.toml + _headers/_redirects
```

নিয়ম:
- Payload **শেয়ার্ড**: `build/<bake.destDirPath>` `deploySite`-এর পরও টিকে থাকে (শুধু
  সাময়িক Git repo মুছে যায়), তাই দুই টার্গেট একই ট্রি পাঠায়।
- `CNAME`, `**/*.bak` ও কোনো `.git` ডিরেক্টরি Netlify payload-এর অংশ কখনো নয়।
- Cascade: CLI (`-Pbakery.netlify.*`) > `gradle.properties` > DSL > `site.yml` >
  defaults; token environment variable-এর **নাম**, কখনো মান নয়।

## Build, পরীক্ষা ও প্রকাশনা

```bash
./gradlew build                                   # compile + unit + functional + BDD
./gradlew test                                    # JUnit 5 unit tests
./gradlew functionalTest                          # Gradle TestKit functional tests
./gradlew cucumberTest                            # Cucumber BDD
./gradlew e2eTest                                 # Playwright E2E (Chromium ইনস্টল করে)
./gradlew check                                   # functional + cucumber + kover (≥ 85 %)
./gradlew publishToMavenLocal -Pchannel=central   # স্থানীয় প্রকাশনা
./gradlew publishAggregationToCentralPortal -Pchannel=central   # Maven Central
./gradlew publishPlugins -Pchannel=central        # Gradle Plugin Portal
```

## লাইসেন্স

Apache License 2.0 — দেখুন [`LICENCE`](../LICENCE)।

---

_CCCP Education ইকোসিস্টেমের অংশ — `groupId: education.cccp`._
