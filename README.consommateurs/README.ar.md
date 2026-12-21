<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — مثال للمستهلك

> مثال قابل للاستنساخ لمستهلك إضافة `bakery-gradle` — إعداد build script وملف `site.yml` لمولّد مواقع ثابتة مبني على **JBake 2.7.0 + Thymeleaf**، مع هياكل مواقع data-free، وi18n بـ 22 لغة، وصيانة حتمية للمتغيرات، وتأليف بمساعدة LLM، وتسليم متعدد الأهداف.

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![الرخصة](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=%D8%A7%D9%84%D8%B1%D8%AE%D8%B5%D8%A9)](../bakery-plugin/LICENCE)

- **إصدار الإضافة**: `0.0.85` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4
- **النشر**: Maven Central **و** Gradle Plugin Portal — نفس commit، وسم `vX.Y.Z`

🌐 اللغات: [English](../README.md) | [中文](README.zh.md) | [हिन्दी](README.hi.md) | [Español](README.es.md) | [Français](README.fr.md) | **العربية** | [বাংলা](README.bn.md) | [Português](README.pt.md) | [Русский](README.ru.md) | [اردو](README.ur.md)

---

## ما هذا المستودع

هذا المستودع **مثال مستهلك جاهز للاستنساخ**: يطبّق build الجذر الإضافة المنشورة تمامًا كما
يفعل أي مشروع خارجي، ويعرض إعداد `site.yml` المتوقّع. الإضافة نفسها تعيش في **build مستقل**
تحت [`bakery-plugin/`](../bakery-plugin/README.md) (مع wrapper وsettings وcatalogue إصدارات
ومصادر واختبارات وCI خاصة بها). الجذر لا يبني الإضافة أبدًا: بل يستهلك إصدارًا منشورًا.

```
.
├── build.gradle.kts              # build المستهلك — يطبّق education.cccp.bakery
├── settings.gradle.kts           # rootProject.name = "bakery-gradle"
├── gradle/libs.versions.toml     # catalogue مستهلك أدنى (إصدارات الإضافة)
├── site.yml                      # قيم المثيل والأسرار (gitignored — لا تُلتزم أبدًا)
├── site/                         # محتوى JBake وقوالبه وأصوله (موقع تجريبي)
├── maquette/                     # نموذج واجهة المستخدم وأصول العميل
└── bakery-plugin/                # build مستقل للإضافة (انظر README الخاص به لدليل مشغّل المهام)
```

`site.yml` **مستبعد عبر gitignored** ويحمل قيم المثيل (المضيف، العلامة، المستودع، الرموز،
المزوّدون). الهيكل المُصدَّر بالإصدار موجود في `site.model.yml` (أدناه).

## البدء السريع

```bash
git clone <repository-url>
cd bakery-gradle

./gradlew tasks                       # build المستهلك يحلّ الإضافة المنشورة
./gradlew bake                        # يعرض الموقع التجريبي عبر JBake
./gradlew serve                       # يخدم الموقع المخبوز محليًا (المنفذ 8820)
```

لتجربة build محلي للإضافة بدلًا من الإصدار المنشور:

```bash
cd bakery-plugin && ./gradlew publishToMavenLocal && cd ..
./gradlew tasks
```

## استهلاك الإضافة في build script

يحلّ `settings.gradle.kts` الإضافة من المستودعات القياسية (`mavenLocal()` يعطي الأولوية
لبناء منشور محليًا):

```kotlin
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        mavenLocal()
    }
}
```

يطبّق `build.gradle.kts` الإضافة ويشير إلى إعداد YAML:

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

يمكن أن يأتي `configPath` أيضًا من `gradle.properties` (`bakery.config.path=site.yml`) أو
سطر الأوامر (`-Pbakery.config.path=site.yml`). عند غياب `configPath` أو غياب الملف أو
عدم صلاحيته، تدخل الإضافة في **وضع scaffold-only**: تبقى `generateSite` و
`generateSiteFromIntention` و`deployProfile` متاحة. تُحلّ بقية مسارات `site.yml`
(`bake.srcPath`، `pushPage.from`، `pushMaquette.from`، `pushProfile.from`) نسبةً إلى
مجلد ملف الإعداد.

## إعداد YAML — `site.yml`

الأقسام العليا اختيارية: الموقع يفعّل فقط ما يعلنه. الأسرار توجد هنا (الملف gitignored)
وتُقنَّع في السجلات والتقارير.

### البناء والنشر

```yaml
bake:
  srcPath: "site"          # جذر مصادر JBake (content, templates, assets)
  destDirPath: "bake"      # المخرجات المخبوزة، نسبةً إلى مجلد build
  cname: ""                # CNAME يُكتب في payload الخاص بـ Pages

pushPage:                  # نشر GitHub Pages (git push، JGit)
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

pushMaquette:              # اختياري: دفع نموذج الواجهة
  from: "maquette"
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "maquette"

pushProfile:               # اختياري: دفع ملفات الملف الشخصي (README.adoc، …)
  from: "."
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "profile"
profileFiles: ["README.adoc"]

pushCiMirror:              # اختياري: نشر مصدر الموقع + مرآة CI إلى مستودع آخر
  from: "."
  to: "ci-mirror-push"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "ci mirror"
```

