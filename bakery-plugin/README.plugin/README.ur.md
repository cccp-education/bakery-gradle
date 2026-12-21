<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — پلگ اِن گائیڈ

> Gradle پلگ اِن `bakery-plugin` کے لیے ٹاسک-رنر گائیڈ اور internals — ہر کام، اس کی کنفیگریشن، اشاعتی چینلز اور ماڈیول لے آؤٹ۔ build script سیٹ اپ اور YAML صارف مثال کے لیے [روٹ README](../../README.md) دیکھیں۔

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![Coverage](https://img.shields.io/static/v1?label=coverage&message=%E2%89%A585%25&color=green)]()
[![License](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=License)](../LICENCE)

- **ورژن**: `0.0.85` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4 · conventions `education.cccp.build.*` 0.0.32
- **اشاعت**: Maven Central ‏(nmcp) **اور** Gradle Plugin Portal ‏(`publishPlugins`) — ایک ہی commit، tag `vX.Y.Z`
- **Build**: `./gradlew build` · **Tests**: `./gradlew check` · **Coverage gate**: `koverThresholdCheck` (≥ 85 %)

🌐 زبانیں: [English](../README.md) | [中文](README.zh.md) | [हिन्दी](README.hi.md) | [Español](README.es.md) | [Français](README.fr.md) | [العربية](README.ar.md) | [বাংলা](README.bn.md) | [Português](README.pt.md) | [Русский](README.ru.md) | **اردو**

---

## پلگ اِن لاگو کرنا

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

درست `configPath` کے ساتھ مکمل pipeline رجسٹر ہوتا ہے؛ اس کے بغیر (یا فائل غائب/غلط ہو تو)
پلگ اِن **scaffold-only موڈ** میں آتا ہے (`generateSite`، `generateSiteFromIntention`،
`deployProfile`)۔ ڈھانچہ، appearance، baked-verification اور ویریئنٹ دیکھ بھال کے کام
**بلا شرط** رجسٹر ہوتے ہیں: وہ کبھی `site.yml` کا مطالبہ نہیں کرتے، سائٹ اپنا ڈیٹا دیتی ہے۔

کمانڈ لائن: `./gradlew <task>` — ہر سیکشن میں درج properties کے لیے
`-P<property>=<value>` شامل کریں۔ `gradle.properties` میں `bakery.config.path=site.yml` معتبر ہے۔

## runner-gradle (N3) کے ذریعے استعمال

[`runner-gradle`](../../../runner-gradle) workspace کا پتلا آرکسٹریٹر (N3) ہے جو شائع شدہ
پلگ اِن لاگو کرتا ہے اور اسے ایک وقت میں ایک سائٹ کی طرف اشارہ کرتا ہے۔ سائٹ ریپوزٹری
**data-only** ہوتی ہے (`site.yml`، `site.model.yml`، `jbake/`، `maquette/`) — اس کا اپنا
کوئی Gradle build نہیں ہوتا۔ runner شائع شدہ workspace کیٹلاگ (`ws.plugins.bakery`) سے
پلگ اِن resolve کرتا ہے اور `-PsiteName` سے نامزد سائٹ کی کنفیگریشن وائر کرتا ہے:

- `-PsiteName=<domain>` (لازمی) — سائٹ منتخب کرتا ہے؛ کنفیگ راستہ
  `$OFFICE_PATH/sites/<domain>/site.yml` بن جاتا ہے (`OFFICE_PATH` ڈیفالٹ `~/workspace/office`)۔
- `-Pchannel=central|jitpack` — کیٹلاگ/پلگ اِن resolution کے لیے اشاعتی چینل (ڈیفالٹ `central`)۔
- ہر bakery ‏`-P` property جیسی کی تیسی پاس ہوتی ہے (`-Pstructure=…`،
  `-PsiteStructureRoot=…`، `-PvariantLanguages=…`، `-PvariantTocTitleLabels=…`، …)۔
- Opt-in LLM forwarding: `-PllmSingleEndpoint=<url>` (ساتھ `-PllmModel=<name>`) واضح
  `ia { }` endpoint سیٹ کرتا ہے، `-PllmPlantumlModel=<name>` diagrams ماڈل روٹ کرتا ہے، اور
  `-PiaParseRepairEnabled=true` assisted parse repair فعال کرتا ہے۔

`runner-gradle/` سے چلائیں:

```bash
./gradlew -PsiteName=talaria verifySiteStructure
./gradlew -PsiteName=talaria bake
./gradlew -PsiteName=talaria serve
./gradlew -PsiteName=talaria publishSite
./gradlew -PsiteName=talaria scanVariantDefects
```

runner workspace کیٹلاگ/BOM پن کرتا ہے تاکہ N3 سے بیک ہونے والی ہر سائٹ وہی شائع شدہ
پلگ اِن اور وہی انحصارات resolve کرے۔ براہ راست صارف build ([روٹ README](../../README.md)
مثال) پلگ اِن خود لاگو کرتا ہے؛ دونوں راستے وہی کام اور وہی `site.yml` / `site.model.yml`
معاہدہ چلاتے ہیں۔

## ٹاسک کیٹلاگ

### زندگی چکر اور ڈیلیوری

| کام | گروپ | کیا کرتا ہے |
|-----|------|--------------|
| `bake` | — | JBake حوالہ render |
| `bakeVariants` | transform | ہر ڈیپلائے کے قابل `i18n/{lang}/` ویریئنٹ diagram-قابل انجن سے بیک کرتا ہے |
| `pagefind` | transform | بیک شدہ ٹری کو Pagefind سے index کرتا ہے (فی زبان) |
| `validateSearchIndex` | validate | Guard: ہر staged زبان کے لیے ایک غیر خالی index |
| `serve` | info | بیک شدہ ٹری (حوالہ + ویریئنٹس) کا اسٹیٹک سرور۔ `-PservePort` (ڈیفالٹ `8820`) |
| `publishSite` | publish | Aggregated: `bake` + `deploySite` + `accessibilityAudit` |
| `deploySite` / `deployMaquette` / `deployProfile` | deploy | بیک شدہ ٹری / UI ماک اپ / پروفائل فائلوں کا JGit push |
| `pushCiMirror` | deploy | سائٹ سورس + CI mirror overlay شائع کرتا ہے (`pushCiMirror`) |
| `deployNetlify` | deploy | Netlify کو direct-upload deploy (digest-aware، `dryRun` دستیاب) |
| `publishSiteNetlify` | publish | `bake` + `deployNetlify` + `accessibilityAudit` |
| `publishSiteAll` | publish | تمام کنفیگر شدہ ہدف (Pages + Netlify) |
| `generateNetlifyToml` | deploy | `netlify.toml`، `_headers`، `_redirects` لکھتا ہے (صرف opt-in آؤٹ پٹ) |
| `provisionDns` | deploy | `dns:` سیکشن کے مقابل OVH DNS records reconcile کرتا ہے (ڈیفالٹ dry-run) |

### سائٹ ڈھانچے اور data-only تصدیق

| کام | گروپ | معاہدہ اور کنفیگریشن |
|-----|------|-----------------------|
| `generateSite` | generate | deterministic scaffold۔ `-Pstructure=basic\|blog\|personal-brand\|pos\|software-lib` |
| `captureSiteStructure` | — | راستوں + `jbake.properties` سے `site.model.yml` نکالتا ہے (کبھی body یا `site.yml` نہیں) |
| `verifySiteStructure` | — | ڈھانچہ معاہدہ guard۔ `-PsiteStructureRoot` (`.`)، `-PsiteStructureModel` (`<root>/site.model.yml`)، `-PsiteStructureForbiddenTerms` (CSV) |
| `applySiteAppearance` | — | `appearance:` میں اعلان شدہ appearance passes چلاتا ہے |
| `captureBakedStructure` / `compareBakedSite` | verification | ڈھانچہ جاتی golden manifest اور drift guard۔ `-PbakeDir` (`build/bake`)، `-PbakedStructureGolden` |
| `verifyBakedVariants` / `verifyBakedDiagrams` | — | بیک شدہ ویریئنٹس اور diagrams کی تصدیق۔ `-PverifyBakeDir`، `-PverifyReferenceDir`، `-PverifyLanguages` (CSV)، `-PverifyBaselineFile` |
| `verifyDeployedSite` / `reportDeployedSite` | — | `deployment:` کے مقابل ڈیپلائے شدہ artifact کا آڈٹ۔ `-PsiteStructureRoot`، `-PsiteStructureModel`، `-PdeployedSiteReportDir`، `-PdeployedSiteWriteBaseline=true` |

### مواد اور i18n

| کام | گروپ | کیا کرتا ہے |
|-----|------|--------------|
| `generateSiteFromIntention` / `generateArticle` / `generateTheme` | generate | DSL نیتوں سے LLM کی مدد سے scaffold، مضمون اور تھیم |
| `generateArticleImages` | generate | provider زنجیر سے مضمون کارڈز / `og:image` (opt-in، manifest-cached) |
| `migrateToI18n` | transform | ٹیمپلیٹس کو `i18n/{lang}/` میں migrate کرتا ہے، پیغامات نکالتا ہے (`i18nMigration {}`) |
| `migrateContentI18n` | transform | `document-gradle` کے ذریعے مضامین کا delta ترجمہ (`contentI18nMigration {}`)، block-aware، `PENDING` blocks کا retry |
| `translateTemplates` / `materializeTemplates` | transform | ٹیمپلیٹس localise کرتا ہے؛ frozen bundle سے ڈیپلائے کے قابل ٹری materialise کرتا ہے (صفر LLM) |
| `translateI18nClient` | transform | JS لغات کا delta ترجمہ (`i18nClient {}`)، nested catalogues معاون |
| `injectLangSwitch` / `injectSeo` / `localizeSeoHead` | transform | same-page زبان سوئچر، SEO chrome، فی ویریئنٹ localised `<head>` |
| `injectRtlDirection` | transform | ترجمہ شدہ مضامین میں `:jbake-lang:` اور RTL سمت (`ar`، `ur`، `fa`) شامل کرتا ہے |
| `scaffoldContactSec` | transform | مضبوط رابطہ فارم scaffold (Turnstile، rate limit، honeypot، PoW) |
| `generatePivotYaml` | transform | AsciiDoc فائل کو YAML pivot میں بدلتا ہے (ڈھانچہ/مواد تقسیم) |

LLM جواب کے معیار کا guard: refusal یا reasoning leak ترجمہ کی ناکامی ہے، کبھی لکھی گئی
فائل نہیں (`LlmResponseQuality`)۔ `ia {}` آپشنز: `baseUrl`، `modelName`، `timeout`،
`enabled`، `plantumlModelName` (diagrams کے لیے مخصوص ماڈل)،
`parseRepairEnabled` (opt-in assisted parse repair)۔

### ویریئنٹ دیکھ بھال اور دوبارہ کھولنا (deterministic، کوئی LLM نہیں)

| کام جوڑا | predicate |
|----------|-----------|
| `scanVariantDefects` / `repairVariantDefects` | ڈھانچہ جاتی frontmatter، PlantUML label، toc macro، table options، LLM sentinels |
| `scanCorruptedTranslations` / `purgeCorruptedTranslations` | مضامین **اور** ٹیمپلیٹس میں reference leak / model sentinel |
| `scanFrozenProse` / `reopenFrozenProse` | حوالہ prose اب بھی verbatim |
| `scanBrokenDiagrams` / `reopenBrokenDiagrams` | quoted PlantUML label میں raw newline (surgical block retry) |
| `scanRefusals` / `reopenRefusals` | LLM refusal (ڈھانچہ میل کھانے پر block-level) |
| `scanIncompleteDiagrams` / `reopenIncompleteDiagrams` | diagram اب بھی حوالہ زبان میں؛ divergent مضامین neutralised |
| `reportConvergence` | فی زبان convergence رپورٹ (`build/bakery/convergence-report.adoc`) |

کنفیگریشن: `-PvariantBakeRoot` (`jbake`)، `-PvariantLanguages` (CSV، ڈیفالٹ: ہر
ویریئنٹ)، `-PreferenceLanguage` (`fr`)، `-PvariantTocTitleLabels`
(`i18n/toc-title-labels.properties`)، `-PconvergenceSiteName`۔ رپورٹس
`build/bakery/*.txt` میں جاتی ہیں؛ ہر تحریر delta-only ہے (Ink Economy Law)۔ غائب
`toc-title` label قابلِ عمل پیغام کے ساتھ ناکام ہوتا ہے۔

### آڈٹ اور تصدیق

| کام | گروپ | کیا کرتا ہے |
|-----|------|--------------|
| `accessibilityAudit` | audit | بیک شدہ سائٹ کا WCAG/RGAA آڈٹ (JSON/ASCII) — `a11y {}` DSL |
| `validateFirebaseConfig` | validate | Firebase کنفیگریشن کی ہم آہنگی |
| `verifyConfigurationMapping` | verification | YAML → `SiteConfiguration` mapping، secret masking، i18n mode ہم آہنگی |
| `collectSiteConfig` | collect | Bakery کنفیگریشن کا آغاز |
| `collectSiteContext` | collect | سائٹ سیاق → `build/bakery/metadata.json` |
| `collectAugmentedContext` | collect | افزودہ سیاق (segregation + enrichment + budget) → `build/bakery/augmented-context.json` |
| `installPlaywright` | verification | E2E کے لیے Chromium انسٹال کرتا ہے |

## DSL حوالہ — `bakery { … }`

اعلیٰ سطحی properties: `configPath`، `sitesBaseDir`، `siteName`، `siteType`
(`blog`/`basic`)، `language`، `supportedLanguages`۔ ذیلی بلاکس:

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

ترجمہ نیتوں پر ڈیفالٹ `dryRun = true`: حادثاتی کال کبھی میٹرڈ LLM کو نہیں بلاتا۔
`-P` overrides ان فیلڈز کی عکاسی کرتے ہیں (`contentI18nSource`، `contentI18nOutput`،
`contentI18nTargetLangs`، `contentI18nDryRun`، `i18nClientSource`،
`i18nClientTargetLangs`، `materializeSourceLang`، `templateSourceLang`،
`templateTargetLangs`، …)۔

## سائٹ ڈھانچے (data-free موڈز)

ایک **موڈ** `src/main/resources/site-<mode>/` میں رہتا ہے (jbake.properties، ڈیمو مواد،
پیرامیٹرائزڈ ٹیمپلیٹس، placeholders والا `site.model.yml`، assets)۔ ایک **instance** اپنے
gitignored `site.yml` کے ساتھ data-free `site.model.yml` ورژن کرتی ہے (موڈ، identity
placeholders، sections، templates، chrome slots، i18n شکل، guards، اور اختیاری `subsite`،
`appearance`، `deployment`، `pos`)۔

| موڈ | عام شکل |
|-----|---------|
| `basic` | کم سے کم سائٹ (index، about، contact) |
| `blog` | مضامین، tags، archives والا بلاگ |
| `personal-brand` | بلاگ، sections اور chrome guards والی ذاتی سائٹ |
| `pos` | point-of-sale سائٹ: catalogue، offer، checkout، payment-return، legal، contact؛ `pos:` ڈیٹا بلاک |
| `software-lib` | سافٹ ویئر لائبریری / دستاویزات سائٹ؛ sub-site mounts معاون |

sub-site (مثلاً `/magic-stick/` کے تحت دستاویزات) `software-lib` کا **instance overlay**
ہے (`subsite { id, mount, parent }`)، نیا موڈ نہیں۔ Scaffold وسائل privacy-محفوظ ہیں
(`SiteStructurePrivacyGuard`) اور `captureSiteStructure` کبھی content body یا `site.yml`
نہیں پڑھتا۔

## ویریئنٹ دیکھ بھال رپورٹس اور کنفیگریشن

تمام دیکھ بھال/دوبارہ کھولنے کے کام ویریئنٹ لے آؤٹ (`VariantLayout`) کی پابندی کرتے ہیں:
`referenceContent`، `blog`، `blockChecksums`، `{bake}/i18n/{lang}/` کے تحت ویریئنٹس۔
اصول data-driven ہیں (labels سائٹ کی `toc-title-labels.properties` سے، حوالہ زبان اور
bake root properties سے)، اس لیے وہی پلگ اِن یک زبان، baked-i18n اور client-i18n سائٹوں
کی خدمت کرتا ہے۔

## ورژن اور چینلز

- پلگ اِن کا خود ورژن شائع شدہ workspace کیٹلاگ (`ws.versions.bakery.plugin`) سے اخذ ہوتا
  ہے؛ `-Pversion` tag-driven build کے لیے اسے override کرتا ہے۔
- `-Pchannel=central` (ڈیفالٹ) Maven Central کے ذریعے `education.cccp:*` resolve کرتا ہے
  اور Central + Plugin Portal پر شائع کرتا ہے۔ `-Pchannel=jitpack` وراثتی projection ہے،
  ڈیفالٹ طور پر غیر فعال (Central نقاط کے ساتھ کبھی نہیں ملایا جاتا)۔
- کوئی ورژن صرف تب **شائع شدہ** ہے جب وہ چینل پر موجود ہو؛ اخذ شدہ ورژن release نہیں ہے
  (`BakeryPluginPublicationTest` اس کی حفاظت کرتا ہے)۔

## N0 معاہدے (MEMPHIS)

معاہدے `education.cccp:workspace-catalog` (ورژنز کا واحد ماخذ) سے resolve ہوتے ہیں اور
`ws` catalog / BOM platform کے ذریعے استعمال ہوتے ہیں:

| معاہدہ | فراہم کرتا ہے |
|--------|---------------|
| `agent-contracts` | Epic, UserStory, GradleTask, AgentState |
| `codebase-contracts` | ContextChannel, ChannelBudget, CompositeContext |
| `i18n-contracts` | SupportedLanguage, LanguageCatalog (22 زبانیں), I18nConfig, LocaleResolver, MessageBundle |
| `ocr-contracts` | OcrEngine, OcrRequest, OcrResult |
| `plantuml-contracts` | diagram ownership / translation port |
| `pipeline-contracts`, `runtime-contracts`, `llm-pool-contracts` | release notes، runtime session contract، LLM pool |

## اہم انحصارات

- **JBake** `2.7.0` + `jbake-gradle-plugin` `5.5.0` — اسٹیٹک سائٹ انجن
- **Thymeleaf** `3.0.14.RELEASE` — ٹیمپلیٹ rendering ٹیسٹ
- **JGit** `7.8.0` (core + ssh + archive) + **xz** `1.12` — gh-pages deployment
- **AsciidoctorJ Diagram** `3.2.1` + PlantUML `1.2026.2` — diagrams
- **LangChain4j** `1.22.0` + Ollama — LLM خدمت (intentions، ترجمہ)
- **Arrow-kt** `2.3.0` — functional core (Either/NonEmptyList) seams پر
- **Rome** `2.1.0` — RSS parsing
- **Gradle Node plugin** `7.1.0` (Node 26) — Pagefind + Playwright
- **Playwright** `1.52.0` — E2E
- **Jackson** `2.21.2` (kotlin + yaml) — YAML/JSON
- **Mockito** `6.2.3` / `5.23.0`، **AssertJ** `3.27.7`، **JUnit Platform** `1.14.3`،
  **Cucumber** `7.34.3`، **Kover** `0.9.8`

## ماڈیول لے آؤٹ

```
bakery-plugin/
├── src/main/kotlin/bakery/
│   ├── BakeryPlugin.kt              # داخلہ نقطہ — کام رجسٹر کرتا ہے (structure/verification/maintenance بلا شرط، باقی afterEvaluate)
│   ├── BakeryExtension.kt           # DSL (configPath, ia, theme, a11y, netlify, images, intentions…)
│   ├── BakeryConstants.kt           # کام گروپس اور مشترکہ زبان کیٹلاگ
│   ├── SiteConfiguration.kt         # site.yml ماڈل (bake, push*, firebase, seo, netlify, dns, images, i18n, contact…)
│   ├── SiteTaskRegistrar.kt         # bake, generateSite, pagefind, serve, validateSearchIndex, collectSiteConfig
│   ├── ContentTaskRegistrar.kt      # generate*, migrate*, translate*, inject*, materialize*, scaffoldContactSec, bakeVariants
│   ├── DeployTaskRegistrar.kt       # deploySite/Maquette/Profile, pushCiMirror, publishSite
│   ├── LensTaskRegistrar.kt         # collectSiteContext / collectAugmentedContext
│   ├── DnsTaskRegistrar.kt          # provisionDns (OVH)
│   ├── site/structure/              # data-free موڈز: model, validator, capturer, verifier, privacy guard, tasks
│   ├── site/appearance/             # applySiteAppearance (chrome, pagefind scope, search wiring, hreflang, langswitch, seo)
│   ├── site/golden/                 # captureBakedStructure / compareBakedSite
│   ├── site/deploy/                 # verifyDeployedSite / reportDeployedSite
│   ├── verify/                      # verifyBakedVariants / verifyBakedDiagrams
│   ├── pos/                         # point-of-sale ماڈل (PosSpec, validator, brand/commerce/firebase specs)
│   ├── i18n/
│   │   ├── repair/                  # deterministic repairs + VariantMaintenanceTaskRegistrar
│   │   ├── variant/                 # VariantLayout, VariantWorkState, VariantDeployability, bakeVariants, convergence report
│   │   │   └── reopen/              # FrozenProseReopener, BrokenDiagramReopener, RefusalReopener, IncompleteDiagramReopener
│   │   ├── audit/                   # ArtifactIntegrity, ChromeContract, LanguageCoverageAuditor, DraftExclusionAudit, ReferenceLanguageAudit, RefusalCatalog
│   │   ├── client/                  # client i18n (dictionaries, key/coverage/template/catalogue audits)
│   │   ├── shared/                  # LabelCatalogReader
│   │   └── model/                   # I18nMode, SiteModel, SiteModelResolver
│   ├── seo/ search/ langswitch/     # hreflang/canonical, Pagefind wiring/scope, page-aware switcher + reachability
│   ├── image/                       # provider زنجیر (Cloudflare FLUX, HuggingFace, Gemini, Qwen-Image, Pollinations)
│   ├── netlify/                     # اضافی deploy ہدف (planner, API client, toml)
│   ├── a11y/                        # WCAG/RGAA آڈٹ (rules, contrast, DSL)
│   ├── llm/                         # LlmService / Ollama pool, IaConfig
│   ├── article/ theme/ scaffold/    # intention DSLs
│   ├── contact/ dns/ tree/ pivot/ serve/ # contact hardening, OVH client, site tree, pivot, static server
│   └── util/                        # Slugify, JsonEscape, analytics/firebase/forms DSLs
├── src/functionalTest/kotlin/       # Gradle TestKit functional tests (CI میں shards A–F)
├── src/e2eTest/kotlin/              # Playwright E2E
├── src/test/{kotlin,features,scenarios}  # JUnit 5 + Cucumber BDD (CI میں 8 BDD shards)
└── gradle/libs.versions.toml        # local catalog (self version + channel projection)
```

## CI

- `test.yml` چلاتا ہے `ci/run.sh test` (unit) + **8 BDD shards** + **6 functional shards**
  + POS fixture job + Node + E2E + merged Kover coverage job؛ shard coverage اور lint gates
  build script سے اخذ (`BakeryCucumberShardCoverageTest`)۔
- Lint: `ktlintCheck` **خالی** baseline کے ساتھ؛ خلاف ورزی حقیقی ناکامی ہے۔
- مقامی اصول: **مقامی طور پر compile/bake، ٹیسٹ CI میں**؛ سرخ CI واحد ثبوت ہے۔

## LLM endpoint

ترجمہ اور تحریر کے کام Ollama-مطابق endpoint استعمال کرتے ہیں جو
`bakery { ia { baseUrl, modelName, timeout, enabled } }` کے ذریعے کنفیگر ہوتا ہے
(Ollama کا ڈیفالٹ endpoint: `http://localhost:11434`)۔ ماڈل کا انتخاب اور credentials
instance سطح کی کنفیگریشن ہیں اور ریپوزٹری سے باہر رہتے ہیں۔

## ڈیپلائے ہدف (Pages + Netlify)

`deploySite` (git push، GitHub Pages سے served) بلا تبدیلی ہے۔ Netlify ایک **اضافی** ہدف
ہے: `netlify:` سیکشن نہ رکھنے والی سائٹ کو کوئی نیا کام نظر نہیں آتا۔

```yaml
# site.yml — اختیاری
netlify:
  siteId: "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"   # کبھی راز نہیں
  tokenEnv: NETLIFY_AUTH_TOKEN                      # env variable کا نام
  deploy:
    exclude: ["**/*.bak"]
    message: "bakery deploy"
    force: false
    dryRun: false
  verifyUrl: "https://example.org/"                 # اختیاری live smoke
  toml:
    enabled: false                                  # netlify.toml + _headers/_redirects
```

اصول:
- Payload **مشترک** ہے: `build/<bake.destDirPath>` `deploySite` کے بعد بھی بچا رہتا ہے
  (صرف عارضی Git repo ہٹایا جاتا ہے)، اس لیے دونوں ہدف ایک ہی ٹری بھیجتے ہیں۔
- `CNAME`، `**/*.bak` اور کوئی `.git` ڈائریکٹری Netlify payload کا حصہ کبھی نہیں ہوتی۔
- Cascade: CLI (`-Pbakery.netlify.*`) > `gradle.properties` > DSL > `site.yml` >
  defaults؛ token environment variable کا **نام** ہے، کبھی قدر نہیں۔

## Build، ٹیسٹ اور اشاعت

```bash
./gradlew build                                   # compile + unit + functional + BDD
./gradlew test                                    # JUnit 5 unit tests
./gradlew functionalTest                          # Gradle TestKit functional tests
./gradlew cucumberTest                            # Cucumber BDD
./gradlew e2eTest                                 # Playwright E2E (Chromium انسٹال کرتا ہے)
./gradlew check                                   # functional + cucumber + kover (≥ 85 %)
./gradlew publishToMavenLocal -Pchannel=central   # مقامی اشاعت
./gradlew publishAggregationToCentralPortal -Pchannel=central   # Maven Central
./gradlew publishPlugins -Pchannel=central        # Gradle Plugin Portal
```

## لائسنس

Apache License 2.0 — دیکھیں [`LICENCE`](../LICENCE)۔

---

_CCCP Education ماحولیاتی نظام کا حصہ — `groupId: education.cccp`._
