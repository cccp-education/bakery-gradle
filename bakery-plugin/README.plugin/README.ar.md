<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — دليل الإضافة

> دليل مشغّل المهام وداخليات إضافة Gradle ‏`bakery-plugin` — كل مهمة، وإعدادها، وقنوات النشر، وتنظيم الوحدات. لإعداد build script ومثال YAML للمستهلك، انظر [README الجذر](../../README.md).

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![التغطية](https://img.shields.io/static/v1?label=%D8%A7%D9%84%D8%AA%D8%BA%D8%B7%D9%8A%D8%A9&message=%E2%89%A585%25&color=green)]()
[![الرخصة](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=%D8%A7%D9%84%D8%B1%D8%AE%D8%B5%D8%A9)](../LICENCE)

- **الإصدار**: `0.0.85` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4 · conventions `education.cccp.build.*` 0.0.32
- **النشر**: Maven Central ‏(nmcp) **و** Gradle Plugin Portal ‏(`publishPlugins`) — نفس commit، وسم `vX.Y.Z`
- **Build**: `./gradlew build` · **Tests**: `./gradlew check` · **بوابة التغطية**: `koverThresholdCheck` (≥ 85 %)

🌐 اللغات: [English](../README.md) | [中文](README.zh.md) | [हिन्दी](README.hi.md) | [Español](README.es.md) | [Français](README.fr.md) | **العربية** | [বাংলা](README.bn.md) | [Português](README.pt.md) | [Русский](README.ru.md) | [اردو](README.ur.md)

---

## تطبيق الإضافة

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

مع `configPath` صالح تُسجَّل خط الأنابيب الكامل؛ وبدونه (أو إذا كان الملف مفقودًا/غير صالح)
تدخل الإضافة **وضع scaffold-only** (`generateSite`, `generateSiteFromIntention`,
`deployProfile`). تُسجَّل مهام الهيكل والمظهر وتحقق البناء وصيانة المتغيرات
**دون شرط**: لا تطلب `site.yml` أبدًا، فالموقع يوفّر بياناته.

سطر الأوامر: `./gradlew <task>` — أضف `-P<property>=<value>` للخصائص المذكورة في كل قسم.
يُحترم `gradle.properties` في `bakery.config.path=site.yml`.

## الاستهلاك عبر runner-gradle ‏(N3)

[`runner-gradle`](../../../runner-gradle) هو منسّق الـ workspace الخفيف (N3) الذي يطبّق
الإضافة المنشورة ويوجّهها إلى موقع واحد في كل مرة. مستودع الموقع **data-only**
(`site.yml`، `site.model.yml`، `jbake/`، `maquette/`) — لا يحمل build ‏Gradle خاصًا به.
يحلّ runner الإضافة عبر catalogue الـ workspace المنشور (`ws.plugins.bakery`) ويوصل إعداد
الموقع المسمّى في `-PsiteName`:

- `-PsiteName=<domain>` (مطلوب) — يختار الموقع؛ يصبح مسار الإعداد
  `$OFFICE_PATH/sites/<domain>/site.yml` (`OFFICE_PATH` افتراضي `~/workspace/office`).
- `-Pchannel=central|jitpack` — قناة النشر المستخدمة لحلّ catalogue/الإضافة (افتراضي `central`).
- كل خاصية bakery ‏`-P` تمرّ كما هي (`-Pstructure=…`، `-PsiteStructureRoot=…`،
  `-PvariantLanguages=…`، `-PvariantTocTitleLabels=…`، …).
- تمرير LLM اختياري: `-PllmSingleEndpoint=<url>` (مع `-PllmModel=<name>`) يضبط endpoint
  ‏`ia { }` صريحًا، `-PllmPlantumlModel=<name>` يوجّه نموذج الرسوم، و
  `-PiaParseRepairEnabled=true` يفعّل إصلاح التحليل بمساعدة.

من `runner-gradle/`:

```bash
./gradlew -PsiteName=talaria verifySiteStructure
./gradlew -PsiteName=talaria bake
./gradlew -PsiteName=talaria serve
./gradlew -PsiteName=talaria publishSite
./gradlew -PsiteName=talaria scanVariantDefects
```

يثبّت runner catalogue/BOM الـ workspace حتى يحلّ كل موقع يُخبز عبر N3 نفس الإضافة المنشورة
ونفس مجموعة التبعيات. build المستهلك المباشر (مثال [README الجذر](../../README.md)) يطبّق
الإضافة بنفسه؛ كلا المسارين يشغّلان المهام نفسها وعقد `site.yml` / `site.model.yml` نفسه.

## catalogue المهام

### دورة الحياة والتسليم

| المهمة | المجموعة | ما تفعله |
|--------|----------|----------|
| `bake` | — | عرض مرجع JBake |
| `bakeVariants` | transform | يخبز كل متغير `i18n/{lang}/` قابل للنشر بمحرك داعم للرسوم |
| `pagefind` | transform | يفهرس الشجرة المخبوزة بـ Pagefind (لكل لغة) |
| `validateSearchIndex` | validate | حارس: فهرس غير فارغ لكل لغة مُهيّأة |
| `serve` | info | خادم ثابت للشجرة المخبوزة (مرجع + متغيرات). `-PservePort` (افتراضي `8820`) |
| `publishSite` | publish | مجمّع: `bake` + `deploySite` + `accessibilityAudit` |
| `deploySite` / `deployMaquette` / `deployProfile` | deploy | دفع JGit للشجرة المخبوزة / النموذج / ملفات الملف الشخصي |
| `pushCiMirror` | deploy | ينشر مصدر الموقع + طبقة مرآة CI (`pushCiMirror`) |
| `deployNetlify` | deploy | نشر برفع مباشر إلى Netlify (digest-aware، `dryRun` متاح) |
| `publishSiteNetlify` | publish | `bake` + `deployNetlify` + `accessibilityAudit` |
| `publishSiteAll` | publish | كل الأهداف المهيأة (Pages + Netlify) |
| `generateNetlifyToml` | deploy | يكتب `netlify.toml` و`_headers` و`_redirects` (مخرجات opt-in فقط) |
| `provisionDns` | deploy | يطابق سجلات DNS في OVH مع قسم `dns:` (dry-run افتراضيًا) |

### هياكل الموقع والتحقق data-only

| المهمة | المجموعة | العقد والإعداد |
|--------|----------|----------------|
| `generateSite` | generate | scaffold حتمي. `-Pstructure=basic\|blog\|personal-brand\|pos\|software-lib` |
| `captureSiteStructure` | — | يستخرج `site.model.yml` من المسارات و`jbake.properties` (لا الأجسام ولا `site.yml`) |
| `verifySiteStructure` | — | حارس عقد الهيكل. `-PsiteStructureRoot` (`.`)، `-PsiteStructureModel` (`<root>/site.model.yml`)، `-PsiteStructureForbiddenTerms` (CSV) |
| `applySiteAppearance` | — | ينفّذ تمريرات المظهر المعلنة في `appearance:` |
| `captureBakedStructure` / `compareBakedSite` | verification | بيان golden هيكلي وحارس الانحراف. `-PbakeDir` (`build/bake`)، `-PbakedStructureGolden` |
| `verifyBakedVariants` / `verifyBakedDiagrams` | — | يتحقق من المتغيرات المخبوزة والرسوم. `-PverifyBakeDir`، `-PverifyReferenceDir`، `-PverifyLanguages` (CSV)، `-PverifyBaselineFile` |
| `verifyDeployedSite` / `reportDeployedSite` | — | يدقق القطعة المنشورة مقابل `deployment:`. `-PsiteStructureRoot`، `-PsiteStructureModel`، `-PdeployedSiteReportDir`، `-PdeployedSiteWriteBaseline=true` |

### المحتوى وi18n

| المهمة | المجموعة | ما تفعله |
|--------|----------|----------|
| `generateSiteFromIntention` / `generateArticle` / `generateTheme` | generate | scaffold ومقال وثيم بمساعدة LLM من نوايا DSL |
| `generateArticleImages` | generate | بطاقات المقالات / `og:image` من سلسلة المزوّدين (opt-in، مخزّن بالبيان) |
| `migrateToI18n` | transform | يهاجر القوالب إلى `i18n/{lang}/` ويستخرج الرسائل (`i18nMigration {}`) |
| `migrateContentI18n` | transform | ترجمة delta للمقالات عبر `document-gradle` (`contentI18nMigration {}`)، block-aware، مع إعادة محاولة الكتل `PENDING` |
| `translateTemplates` / `materializeTemplates` | transform | يوطّن القوالب؛ يجسّد شجرة قابلة للنشر من حزمة مجمّدة (صفر LLM) |
| `translateI18nClient` | transform | ترجمة delta لقواميس JS (`i18nClient {}`)، مع دعم الـ catalogues المتداخلة |
| `injectLangSwitch` / `injectSeo` / `localizeSeoHead` | transform | مبدّل لغة same-page، chrome SEO، `<head>` محلي لكل متغير |
| `injectRtlDirection` | transform | يضيف `:jbake-lang:` واتجاه RTL (`ar`، `ur`، `fa`) إلى المقالات المترجمة |
| `scaffoldContactSec` | transform | scaffold محصّن لنموذج الاتصال (Turnstile، rate limit، honeypot، PoW) |
| `generatePivotYaml` | transform | يحوّل ملف AsciiDoc إلى pivot YAML (فصل الهيكل/المحتوى) |

حارس جودة استجابات LLM: الرفض أو تسرّب الاستدلال فشل ترجمة، لا ملفًا مكتوبًا أبدًا
(`LlmResponseQuality`). خيارات `ia {}`: `baseUrl`، `modelName`، `timeout`، `enabled`،
`plantumlModelName` (نموذج مخصص للرسوم)، `parseRepairEnabled` (إصلاح تحليل
بمساعدة opt-in).

### صيانة المتغيرات وإعادة فتحها (حتمي، بلا LLM)

| زوج المهام | predicate |
|------------|-----------|
| `scanVariantDefects` / `repairVariantDefects` | frontmatter هيكلي، label ‏PlantUML، toc macro، خيارات الجدول، sentinels ‏LLM |
| `scanCorruptedTranslations` / `purgeCorruptedTranslations` | تسرّب مرجعي / sentinel نموذج في المقالات **والقوالب** |
| `scanFrozenProse` / `reopenFrozenProse` | نثر مرجعي ما زال verbatim |
| `scanBrokenDiagrams` / `reopenBrokenDiagrams` | سطر جديد خام في label ‏PlantUML بين علامتي اقتباس (إعادة محاولة جراحية للكتلة) |
| `scanRefusals` / `reopenRefusals` | رفض LLM (على مستوى الكتلة عندما ينطبق الهيكل) |
| `scanIncompleteDiagrams` / `reopenIncompleteDiagrams` | رسم ما زال باللغة المرجعية؛ المقالات المتباعدة تُحيَّد |
| `reportConvergence` | تقرير تقارب لكل لغة (`build/bakery/convergence-report.adoc`) |

الإعداد: `-PvariantBakeRoot` (`jbake`)، `-PvariantLanguages` (CSV، افتراضي: كل متغير)،
`-PreferenceLanguage` (`fr`)، `-PvariantTocTitleLabels`
(`i18n/toc-title-labels.properties`)، `-PconvergenceSiteName`. تذهب التقارير إلى
`build/bakery/*.txt`؛ كل كتابة delta-only (قانون اقتصاد الحبر). غياب label ‏`toc-title`
يفشل برسالة قابلة للتنفيذ.

### التدقيق والتحقق

| المهمة | المجموعة | ما تفعله |
|--------|----------|----------|
| `accessibilityAudit` | audit | تدقيق WCAG/RGAA للموقع المخبوز (JSON/ASCII) — DSL ‏`a11y {}` |
| `validateFirebaseConfig` | validate | تماسك إعداد Firebase |
| `verifyConfigurationMapping` | verification | تعيين YAML → `SiteConfiguration`، تقنيع الأسرار، تماسك وضع i18n |
| `collectSiteConfig` | collect | تهيئة إعداد Bakery |
| `collectSiteContext` | collect | سياق الموقع → `build/bakery/metadata.json` |
| `collectAugmentedContext` | collect | السياق المعزّز (segregation + enrichment + budget) → `build/bakery/augmented-context.json` |
| `installPlaywright` | verification | يثبّت Chromium لـ E2E |

## مرجع DSL — `bakery { … }`

خصائص عليا: `configPath`، `sitesBaseDir`، `siteName`، `siteType` (`blog`/`basic`)،
`language`، `supportedLanguages`. الكتل الفرعية:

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

`dryRun = true` افتراضيًا في نوايا الترجمة: الاستدعاء العَرَضي لا ينادي LLM المدفوع أبدًا.
التجاوزات `-P` تعكس هذه الحقول (`contentI18nSource`، `contentI18nOutput`،
`contentI18nTargetLangs`، `contentI18nDryRun`، `i18nClientSource`،
`i18nClientTargetLangs`، `materializeSourceLang`، `templateSourceLang`،
`templateTargetLangs`، …).

## هياكل الموقع (أوضاع data-free)

يعيش **الوضع** في `src/main/resources/site-<mode>/` (jbake.properties، محتوى تجريبي،
قوالب بارامترية، `site.model.yml` بplaceholders، أصول). يصدر **المثيل** ملف
`site.model.yml` data-free (الوضع، placeholders الهوية، الأقسام، القوالب، فتحات chrome،
شكل i18n، الحرّاس، واختياريًا `subsite` و`appearance` و`deployment` و`pos`) بجوار `site.yml`
المستبعد عبر gitignored.

| الوضع | الشكل النموذجي |
|-------|----------------|
| `basic` | موقع أدنى (index، about، contact) |
| `blog` | مدونة بمقالات ووسوم وأرشيفات |
| `personal-brand` | موقع شخصي بمدونة وأقسام وحرّاس chrome |
| `pos` | موقع نقطة بيع: catalogue، offer، checkout، payment-return، legal، contact؛ كتلة `pos:` |
| `software-lib` | موقع مكتبة برمجية / توثيق؛ يدعم تركيب المواقع الفرعية |

الموقع الفرعي (مثل توثيق مركّب تحت `/magic-stick/`) هو **overlay مثيل** للوضع
`software-lib` (`subsite { id, mount, parent }`)، لا وضع جديد. موارد scaffold محمية
بالخصوصية (`SiteStructurePrivacyGuard`)، و`captureSiteStructure` لا يقرأ أجسام المحتوى
ولا `site.yml` أبدًا.

## تقارير وإعداد صيانة المتغيرات

كل مهام الصيانة/إعادة الفتح تحترم تخطيط المتغيرات (`VariantLayout`): `referenceContent`،
`blog`، `blockChecksums`، والمتغيرات تحت `{bake}/i18n/{lang}/`. القواعد data-driven
(التسميات من ملف `toc-title-labels.properties` الخاص بالموقع، اللغة المرجعية وجذر الخبز
من الخصائص)، لذا تخدم الإضافة نفسها المواقع أحادية اللغة وbaked-i18n وclient-i18n.

## الإصدار والقنوات

- إصدار الإضافة الذاتي مشتق من catalogue الـ workspace المنشور
  (`ws.versions.bakery.plugin`)؛ `-Pversion` يتجاوزه لبناء مدفوع بوسم.
- `-Pchannel=central` (افتراضي) يحلّ `education.cccp:*` عبر Maven Central وينشر إلى
  Central + Plugin Portal. `-Pchannel=jitpack` إسقاط قديم معطّل افتراضيًا (لا يُخلط مع
  إحداثيات Central أبدًا).
- الإصدار **منشور** فقط عندما يوجد على القناة؛ والإصدار المشتق ليس release
  (`BakeryPluginPublicationTest` يحمي ذلك).

## عقود N0 (MEMPHIS)

تُحلّ العقود من `education.cccp:workspace-catalog` (المصدر الوحيد للإصدارات) وتُستهلك عبر
catalogue ‏`ws` / منصة BOM:

| العقد | يوفّر |
|-------|-------|
| `agent-contracts` | Epic, UserStory, GradleTask, AgentState |
| `codebase-contracts` | ContextChannel, ChannelBudget, CompositeContext |
| `i18n-contracts` | SupportedLanguage, LanguageCatalog‏ (22 لغة), I18nConfig, LocaleResolver, MessageBundle |
| `ocr-contracts` | OcrEngine, OcrRequest, OcrResult |
| `plantuml-contracts` | ملكية الرسوم / منفذ الترجمة |
| `pipeline-contracts`, `runtime-contracts`, `llm-pool-contracts` | release notes، عقد جلسة runtime، مجمّع LLM |

## الاعتماديات الرئيسية

- **JBake** `2.7.0` + `jbake-gradle-plugin` `5.5.0` — محرك الموقع الثابت
- **Thymeleaf** `3.0.14.RELEASE` — اختبارات عرض القوالب
- **JGit** `7.8.0` (core + ssh + archive) + **xz** `1.12` — نشر gh-pages
- **AsciidoctorJ Diagram** `3.2.1` + PlantUML `1.2026.2` — الرسوم
- **LangChain4j** `1.22.0` + Ollama — خدمة LLM (النوايا، الترجمة)
- **Arrow-kt** `2.3.0` — النواة الوظيفية (Either/NonEmptyList) عند الـ seams
- **Rome** `2.1.0` — تحليل RSS
- **إضافة Gradle Node** `7.1.0` (Node 26) — Pagefind + Playwright
- **Playwright** `1.52.0` — E2E
- **Jackson** `2.21.2` (kotlin + yaml) — YAML/JSON
- **Mockito** `6.2.3` / `5.23.0`، **AssertJ** `3.27.7`، **JUnit Platform** `1.14.3`،
  **Cucumber** `7.34.3`، **Kover** `0.9.8`

## تنظيم الوحدات

```
bakery-plugin/
├── src/main/kotlin/bakery/
│   ├── BakeryPlugin.kt              # نقطة الدخول — يسجّل المهام (structure/verification/maintenance دون شرط، والبقية afterEvaluate)
│   ├── BakeryExtension.kt           # DSL (configPath, ia, theme, a11y, netlify, images, intentions…)
│   ├── BakeryConstants.kt           # مجموعات المهام وcatalogue اللغات المشترك
│   ├── SiteConfiguration.kt         # نموذج site.yml (bake, push*, firebase, seo, netlify, dns, images, i18n, contact…)
│   ├── SiteTaskRegistrar.kt         # bake, generateSite, pagefind, serve, validateSearchIndex, collectSiteConfig
│   ├── ContentTaskRegistrar.kt      # generate*, migrate*, translate*, inject*, materialize*, scaffoldContactSec, bakeVariants
│   ├── DeployTaskRegistrar.kt       # deploySite/Maquette/Profile, pushCiMirror, publishSite
│   ├── LensTaskRegistrar.kt         # collectSiteContext / collectAugmentedContext
│   ├── DnsTaskRegistrar.kt          # provisionDns (OVH)
│   ├── site/structure/              # أوضاع data-free: model, validator, capturer, verifier, privacy guard, tasks
│   ├── site/appearance/             # applySiteAppearance (chrome, pagefind scope, search wiring, hreflang, langswitch, seo)
│   ├── site/golden/                 # captureBakedStructure / compareBakedSite
│   ├── site/deploy/                 # verifyDeployedSite / reportDeployedSite
│   ├── verify/                      # verifyBakedVariants / verifyBakedDiagrams
│   ├── pos/                         # نموذج نقطة البيع (PosSpec, validator, brand/commerce/firebase specs)
│   ├── i18n/
│   │   ├── repair/                  # إصلاحات حتمية + VariantMaintenanceTaskRegistrar
│   │   ├── variant/                 # VariantLayout, VariantWorkState, VariantDeployability, bakeVariants, تقرير التقارب
│   │   │   └── reopen/              # FrozenProseReopener, BrokenDiagramReopener, RefusalReopener, IncompleteDiagramReopener
│   │   ├── audit/                   # ArtifactIntegrity, ChromeContract, LanguageCoverageAuditor, DraftExclusionAudit, ReferenceLanguageAudit, RefusalCatalog
│   │   ├── client/                  # client i18n (قواميس، تدقيقات المفتاح/التغطية/القالب/catalogue)
│   │   ├── shared/                  # LabelCatalogReader
│   │   └── model/                   # I18nMode, SiteModel, SiteModelResolver
│   ├── seo/ search/ langswitch/     # hreflang/canonical، توصيل/نطاق Pagefind، switcher page-aware + reachability
│   ├── image/                       # سلسلة المزوّدين (Cloudflare FLUX, HuggingFace, Gemini, Qwen-Image, Pollinations)
│   ├── netlify/                     # هدف نشر إضافي (planner، عميل API، toml)
│   ├── a11y/                        # تدقيق WCAG/RGAA (قواعد، تباين، DSL)
│   ├── llm/                         # LlmService / مجمّع Ollama، IaConfig
│   ├── article/ theme/ scaffold/    # DSL النوايا
│   ├── contact/ dns/ tree/ pivot/ serve/ # تحصين الاتصال، عميل OVH، شجرة الموقع، pivot، خادم ثابت
│   └── util/                        # Slugify, JsonEscape, analytics/firebase/forms DSLs
├── src/functionalTest/kotlin/       # اختبارات Gradle TestKit الوظيفية (shards A–F في CI)
├── src/e2eTest/kotlin/              # E2E Playwright
├── src/test/{kotlin,features,scenarios}  # JUnit 5 + Cucumber BDD (8 shards BDD في CI)
└── gradle/libs.versions.toml        # catalogue محلي (الإصدار الذاتي + إسقاط القناة)
```

## CI

- يشغّل `test.yml` الأمر `ci/run.sh test` (unit) + **8 shards BDD** + **6 shards
  functional** + مهمة fixture ‏POS + Node + E2E + مهمة تغطية Kover مدمجة؛ حرّاس تغطية
  الـ shards والـ lint مشتقّة من build script (`BakeryCucumberShardCoverageTest`).
- Lint: `ktlintCheck` بbaseline **فارغ**؛ أي انتهاك فشل حقيقي.
- القاعدة المحلية: **ترجمة/خبز محليًا، والاختبارات في CI**؛ CI الأحمر هو الدليل الوحيد.

## LLM endpoint

تستخدم مهام الترجمة والتأليف endpoint متوافقًا مع Ollama يُضبط عبر
`bakery { ia { baseUrl, modelName, timeout, enabled } }` (endpoint ‏Ollama الافتراضي:
`http://localhost:11434`). اختيار النموذج وبيانات الاعتماد إعداد على مستوى المثيل ويبقيان
خارج المستودع.

## أهداف النشر (Pages + Netlify)

`deploySite` (دفع Git، يخدمه GitHub Pages) بلا تغيير. Netlify هدف **إضافي**: موقع بلا قسم
`netlify:` لا يرى أي مهمة جديدة.

```yaml
# site.yml — اختياري
netlify:
  siteId: "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"   # ليس سرًا أبدًا
  tokenEnv: NETLIFY_AUTH_TOKEN                      # اسم متغير البيئة
  deploy:
    exclude: ["**/*.bak"]
    message: "bakery deploy"
    force: false
    dryRun: false
  verifyUrl: "https://example.org/"                 # smoke حي اختياري
  toml:
    enabled: false                                  # netlify.toml + _headers/_redirects
```

قواعد:
- الـ payload **مشترك**: يبقى `build/<bake.destDirPath>` بعد `deploySite` (يُحذف فقط
  مستودع Git المؤقت)، لذا يسلّم الهدفان الشجرة نفسها.
- `CNAME` و`**/*.bak` وأي مجلد `.git` لا تكون جزءًا من payload ‏Netlify أبدًا.
- التسلسل: CLI ‏(`-Pbakery.netlify.*`) > `gradle.properties` > DSL > `site.yml` >
  الافتراضيات؛ الرمز **اسم** متغير بيئة، لا قيمة أبدًا.

## Build والاختبارات والنشر

```bash
./gradlew build                                   # compile + unit + functional + BDD
./gradlew test                                    # اختبارات JUnit 5 الوحدوية
./gradlew functionalTest                          # اختبارات Gradle TestKit الوظيفية
./gradlew cucumberTest                            # Cucumber BDD
./gradlew e2eTest                                 # E2E Playwright (يثبّت Chromium)
./gradlew check                                   # functional + cucumber + kover (≥ 85 %)
./gradlew publishToMavenLocal -Pchannel=central   # نشر محلي
./gradlew publishAggregationToCentralPortal -Pchannel=central   # Maven Central
./gradlew publishPlugins -Pchannel=central        # Gradle Plugin Portal
```

## الرخصة

Apache License 2.0 — انظر [`LICENCE`](../LICENCE).

---

_جزء من منظومة CCCP Education — `groupId: education.cccp`._