### اللغة وi18n

```yaml
language: "fr"             # لغة المرجع النشطة
supportedLanguages: [fr, en, ar]   # تقييد اختياري (catalogue N0: 22 لغة)

i18n:
  mode: auto               # auto | baked | client | none
  sourceLanguage: "fr"
  languages: [fr, en, ar]  # فارغ = catalogue N0
  dictionaries: []         # وضع client: مسارات i18n*.js (تُكتشف تلقائيًا بالاصطلاح)
```

- `baked` — شجرة متغيرات لكل لغة تحت `{bake}/i18n/{lang}/`، تُخبز بهيدها الخاص
  وحزمة Pagefind الخاصة بها ومبدّل اللغة.
- `client` — شجرة واحدة مع قواميس JS تُبدّل وقت التشغيل، مع تغطية المفاتيح وتكافؤ النشر.
- `none` — موقع أحادي اللغة.
- `auto` (افتراضي) — التخطيط يقرّر (متغيرات → `baked`، قواميس → `client`،
  لا شيء → `none`). الوضع الصريح الذي يناقض الشجرة خطأ إعداد (`verifyConfigurationMapping`).

### SEO، Netlify، DNS

```yaml
seo:                       # opt-in: يحقن canonical وhreflang وOG وTwitter وJSON-LD
  siteName: "<اسم الموقع>"
  brand: "<العلامة>"
  defaultOgImage: "/img/og-default.png"
  twitterHandle: "@handle"
  websiteUrl: "https://example.org/"
  inLanguage: "fr"
  person:
    name: "<المؤلف>"
    url: "https://example.org/about/"
    jobTitle: "<المسمى>"
    sameAs: ["https://github.com/<user>"]

netlify:                   # هدف إضافي opt-in (API رفع مباشر)
  siteId: "<site-id>"      # ليس سرًا أبدًا
  tokenEnv: NETLIFY_AUTH_TOKEN   # اسم متغير البيئة، لا قيمته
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

dns:                       # تجهيز OVH اختياري (dry-run افتراضيًا)
  provider: "ovh"
  domain: "example.org"
  dryRun: true
  records:
    - { type: "A", name: "@", value: "185.199.108.153", ttl: 3600 }
    - { type: "CNAME", name: "www", value: "<org>.github.io.", ttl: 3600 }
  credentials: { applicationKey: "", applicationSecret: "", consumerKey: "" }
```

### صور المقالات، أمن النموذج، chrome الموقع

