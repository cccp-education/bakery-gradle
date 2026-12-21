<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — صارف کی مثال

> `bakery-gradle` پلگ اِن کی کلون کے قابل صارف مثال — **JBake 2.7.0 + Thymeleaf** پر بنے اسٹیٹک سائٹ جنریٹر کے لیے build script اور `site.yml` کنفیگریشن، جس میں data-free سائٹ ڈھانچے، 22 زبانوں میں i18n، متعین (deterministic) ویریئنٹ دیکھ بھال، LLM کی مدد سے تحریر اور ملٹی ٹارگٹ ڈیلیوری شامل ہیں۔

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![License](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=License)](../bakery-plugin/LICENCE)

- **پلگ اِن ورژن**: `0.0.85` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4
- **اشاعت**: Maven Central **اور** Gradle Plugin Portal — ایک ہی commit، tag `vX.Y.Z`

🌐 زبانیں: [English](../README.md) | [中文](README.zh.md) | [हिन्दी](README.hi.md) | [Español](README.es.md) | [Français](README.fr.md) | [العربية](README.ar.md) | [বাংলা](README.bn.md) | [Português](README.pt.md) | [Русский](README.ru.md) | **اردو**

---

## یہ ریپوزٹری کیا ہے

یہ ریپوزٹری ایک **فوراً کلون کرنے کے قابل صارف مثال** ہے: روٹ build شائع شدہ پلگ اِن کو
بالکل اسی طرح لاگو کرتا ہے جیسے کوئی بیرونی پروجیکٹ کرتا ہے، اور متوقع `site.yml`
کنفیگریشن دکھاتا ہے۔ پلگ اِن خود [`bakery-plugin/`](../bakery-plugin/README.md) میں اپنے
**آزاد build** میں رہتا ہے (اپنا wrapper، settings، ورژن کیٹلاگ، سورس، ٹیسٹ اور CI)۔ روٹ
کبھی پلگ اِن build نہیں کرتا: وہ شائع شدہ ورژن استعمال کرتا ہے۔

```
.
├── build.gradle.kts              # صارف build — education.cccp.bakery لاگو کرتا ہے
├── settings.gradle.kts           # rootProject.name = "bakery-gradle"
├── gradle/libs.versions.toml     # کم سے کم صارف کیٹلاگ (پلگ اِن ورژنز)
├── site.yml                      # مثال کی اقدار اور راز (gitignored — کبھی commit نہ کریں)
├── site/                         # JBake مواد، ٹیمپلیٹس اور assets (ڈیمو سائٹ)
├── maquette/                     # UI ماک اپ اور کلائنٹ assets
└── bakery-plugin/                # پلگ اِن کا آزاد build (ٹاسک رنر گائیڈ کے لیے اس کا README دیکھیں)
```

`site.yml` **gitignored** ہے اور مثال کی اقدار (host، brand، repository، tokens، providers)
رکھتا ہے۔ ورژن شدہ ڈھانچہ `site.model.yml` میں ہے (نیچے دیکھیں)۔

## تیز آغاز

```bash
git clone <repository-url>
cd bakery-gradle

./gradlew tasks                       # صارف build شائع شدہ پلگ اِن resolve کرتا ہے
./gradlew bake                        # JBake سے ڈیمو سائٹ render کریں
./gradlew serve                       # بیک شدہ سائٹ مقامی طور پر serve کریں (پورٹ 8820)
```

شائع شدہ ورژن کی بجائے پلگ اِن کا مقامی build آزمائیں:

```bash
cd bakery-plugin && ./gradlew publishToMavenLocal && cd ..
./gradlew tasks
```

## build script میں پلگ اِن کا استعمال

`settings.gradle.kts` معیاری repos سے پلگ اِن resolve کرتا ہے (`mavenLocal()` مقامی طور پر
شائع شدہ build کو ترجیح دیتا ہے):

```kotlin
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        mavenLocal()
    }
}
```

