<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — प्लगइन गाइड

> Gradle प्लगइन `bakery-plugin` के लिए टास्क-रनर गाइड और internals — हर कार्य, उसका कॉन्फ़िगरेशन, प्रकाशन चैनल और मॉड्यूल लेआउट। बिल्ड-स्क्रिप्ट सेटअप और YAML उपभोक्ता उदाहरण के लिए [रूट README](../../README.md) देखें।

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![Coverage](https://img.shields.io/static/v1?label=coverage&message=%E2%89%A585%25&color=green)]()
[![License](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=License)](../LICENCE)

- **संस्करण**: `0.0.85` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4 · conventions `education.cccp.build.*` 0.0.32
- **प्रकाशन**: Maven Central (nmcp) **और** Gradle Plugin Portal (`publishPlugins`) — एक ही commit, tag `vX.Y.Z`
- **Build**: `./gradlew build` · **Tests**: `./gradlew check` · **Coverage gate**: `koverThresholdCheck` (≥ 85 %)

🌐 भाषाएँ: [English](../README.md) | [中文](README.zh.md) | **हिन्दी** | [Español](README.es.md) | [Français](README.fr.md) | [العربية](README.ar.md) | [বাংলা](README.bn.md) | [Português](README.pt.md) | [Русский](README.ru.md) | [اردو](README.ur.md)

---

## प्लगइन लागू करना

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

मान्य `configPath` के साथ पूरा pipeline पंजीकृत होता है; उसके बिना (या फ़ाइल गायब/अमान्य होने पर)
प्लगइन **scaffold-only मोड** में आता है (`generateSite`, `generateSiteFromIntention`,
`deployProfile`)। संरचना, appearance, baked-verification और वेरिएंट-रखरखाव कार्य
**बिना शर्त** पंजीकृत होते हैं: वे कभी `site.yml` की माँग नहीं करते, साइट अपना डेटा देती है।

कमांड लाइन: `./gradlew <task>` — प्रत्येक section में सूचीबद्ध properties के लिए
`-P<property>=<value>` जोड़ें। `gradle.properties` में `bakery.config.path=site.yml` मान्य है।

## runner-gradle (N3) के माध्यम से उपभोग

[`runner-gradle`](../../../runner-gradle) workspace का पतला ऑर्केस्ट्रेटर (N3) है जो प्रकाशित
प्लगइन लागू करता है और उसे एक समय में एक साइट की ओर इंगित करता है। साइट रिपॉज़िटरी
**data-only** होती है (`site.yml`, `site.model.yml`, `jbake/`, `maquette/`) — उसका अपना
कोई Gradle build नहीं होता। runner प्रकाशित workspace कैटलॉग (`ws.plugins.bakery`) से
प्लगइन resolve करता है और `-PsiteName` से नामित साइट की कॉन्फ़िगरेशन वायर करता है:

- `-PsiteName=<domain>` (आवश्यक) — साइट चुनता है; कॉन्फ़िग पथ
  `$OFFICE_PATH/sites/<domain>/site.yml` बन जाता है (`OFFICE_PATH` डिफ़ॉल्ट `~/workspace/office`)।
- `-Pchannel=central|jitpack` — कैटलॉग/प्लगइन resolution के लिए प्रकाशन चैनल (डिफ़ॉल्ट `central`)।
- हर bakery `-P` property ज्यों की त्यों पास होती है (`-Pstructure=…`,
  `-PsiteStructureRoot=…`, `-PvariantLanguages=…`, `-PvariantTocTitleLabels=…`, …)।
- Opt-in LLM forwarding: `-PllmSingleEndpoint=<url>` (साथ में `-PllmModel=<name>`) स्पष्ट
  `ia { }` endpoint सेट करता है, `-PllmPlantumlModel=<name>` diagrams मॉडल रूट करता है, और
  `-PiaParseRepairEnabled=true` assisted parse repair सक्षम करता है।

`runner-gradle/` से चलाएँ:

```bash
./gradlew -PsiteName=talaria verifySiteStructure
./gradlew -PsiteName=talaria bake
./gradlew -PsiteName=talaria serve
./gradlew -PsiteName=talaria publishSite
./gradlew -PsiteName=talaria scanVariantDefects
```

runner workspace कैटलॉग/BOM पिन करता है ताकि N3 से बेक हुई हर साइट वही प्रकाशित प्लगइन
और वही निर्भरताएँ resolve करे। सीधा उपभोक्ता build ([रूट README](../../README.md) उदाहरण)
प्लगइन स्वयं लागू करता है; दोनों पथ वही कार्य और वही `site.yml` / `site.model.yml`
अनुबंध चलाते हैं।

## कार्य कैटलॉग

### जीवनचक्र और डिलीवरी

| कार्य | समूह | क्या करता है |
|-------|------|--------------|
| `bake` | — | JBake संदर्भ render |
| `bakeVariants` | transform | हर तैनात-योग्य `i18n/{lang}/` वेरिएंट को diagram-सक्षम इंजन से बेक करता है |
| `pagefind` | transform | बेक्ड ट्री को Pagefind से index करता है (प्रति भाषा) |
| `validateSearchIndex` | validate | Guard: हर staged भाषा के लिए एक non-empty index |
| `serve` | info | बेक्ड ट्री (संदर्भ + वेरिएंट) के लिए स्टैटिक सर्वर। `-PservePort` (डिफ़ॉल्ट `8820`) |
| `publishSite` | publish | Aggregated: `bake` + `deploySite` + `accessibilityAudit` |
| `deploySite` / `deployMaquette` / `deployProfile` | deploy | बेक्ड ट्री / UI मॉक / profile फ़ाइलों का JGit push |
| `pushCiMirror` | deploy | साइट स्रोत + CI mirror overlay प्रकाशित करता है (`pushCiMirror`) |
| `deployNetlify` | deploy | Netlify को direct-upload deploy (digest-aware, `dryRun` उपलब्ध) |
| `publishSiteNetlify` | publish | `bake` + `deployNetlify` + `accessibilityAudit` |
| `publishSiteAll` | publish | सभी कॉन्फ़िगर किए गए लक्ष्य (Pages + Netlify) |
| `generateNetlifyToml` | deploy | `netlify.toml`, `_headers`, `_redirects` लिखता है (केवल opt-in आउटपुट) |
| `provisionDns` | deploy | `dns:` section के विरुद्ध OVH DNS records reconcile करता है (डिफ़ॉल्ट dry-run) |

### साइट संरचनाएँ और data-only सत्यापन

| कार्य | समूह | अनुबंध और कॉन्फ़िगरेशन |
|-------|------|------------------------|
| `generateSite` | generate | निर्धारक scaffold। `-Pstructure=basic\|blog\|personal-brand\|pos\|software-lib` |
| `captureSiteStructure` | — | पथ + `jbake.properties` से `site.model.yml` निकालता है (कभी bodies या `site.yml` नहीं) |
| `verifySiteStructure` | — | संरचना अनुबंध guard। `-PsiteStructureRoot` (`.`), `-PsiteStructureModel` (`<root>/site.model.yml`), `-PsiteStructureForbiddenTerms` (CSV) |
| `applySiteAppearance` | — | `appearance:` में घोषित appearance passes चलाता है |
| `captureBakedStructure` / `compareBakedSite` | verification | संरचनात्मक golden manifest और drift guard। `-PbakeDir` (`build/bake`), `-PbakedStructureGolden` |
| `verifyBakedVariants` / `verifyBakedDiagrams` | — | बेक्ड वेरिएंट और diagrams सत्यापित करता है। `-PverifyBakeDir`, `-PverifyReferenceDir`, `-PverifyLanguages` (CSV), `-PverifyBaselineFile` |
| `verifyDeployedSite` / `reportDeployedSite` | — | `deployment:` के विरुद्ध तैनात artifact का audit। `-PsiteStructureRoot`, `-PsiteStructureModel`, `-PdeployedSiteReportDir`, `-PdeployedSiteWriteBaseline=true` |

### सामग्री और i18n

| कार्य | समूह | क्या करता है |
|-------|------|--------------|
| `generateSiteFromIntention` / `generateArticle` / `generateTheme` | generate | DSL intentions से LLM-सहायित scaffold, लेख और थीम |
| `generateArticleImages` | generate | provider श्रृंखला से लेख कार्ड / `og:image` (opt-in, manifest-cached) |
| `migrateToI18n` | transform | टेम्पलेट को `i18n/{lang}/` में migrate करता है, संदेश निकालता है (`i18nMigration {}`) |
| `migrateContentI18n` | transform | `document-gradle` के माध्यम से लेखों का delta अनुवाद (`contentI18nMigration {}`), block-aware, `PENDING` blocks का retry |
| `translateTemplates` / `materializeTemplates` | transform | टेम्पलेट localise करता है; frozen bundle से तैनात-योग्य ट्री materialise करता है (शून्य LLM) |
| `translateI18nClient` | transform | JS शब्दकोशों का delta अनुवाद (`i18nClient {}`), nested catalogues समर्थित |
| `injectLangSwitch` / `injectSeo` / `localizeSeoHead` | transform | same-page भाषा स्विचर, SEO chrome, प्रति-वेरिएंट localised `<head>` |
| `injectRtlDirection` | transform | अनुवादित लेखों में `:jbake-lang:` और RTL दिशा (`ar`, `ur`, `fa`) जोड़ता है |
| `scaffoldContactSec` | transform | सुदृढ़ संपर्क फ़ॉर्म scaffold (Turnstile, rate limit, honeypot, PoW) |
| `generatePivotYaml` | transform | AsciiDoc फ़ाइल को YAML pivot में बदलता है (संरचना/सामग्री विभाजन) |

LLM प्रतिक्रिया गुणवत्ता guard: refusal या reasoning leak अनुवाद विफलता है, कभी लिखी हुई
फ़ाइल नहीं (`LlmResponseQuality`)। `ia {}` विकल्प: `baseUrl`, `modelName`, `timeout`,
`enabled`, `plantumlModelName` (diagrams के लिए समर्पित मॉडल),
`parseRepairEnabled` (opt-in assisted parse repair)।

### वेरिएंट रखरखाव और पुनःखोलना (निर्धारक, कोई LLM नहीं)

| कार्य युग्म | विधेय (predicate) |
|-------------|-------------------|
| `scanVariantDefects` / `repairVariantDefects` | संरचनात्मक frontmatter, PlantUML label, toc macro, table options, LLM sentinels |
| `scanCorruptedTranslations` / `purgeCorruptedTranslations` | लेखों **और** टेम्पलेटों में reference leak / model sentinel |
| `scanFrozenProse` / `reopenFrozenProse` | संदर्भ prose अब भी verbatim |
| `scanBrokenDiagrams` / `reopenBrokenDiagrams` | quoted PlantUML label में raw newline (surgical block retry) |
| `scanRefusals` / `reopenRefusals` | LLM refusal (संरचना मिलने पर block-level) |
| `scanIncompleteDiagrams` / `reopenIncompleteDiagrams` | diagram अब भी संदर्भ भाषा में; divergent articles neutralised |
| `reportConvergence` | प्रति-भाषा convergence रिपोर्ट (`build/bakery/convergence-report.adoc`) |

कॉन्फ़िगरेशन: `-PvariantBakeRoot` (`jbake`), `-PvariantLanguages` (CSV, डिफ़ॉल्ट: हर
वेरिएंट), `-PreferenceLanguage` (`fr`), `-PvariantTocTitleLabels`
(`i18n/toc-title-labels.properties`), `-PconvergenceSiteName`। रिपोर्ट
`build/bakery/*.txt` में जाती हैं; हर लेखन delta-only है (Ink Economy Law)। गायब
`toc-title` label कार्य-योग्य संदेश के साथ विफल होता है।

### Audits और सत्यापन

| कार्य | समूह | क्या करता है |
|-------|------|--------------|
| `accessibilityAudit` | audit | बेक्ड साइट का WCAG/RGAA audit (JSON/ASCII) — `a11y {}` DSL |
| `validateFirebaseConfig` | validate | Firebase कॉन्फ़िगरेशन की सुसंगति |
| `verifyConfigurationMapping` | verification | YAML → `SiteConfiguration` mapping, secret masking, i18n mode सुसंगति |
| `collectSiteConfig` | collect | Bakery कॉन्फ़िगरेशन प्रारंभ करता है |
| `collectSiteContext` | collect | साइट संदर्भ → `build/bakery/metadata.json` |
| `collectAugmentedContext` | collect | संवर्धित संदर्भ (segregation + enrichment + budget) → `build/bakery/augmented-context.json` |
| `installPlaywright` | verification | E2E के लिए Chromium इंस्टॉल करता है |

## DSL संदर्भ — `bakery { … }`

शीर्ष-स्तरीय properties: `configPath`, `sitesBaseDir`, `siteName`, `siteType`
(`blog`/`basic`), `language`, `supportedLanguages`। उप-ब्लॉक:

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

अनुवाद intentions पर डिफ़ॉल्ट `dryRun = true`: आकस्मिक आह्वान कभी मीटर्ड LLM को नहीं बुलाता।
`-P` overrides इन fields को दर्शाते हैं (`contentI18nSource`, `contentI18nOutput`,
`contentI18nTargetLangs`, `contentI18nDryRun`, `i18nClientSource`,
`i18nClientTargetLangs`, `materializeSourceLang`, `templateSourceLang`,
`templateTargetLangs`, …).

## साइट संरचनाएँ (data-free मोड)

एक **मोड** `src/main/resources/site-<mode>/` में रहता है (jbake.properties, डेमो सामग्री,
पैरामीट्रीकृत टेम्पलेट, placeholders वाला `site.model.yml`, assets)। एक **instance** अपने
gitignored `site.yml` के पास data-free `site.model.yml` संस्करणबद्ध करती है (मोड, identity
placeholders, sections, templates, chrome slots, i18n आकार, guards, और वैकल्पिक `subsite`,
`appearance`, `deployment`, `pos`)।

| मोड | सामान्य रूप |
|-----|-------------|
| `basic` | न्यूनतम साइट (index, about, contact) |
| `blog` | लेख, tags, archives वाला ब्लॉग |
| `personal-brand` | ब्लॉग, sections और chrome guards वाली व्यक्तिगत साइट |
| `pos` | point-of-sale साइट: catalogue, offer, checkout, payment-return, legal, contact; `pos:` डेटा ब्लॉक |
| `software-lib` | सॉफ़्टवेयर लाइब्रेरी / दस्तावेज़ साइट; sub-site mounts समर्थित |

sub-site (जैसे `/magic-stick/` के अंतर्गत दस्तावेज़) `software-lib` का **instance overlay**
है (`subsite { id, mount, parent }`), नया मोड नहीं। Scaffold संसाधन privacy-रक्षित हैं
(`SiteStructurePrivacyGuard`) और `captureSiteStructure` कभी content bodies या `site.yml`
नहीं पढ़ता।

## वेरिएंट रखरखाव रिपोर्ट और कॉन्फ़िगरेशन

सभी रखरखाव/पुनःखोलना कार्य वेरिएंट लेआउट (`VariantLayout`) का पालन करते हैं:
`referenceContent`, `blog`, `blockChecksums`, `{bake}/i18n/{lang}/` के अंतर्गत वेरिएंट।
नियम data-driven हैं (labels साइट की `toc-title-labels.properties` से, संदर्भ भाषा और
bake root properties से), इसलिए वही प्लगइन एकभाषी, baked-i18n और client-i18n साइटों की सेवा करता है।

## संस्करण और चैनल

- प्लगइन का स्व-संस्करण प्रकाशित workspace कैटलॉग (`ws.versions.bakery.plugin`) से
  निकलता है; `-Pversion` tag-driven बिल्ड के लिए उसे override करता है।
- `-Pchannel=central` (डिफ़ॉल्ट) Maven Central के माध्यम से `education.cccp:*` resolve
  करता है और Central + Plugin Portal पर प्रकाशित करता है। `-Pchannel=jitpack` विरासत
  projection है, डिफ़ॉल्ट रूप से अक्षम (Central निर्देशांकों के साथ कभी नहीं मिलाया जाता)।
- कोई संस्करण केवल तब **प्रकाशित** है जब वह चैनल पर मौजूद हो; निकाला गया संस्करण
  release नहीं है (`BakeryPluginPublicationTest` इसकी रक्षा करता है)।

## N0 contracts (MEMPHIS)

Contracts `education.cccp:workspace-catalog` (संस्करणों का एकमात्र स्रोत) से resolve होते
हैं और `ws` catalog / BOM platform के माध्यम से उपभोग किए जाते हैं:

| Contract | प्रदान करता है |
|----------|----------------|
| `agent-contracts` | Epic, UserStory, GradleTask, AgentState |
| `codebase-contracts` | ContextChannel, ChannelBudget, CompositeContext |
| `i18n-contracts` | SupportedLanguage, LanguageCatalog (22 भाषाएँ), I18nConfig, LocaleResolver, MessageBundle |
| `ocr-contracts` | OcrEngine, OcrRequest, OcrResult |
| `plantuml-contracts` | diagram ownership / translation port |
| `pipeline-contracts`, `runtime-contracts`, `llm-pool-contracts` | release notes, runtime session contract, LLM pool |

## मुख्य निर्भरताएँ

- **JBake** `2.7.0` + `jbake-gradle-plugin` `5.5.0` — स्टैटिक साइट इंजन
- **Thymeleaf** `3.0.14.RELEASE` — टेम्पलेट rendering परीक्षण
- **JGit** `7.8.0` (core + ssh + archive) + **xz** `1.12` — gh-pages deployment
- **AsciidoctorJ Diagram** `3.2.1` + PlantUML `1.2026.2` — diagrams
- **LangChain4j** `1.22.0` + Ollama — LLM सेवा (intentions, अनुवाद)
- **Arrow-kt** `2.3.0` — functional core (Either/NonEmptyList) seams पर
- **Rome** `2.1.0` — RSS parsing
- **Gradle Node plugin** `7.1.0` (Node 26) — Pagefind + Playwright
- **Playwright** `1.52.0` — E2E
- **Jackson** `2.21.2` (kotlin + yaml) — YAML/JSON
- **Mockito** `6.2.3` / `5.23.0`, **AssertJ** `3.27.7`, **JUnit Platform** `1.14.3`,
  **Cucumber** `7.34.3`, **Kover** `0.9.8`

## मॉड्यूल लेआउट

```
bakery-plugin/
├── src/main/kotlin/bakery/
│   ├── BakeryPlugin.kt              # प्रवेश बिंदु — कार्य पंजीकृत करता है (structure/verification/maintenance बिना शर्त, बाकी afterEvaluate)
│   ├── BakeryExtension.kt           # DSL (configPath, ia, theme, a11y, netlify, images, intentions…)
│   ├── BakeryConstants.kt           # कार्य समूह और साझा भाषा कैटलॉग
│   ├── SiteConfiguration.kt         # site.yml मॉडल (bake, push*, firebase, seo, netlify, dns, images, i18n, contact…)
│   ├── SiteTaskRegistrar.kt         # bake, generateSite, pagefind, serve, validateSearchIndex, collectSiteConfig
│   ├── ContentTaskRegistrar.kt      # generate*, migrate*, translate*, inject*, materialize*, scaffoldContactSec, bakeVariants
│   ├── DeployTaskRegistrar.kt       # deploySite/Maquette/Profile, pushCiMirror, publishSite
│   ├── LensTaskRegistrar.kt         # collectSiteContext / collectAugmentedContext
│   ├── DnsTaskRegistrar.kt          # provisionDns (OVH)
│   ├── site/structure/              # data-free मोड: model, validator, capturer, verifier, privacy guard, tasks
│   ├── site/appearance/             # applySiteAppearance (chrome, pagefind scope, search wiring, hreflang, langswitch, seo)
│   ├── site/golden/                 # captureBakedStructure / compareBakedSite
│   ├── site/deploy/                 # verifyDeployedSite / reportDeployedSite
│   ├── verify/                      # verifyBakedVariants / verifyBakedDiagrams
│   ├── pos/                         # point-of-sale मॉडल (PosSpec, validator, brand/commerce/firebase specs)
│   ├── i18n/
│   │   ├── repair/                  # निर्धारक repairs + VariantMaintenanceTaskRegistrar
│   │   ├── variant/                 # VariantLayout, VariantWorkState, VariantDeployability, bakeVariants, convergence report
│   │   │   └── reopen/              # FrozenProseReopener, BrokenDiagramReopener, RefusalReopener, IncompleteDiagramReopener
│   │   ├── audit/                   # ArtifactIntegrity, ChromeContract, LanguageCoverageAuditor, DraftExclusionAudit, ReferenceLanguageAudit, RefusalCatalog
│   │   ├── client/                  # client i18n (dictionaries, key/coverage/template/catalogue audits)
│   │   ├── shared/                  # LabelCatalogReader
│   │   └── model/                   # I18nMode, SiteModel, SiteModelResolver
│   ├── seo/ search/ langswitch/     # hreflang/canonical, Pagefind wiring/scope, page-aware switcher + reachability
│   ├── image/                       # provider श्रृंखला (Cloudflare FLUX, HuggingFace, Gemini, Qwen-Image, Pollinations)
│   ├── netlify/                     # अतिरिक्त deploy लक्ष्य (planner, API client, toml)
│   ├── a11y/                        # WCAG/RGAA audit (rules, contrast, DSL)
│   ├── llm/                         # LlmService / Ollama pool, IaConfig
│   ├── article/ theme/ scaffold/    # intention DSLs
│   ├── contact/ dns/ tree/ pivot/ serve/ # contact hardening, OVH client, site tree, pivot, static server
│   └── util/                        # Slugify, JsonEscape, analytics/firebase/forms DSLs
├── src/functionalTest/kotlin/       # Gradle TestKit functional tests (CI में shards A–F)
├── src/e2eTest/kotlin/              # Playwright E2E
├── src/test/{kotlin,features,scenarios}  # JUnit 5 + Cucumber BDD (CI में 8 BDD shards)
└── gradle/libs.versions.toml        # local catalog (self version + channel projection)
```

## CI

- `test.yml` चलाता है `ci/run.sh test` (unit) + **8 BDD shards** + **6 functional shards**
  + POS fixture job + Node + E2E + merged Kover coverage job; shard coverage और lint gates
  build script से निकाले जाते हैं (`BakeryCucumberShardCoverageTest`)।
- Lint: `ktlintCheck` **खाली** baseline के साथ; उल्लंघन वास्तविक विफलता है।
- स्थानीय नियम: **स्थानीय रूप से compile/bake, परीक्षण CI में**; लाल CI ही एकमात्र प्रमाण है।

## LLM endpoint

अनुवाद और लेखन कार्य Ollama-संगत endpoint का उपयोग करते हैं जो
`bakery { ia { baseUrl, modelName, timeout, enabled } }` के माध्यम से कॉन्फ़िगर होता है
(Ollama का डिफ़ॉल्ट endpoint: `http://localhost:11434`)। मॉडल का चयन और credentials
instance-स्तरीय कॉन्फ़िगरेशन हैं और रिपॉज़िटरी से बाहर रहते हैं।

## Deployment लक्ष्य (Pages + Netlify)

`deploySite` (git push, GitHub Pages द्वारा served) अपरिवर्तित है। Netlify एक **अतिरिक्त**
लक्ष्य है: `netlify:` section न होने वाली साइट को कोई नया कार्य नहीं दिखता।

```yaml
# site.yml — वैकल्पिक
netlify:
  siteId: "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"   # कभी secret नहीं
  tokenEnv: NETLIFY_AUTH_TOKEN                      # env variable का नाम
  deploy:
    exclude: ["**/*.bak"]
    message: "bakery deploy"
    force: false
    dryRun: false
  verifyUrl: "https://example.org/"                 # वैकल्पिक live smoke
  toml:
    enabled: false                                  # netlify.toml + _headers/_redirects
```

नियम:
- Payload **साझा** है: `build/<bake.destDirPath>` `deploySite` के बाद भी बचा रहता है
  (केवल अस्थायी Git repo हटता है), इसलिए दोनों लक्ष्य एक ही ट्री भेजते हैं।
- `CNAME`, `**/*.bak` और कोई भी `.git` डायरेक्टरी Netlify payload का हिस्सा कभी नहीं होते।
- Cascade: CLI (`-Pbakery.netlify.*`) > `gradle.properties` > DSL > `site.yml` >
  defaults; token environment variable का **नाम** है, कभी value नहीं।

## Build, परीक्षण और प्रकाशन

```bash
./gradlew build                                   # compile + unit + functional + BDD
./gradlew test                                    # JUnit 5 unit tests
./gradlew functionalTest                          # Gradle TestKit functional tests
./gradlew cucumberTest                            # Cucumber BDD
./gradlew e2eTest                                 # Playwright E2E (Chromium इंस्टॉल करता है)
./gradlew check                                   # functional + cucumber + kover (≥ 85 %)
./gradlew publishToMavenLocal -Pchannel=central   # स्थानीय प्रकाशन
./gradlew publishAggregationToCentralPortal -Pchannel=central   # Maven Central
./gradlew publishPlugins -Pchannel=central        # Gradle Plugin Portal
```

## लाइसेंस

Apache License 2.0 — देखें [`LICENCE`](../LICENCE)।

---

_CCCP Education पारिस्थितिकी का हिस्सा — `groupId: education.cccp`._