```yaml
images:                    # بطاقات مقالات AI / og:image اختياري (سلسلة مزوّدين)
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
  # بيانات اعتماد المزوّدين هي أسماء متغيرات بيئة
  # (cloudflareAccountIdEnv, cloudflareTokenEnv, huggingFaceTokenEnv,
  # geminiApiKeyEnv, qwenApiKeyEnv) — لا قيمًا مضمّنة أبدًا

contact:                   # تحصين نموذج الاتصال opt-in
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

تبقى الأقسام القديمة `firebase` و`googleForms` و`firebaseAuth` و`comments` و`analytics`
و`newsletter` و`ollama` مدعومة بالشكل نفسه (انظر `SiteConfiguration.kt`). يحمل `ollama`
نقطة نهاية/نموذج LLM المستخدم في مهام الترجمة؛ DSL `bakery { ia { … } }` هو نقطة الدخول
المفضّلة.

## هيكل الموقع data-free — `site.model.yml`

يمكن للموقع إصدار **عقد هيكل** بجوار `site.yml` المستبعد عبر gitignored. لا يحتوي النموذج
على نثر ولا أسرار: قيم الهوية هي `{{placeholders}}` تُحلّ من `site.yml` وقت التنفيذ.
التحليل صارم — مفتاح غير معروف يفشل بوضوح.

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

كتل اختيارية:

- `subsite: { id, mount, parent }` — موقع فرعي مُركّب تحت مسار (مثل موقع وثائق تحت
  `/magic-stick/`) هو **مثيل** لوضع قائم، لا وضع جديد.
- `appearance:` — يعلن تمريرات المظهر (legend الاتصال، نطاق Pagefind، توصيل البحث،
  hreflang، مبدّل اللغة، header chrome، أسطح chrome، SEO sitemap/robots). التسميات
  والفتحات والمراسي والعلامات بيانات الموقع.
- `deployment:` — سياسة تدقيق النشر وخطوط أساس القطع/الرسوم/تغطية اللغات التي يستهلكها
  `verifyDeployedSite`.
- `pos:` — فقط لـ `mode: pos`؛ يحمل بيانات نقطة البيع (الأسعار، التكوينات، سير العمل،
  دليل العلامة، عقود Firebase/Firestore)، تُتحقق fail-fast.

مهام الهيكل (لا تتطلب `site.yml`):

| المهمة | الغرض |
|--------|-------|
| `generateSite -Pstructure=<mode>` | scaffold حتمي من وضع (`basic`، `blog`، `personal-brand`، `pos`، `software-lib`) |
| `captureSiteStructure` | يستخرج `site.model.yml` من الموقع (المسارات + `jbake.properties`، لا أجسام المحتوى ولا `site.yml` أبدًا) |
| `verifySiteStructure` | حارس العقد: المجلدات، القوالب، المحتوى، تخطيط i18n، تركيب الموقع الفرعي، الخصوصية |
| `applySiteAppearance` | يطبّق تمريرات المظهر المعلنة في `appearance:` |
| `captureBakedStructure` / `compareBakedSite` | بصمة للشجرة المخبوزة وفشل عند الانحراف الهيكلي (roles/slots، لا النثر أبدًا) |
| `verifyBakedVariants` / `verifyBakedDiagrams` | يتحقق من المتغيرات المخبوزة والرسوم المعروضة مقابل الشجرة المرجعية |
| `verifyDeployedSite` / `reportDeployedSite` | يدقق القطعة المنشورة مقابل سياسة `deployment:` وخطوط الأساس |

خصائص مفيدة: `-PsiteStructureRoot=<dir>` (افتراضي `.`)، `-PsiteStructureModel=<file>`،
`-PsiteStructureForbiddenTerms=<csv>`، `-PbakedStructureGolden=<file>`،
`-PdeployedSiteReportDir=<dir>`، `-PdeployedSiteWriteBaseline=true`.

## أوامر يومية

```bash
./gradlew generateSite -Pstructure=pos            # scaffold حتمي
./gradlew verifySiteStructure -PsiteStructureRoot=.
./gradlew bake                                    # شجرة مرجع JBake
./gradlew bakeVariants                            # كل متغير i18n قابل للنشر
./gradlew pagefind                                # فهرس البحث النصي الكامل
./gradlew serve                                   # خادم ثابت محلي (المنفذ 8820، -PservePort)
./gradlew publishSite                             # bake (+ المتغيرات، pagefind) + deploy gh-pages
./gradlew publishSiteAll                          # كل الأهداف المهيأة (Pages + Netlify)
```

catalogue المهام الكامل (ترجمة i18n، صيانة المتغيرات وإعادة فتحها، التدقيقات، الصور،
Netlify، DNS) وكل خصائص `-P` موثّقة في [دليل الإضافة](../bakery-plugin/README.md).

## المتطلبات المسبقة

- **Java** 25 (toolchain)
- **Gradle** 9.9.4+ (wrapper مرفق في كل مستهلك)
- **Node.js** 26 (Pagefind، Playwright، عبر إضافة Gradle Node `7.1.0`)
- **Ollama** لمهام الترجمة والتأليف — التدوير `11437–11465`؛ `11435–11436` محظوران؛
  `11434` محجوز (dogfooding صريح فقط). النماذج المسموحة: `gpt-oss:120b-cloud`،
  `gemma4:31b-cloud`، `deepseek-v4.1-flash:cloud`. تستخدم CI منافذ مخصصة
  `11466–11467` مع `qwen3:0.6b`.

## استكشاف الأخطاء

| العَرَض | الحل |
|---------|------|
| `configPath is not set` | عيّن `bakery { configPath = "site.yml" }` أو `bakery.config.path` في `gradle.properties` أو `-Pbakery.config.path=...` |
| `Failed to parse configuration file` | صحّح YAML؛ تعود الإضافة إلى scaffold-only |
| `Unknown site structure '<mode>'` | استخدم `basic` أو `blog` أو `personal-brand` أو `pos` أو `software-lib` |
| `i18n.mode=baked requires a variants tree` | أنشئ `{bake}/i18n/{lang}/` أو استخدم `mode: auto` |
| `missing toc-title label` | وفّر ملف بيانات الموقع عبر `-PvariantTocTitleLabels=<file.properties>` |
| رمز Netlify مفقود | صدّر متغير البيئة المسمّى في `netlify.tokenEnv` |
| `Java heap space` | `export GRADLE_OPTS="-Xmx2g"` |
| Chromium Playwright مفقود | `./gradlew installPlaywright` |
| دفع gh-pages مرفوض | تحقق من بيانات JGit و`pushPage` في `site.yml` |

انظر [`bakery-plugin/AGENT.adoc`](../bakery-plugin/AGENT.adoc) للحوكمة و
[`bakery-plugin/README.md`](../bakery-plugin/README.md) لدليل مشغّل المهام وداخليات الإضافة.

## الرخصة

Apache License 2.0 — انظر [`bakery-plugin/LICENCE`](../bakery-plugin/LICENCE).

---

_جزء من منظومة CCCP Education — `groupId: education.cccp`._