`build.gradle.kts` پلگ اِن لاگو کرتا ہے اور YAML کنفیگریشن کی طرف اشارہ کرتا ہے:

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

`configPath` `gradle.properties` (`bakery.config.path=site.yml`) یا کمانڈ لائن
(`-Pbakery.config.path=site.yml`) سے بھی آ سکتا ہے۔ جب `configPath` غائب، فائل نہ ہو
یا غلط ہو تو پلگ اِن **scaffold-only موڈ** میں آتا ہے: `generateSite`،
`generateSiteFromIntention` اور `deployProfile` دستیاب رہتے ہیں۔ `site.yml` کے دیگر
تمام راستے (`bake.srcPath`، `pushPage.from`، `pushMaquette.from`، `pushProfile.from`)
کنفیگ فائل کی ڈائریکٹری کے نسبتی resolve ہوتے ہیں۔

## YAML کنفیگریشن — `site.yml`

اعلیٰ سطحی سیکشن اختیاری ہیں: سائٹ صرف وہی فعال کرتی ہے جو اعلان کرے۔ راز یہیں رہتے ہیں
(فائل gitignored ہے) اور logs و رپورٹس میں mask ہوتے ہیں۔

### Bake اور ڈیپلائے

```yaml
bake:
  srcPath: "site"          # JBake سورس روٹ (content, templates, assets)
  destDirPath: "bake"      # بیک شدہ آؤٹ پٹ، build ڈائریکٹری کے نسبتی
  cname: ""                # Pages payload میں لکھا گیا CNAME

pushPage:                  # GitHub Pages ڈیپلائے (git push، JGit)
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

pushMaquette:              # اختیاری: UI ماک اپ push کریں
  from: "maquette"
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "maquette"

pushProfile:               # اختیاری: پروفائل فائلیں push کریں (README.adoc, …)
  from: "."
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "profile"
profileFiles: ["README.adoc"]

pushCiMirror:              # اختیاری: سائٹ سورس + CI آئینہ دوسرے repo میں شائع کریں
  from: "."
  to: "ci-mirror-push"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "ci mirror"
```

### زبان اور i18n

```yaml
language: "fr"             # فعال حوالہ زبان
supportedLanguages: [fr, en, ar]   # اختیاری پابندی (N0 کیٹلاگ: 22 زبانیں)

i18n:
  mode: auto               # auto | baked | client | none
  sourceLanguage: "fr"
  languages: [fr, en, ar]  # خالی = N0 کیٹلاگ
  dictionaries: []         # client موڈ: i18n*.js راستے (روایت سے خودکار شناخت)
```

- `baked` — ہر زبان کے لیے `{bake}/i18n/{lang}/` کے تحت ویریئنٹ ٹری، اپنے head،
  Pagefind bundle اور زبان سوئچر کے ساتھ بیک شدہ۔
- `client` — ایک ٹری اور رن ٹائم پر بدلے جانے والے JS لغات، key کوریج اور اشاعت کی
  ہم آہنگی کے ساتھ۔
- `none` — یک زبان سائٹ۔
- `auto` (ڈیفالٹ) — لے آؤٹ فیصلہ کرتا ہے (ویریئنٹس → `baked`، لغات → `client`،
  کوئی نہیں → `none`)۔ ٹری سے متصادم واضح موڈ کنفیگریشن غلطی ہے (`verifyConfigurationMapping`)۔

### SEO، Netlify، DNS

```yaml
seo:                       # opt-in: canonical، hreflang، OG، Twitter، JSON-LD inject کرتا ہے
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

netlify:                   # opt-in اضافی ہدف (direct upload API)
  siteId: "<site-id>"      # کبھی راز نہیں
  tokenEnv: NETLIFY_AUTH_TOKEN   # environment variable کا نام، اس کی قدر نہیں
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

dns:                       # opt-in OVH provisioning (ڈیفالٹ dry-run)
  provider: "ovh"
  domain: "example.org"
  dryRun: true
  records:
    - { type: "A", name: "@", value: "185.199.108.153", ttl: 3600 }
    - { type: "CNAME", name: "www", value: "<org>.github.io.", ttl: 3600 }
  credentials: { applicationKey: "", applicationSecret: "", consumerKey: "" }
```

### مضمون کی تصاویر، فارم سلامتی، سائٹ chrome

```yaml
images:                    # opt-in AI مضمون کارڈز / og:image (provider زنجیر)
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
  # provider credentials environment variable کے نام ہیں
  # (cloudflareAccountIdEnv, cloudflareTokenEnv, huggingFaceTokenEnv,
  # geminiApiKeyEnv, qwenApiKeyEnv) — کبھی inline قدر نہیں

contact:                   # opt-in رابطہ فارم مضبوطی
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

پرانے سیکشن `firebase`، `googleForms`، `firebaseAuth`، `comments`، `analytics`،
`newsletter` اور `ollama` اسی شکل میں معاون رہتے ہیں (دیکھیں `SiteConfiguration.kt`)۔
`ollama` ترجمے کے کاموں میں استعمال ہونے والا LLM endpoint/model رکھتا ہے؛
`bakery { ia { … } }` DSL ترجیحی داخلہ نقطہ ہے۔

## Data-free سائٹ ڈھانچہ — `site.model.yml`

سائٹ اپنے gitignored `site.yml` کے ساتھ ایک **ڈھانچے کا معاہدہ (structure contract)** ورژن
کر سکتی ہے۔ ماڈل میں کوئی prose یا راز نہیں: شناخت کی اقدار `{{placeholders}}` ہیں جو
چلانے کے وقت `site.yml` سے resolve ہوتی ہیں۔ Parsing سخت ہے — نامعلوم key واضح طور پر ناکام ہوتی ہے۔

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

اختیاری بلاکس:

- `subsite: { id, mount, parent }` — کسی راستے کے تحت mounted سب سائٹ (مثلاً
  `/magic-stick/` کے تحت دستاویزات کی سائٹ) موجودہ موڈ کی **instance** ہے، نیا موڈ نہیں۔
- `appearance:` — appearance passes کا اعلان (contact legend، Pagefind scope،
  search wiring، hreflang، زبان سوئچر، header chrome، chrome surfaces،
  sitemap/robots SEO)۔ labels، slots، anchors اور markers سائٹ ڈیٹا ہیں۔
- `deployment:` — deployment آڈٹ پالیسی اور `verifyDeployedSite` کے زیر استعمال
  artifact/diagram/language-coverage baselines۔
- `pos:` — صرف `mode: pos` کے لیے؛ point-of-sale ڈیٹا (قیمتیں، تربیت، workflows،
  brand book، Firebase/Firestore معاہدے) رکھتا ہے، fail-fast تصدیق شدہ۔

ڈھانچے کے کام (`site.yml` درکار نہیں):

| کام | مقصد |
|-----|------|
| `generateSite -Pstructure=<mode>` | موڈ سے deterministic scaffold (`basic`، `blog`، `personal-brand`، `pos`، `software-lib`) |
| `captureSiteStructure` | سائٹ سے `site.model.yml` نکالتا ہے (راستے + `jbake.properties`، کبھی content body یا `site.yml` نہیں) |
| `verifySiteStructure` | معاہدہ guard: ڈائریکٹریز، ٹیمپلیٹس، مواد، i18n لے آؤٹ، سب سائٹ mount، privacy |
| `applySiteAppearance` | `appearance:` میں اعلان شدہ appearance passes چلاتا ہے |
| `captureBakedStructure` / `compareBakedSite` | بیک شدہ ٹری کا fingerprint اور ڈھانچہ جاتی drift پر ناکامی (roles/slots، کبھی prose نہیں) |
| `verifyBakedVariants` / `verifyBakedDiagrams` | حوالہ ٹری کے مقابل بیک شدہ ویریئنٹس اور diagrams کی تصدیق |
| `verifyDeployedSite` / `reportDeployedSite` | `deployment:` پالیسی اور baselines کے مقابل ڈیپلائے شدہ artifact کا آڈٹ |

مفید properties: `-PsiteStructureRoot=<dir>` (ڈیفالٹ `.`)،
`-PsiteStructureModel=<file>`، `-PsiteStructureForbiddenTerms=<csv>`،
`-PbakedStructureGolden=<file>`، `-PdeployedSiteReportDir=<dir>`،
`-PdeployedSiteWriteBaseline=true`۔

## روزمرہ کمانڈز

```bash
./gradlew generateSite -Pstructure=pos            # deterministic scaffold
./gradlew verifySiteStructure -PsiteStructureRoot=.
./gradlew bake                                    # JBake حوالہ ٹری
./gradlew bakeVariants                            # ہر ڈیپلائے کے قابل i18n ویریئنٹ
./gradlew pagefind                                # full-text تلاش انڈیکس
./gradlew serve                                   # مقامی اسٹیٹک سرور (پورٹ 8820، -PservePort)
./gradlew publishSite                             # bake (+ ویریئنٹس، pagefind) + deploy gh-pages
./gradlew publishSiteAll                          # تمام کنفیگر شدہ ہدف (Pages + Netlify)
```

مکمل ٹاسک کیٹلاگ (i18n ترجمہ، ویریئنٹ دیکھ بھال اور دوبارہ کھولنا، audits، تصاویر، Netlify،
DNS) اور تمام `-P` properties [پلگ اِن گائیڈ](../bakery-plugin/README.md) میں دستاویزی ہیں۔

## پیشگی تقاضے

- **Java** 25 (toolchain)
- **Gradle** 9.9.4+ (ہر صارف میں wrapper شامل)
- **Node.js** 26 (Pagefind، Playwright، Gradle Node plugin `7.1.0` کے ذریعے)
- **Ollama** ترجمہ اور تحریر کے کاموں کے لیے — روٹیشن `11437–11465`؛ `11435–11436`
  ممنوع؛ `11434` مخصوص (صرف واضح dogfooding)۔ مجاز ماڈل:
  `gpt-oss:120b-cloud`، `gemma4:31b-cloud`، `deepseek-v4.1-flash:cloud`۔ CI مخصوص
  پورٹ `11466–11467` اور `qwen3:0.6b` استعمال کرتا ہے۔

## مسائل کا حل

| علامت | حل |
|-------|-----|
| `configPath is not set` | `bakery { configPath = "site.yml" }`، `gradle.properties` میں `bakery.config.path`، یا `-Pbakery.config.path=...` سیٹ کریں |
| `Failed to parse configuration file` | YAML درست کریں؛ پلگ اِن scaffold-only پر واپس آتا ہے |
| `Unknown site structure '<mode>'` | `basic`، `blog`، `personal-brand`، `pos` یا `software-lib` استعمال کریں |
| `i18n.mode=baked requires a variants tree` | `{bake}/i18n/{lang}/` بنائیں یا `mode: auto` استعمال کریں |
| `missing toc-title label` | `-PvariantTocTitleLabels=<file.properties>` سے سائٹ ڈیٹا فائل دیں |
| Netlify token غائب | `netlify.tokenEnv` میں نامزد environment variable export کریں |
| `Java heap space` | `export GRADLE_OPTS="-Xmx2g"` |
| Playwright Chromium غائب | `./gradlew installPlaywright` |
| gh-pages push مسترد | JGit creds اور `site.yml` میں `pushPage` جانچیں |

گورننس کے لیے [`bakery-plugin/AGENT.adoc`](../bakery-plugin/AGENT.adoc) اور ٹاسک رنر گائیڈ
و plugin internals کے لیے [`bakery-plugin/README.md`](../bakery-plugin/README.md) دیکھیں۔

## لائسنس

Apache License 2.0 — دیکھیں [`bakery-plugin/LICENCE`](../bakery-plugin/LICENCE)۔

---

_CCCP Education ماحولیاتی نظام کا حصہ — `groupId: education.cccp`._
