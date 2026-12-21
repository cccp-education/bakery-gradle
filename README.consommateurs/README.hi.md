<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — उपभोक्ता उदाहरण

> `bakery-gradle` प्लगइन का क्लोन-योग्य उपभोक्ता उदाहरण — **JBake 2.7.0 + Thymeleaf** पर बने स्टैटिक साइट जनरेटर के लिए बिल्ड-स्क्रिप्ट सेटअप और `site.yml` कॉन्फ़िगरेशन, जिसमें data-free साइट संरचनाएँ, 22 भाषाओं में i18n, निर्धारक (deterministic) वेरिएंट रखरखाव, LLM-सहायित लेखन और मल्टी-टार्गेट डिलीवरी शामिल हैं।

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![License](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=License)](../bakery-plugin/LICENCE)

- **प्लगइन संस्करण**: `0.0.85` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4
- **प्रकाशन**: Maven Central **और** Gradle Plugin Portal — एक ही commit, tag `vX.Y.Z`

🌐 भाषाएँ: [English](../README.md) | [中文](README.zh.md) | **हिन्दी** | [Español](README.es.md) | [Français](README.fr.md) | [العربية](README.ar.md) | [বাংলা](README.bn.md) | [Português](README.pt.md) | [Русский](README.ru.md) | [اردو](README.ur.md)

---

## यह रिपॉज़िटरी क्या है

यह रिपॉज़िटरी एक **तुरंत क्लोन करने योग्य उपभोक्ता उदाहरण** है: रूट बिल्ड प्रकाशित प्लगइन को
ठीक वैसे ही लागू करता है जैसे कोई बाहरी प्रोजेक्ट करता है, और अपेक्षित `site.yml`
कॉन्फ़िगरेशन दिखाता है। प्लगइन स्वयं [`bakery-plugin/`](../bakery-plugin/README.md) में
अपने **स्वतंत्र बिल्ड** में रहता है (अपना wrapper, settings, संस्करण कैटलॉग, स्रोत, परीक्षण
और CI)। रूट कभी प्लगइन बिल्ड नहीं करता: वह प्रकाशित संस्करण का उपभोग करता है।

```
.
├── build.gradle.kts              # उपभोक्ता बिल्ड — education.cccp.bakery लागू करता है
├── settings.gradle.kts           # rootProject.name = "bakery-gradle"
├── gradle/libs.versions.toml     # न्यूनतम उपभोक्ता कैटलॉग (प्लगइन संस्करण)
├── site.yml                      # उदाहरण मान और secrets (gitignored — कभी commit न करें)
├── site/                         # JBake सामग्री, टेम्पलेट और assets (डेमो साइट)
├── maquette/                     # UI मॉक और क्लाइंट assets
└── bakery-plugin/                # प्लगइन का स्वतंत्र बिल्ड (टास्क रनर गाइड के लिए उसका README देखें)
```

`site.yml` **gitignored** है और उदाहरण मान (host, brand, repository, tokens, providers)
रखता है। संस्करणबद्ध संरचना `site.model.yml` में रहती है (नीचे देखें)।

## त्वरित प्रारंभ

```bash
git clone <repository-url>
cd bakery-gradle

./gradlew tasks                       # उपभोक्ता बिल्ड प्रकाशित प्लगइन resolve करता है
./gradlew bake                        # JBake से डेमो साइट render करें
./gradlew serve                       # बेक्ड साइट स्थानीय रूप से serve करें (पोर्ट 8820)
```

प्रकाशित संस्करण के बजाय प्लगइन का स्थानीय बिल्ड आज़माने के लिए:

```bash
cd bakery-plugin && ./gradlew publishToMavenLocal && cd ..
./gradlew tasks
```

## बिल्ड स्क्रिप्ट में प्लगइन का उपभोग

`settings.gradle.kts` मानक रिपॉज़िटरी से प्लगइन resolve करता है (`mavenLocal()` स्थानीय
प्रकाशित बिल्ड को प्राथमिकता देता है):

```kotlin
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        mavenLocal()
    }
}
```

`build.gradle.kts` प्लगइन लागू करता है और YAML कॉन्फ़िगरेशन की ओर इंगित करता है:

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

`configPath` `gradle.properties` (`bakery.config.path=site.yml`) या कमांड लाइन
(`-Pbakery.config.path=site.yml`) से भी आ सकता है। जब `configPath` अनुपस्थित, गायब या
अमान्य हो, प्लगइन **scaffold-only मोड** में आता है: `generateSite`,
`generateSiteFromIntention` और `deployProfile` उपलब्ध रहते हैं। `site.yml` के अन्य सभी
पथ (`bake.srcPath`, `pushPage.from`, `pushMaquette.from`, `pushProfile.from`)
कॉन्फ़िग फ़ाइल की डायरेक्टरी के सापेक्ष resolve होते हैं।

## YAML कॉन्फ़िगरेशन — `site.yml`

शीर्ष-स्तरीय sections वैकल्पिक हैं: साइट केवल वही सक्रिय करती है जो घोषित करती है।
Secrets यहीं रहते हैं (फ़ाइल gitignored है) और logs तथा रिपोर्ट में mask होते हैं।

### Bake और डिप्लॉयमेंट

```yaml
bake:
  srcPath: "site"          # JBake स्रोत रूट (content, templates, assets)
  destDirPath: "bake"      # बेक्ड आउटपुट, build डायरेक्टरी के सापेक्ष
  cname: ""                # Pages payload में लिखा जाने वाला CNAME

pushPage:                  # GitHub Pages डिप्लॉयमेंट (git push, JGit)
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

pushMaquette:              # वैकल्पिक: UI मॉक push करें
  from: "maquette"
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "maquette"

pushProfile:               # वैकल्पिक: profile फ़ाइलें push करें (README.adoc, …)
  from: "."
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "profile"
profileFiles: ["README.adoc"]

pushCiMirror:              # वैकल्पिक: साइट स्रोत + CI मिरर किसी अन्य repo में प्रकाशित करें
  from: "."
  to: "ci-mirror-push"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "ci mirror"
```

### भाषा और i18n

```yaml
language: "fr"             # सक्रिय संदर्भ भाषा
supportedLanguages: [fr, en, ar]   # वैकल्पिक प्रतिबंध (N0 कैटलॉग: 22 भाषाएँ)

i18n:
  mode: auto               # auto | baked | client | none
  sourceLanguage: "fr"
  languages: [fr, en, ar]  # खाली = N0 कैटलॉग
  dictionaries: []         # client मोड: i18n*.js पथ (परंपरा से स्वतः पहचाने जाते हैं)
```

- `baked` — हर भाषा के लिए `{bake}/i18n/{lang}/` के अंतर्गत एक वेरिएंट ट्री, जिसे
  उसके अपने head, Pagefind bundle और भाषा स्विचर के साथ बेक किया जाता है।
- `client` — एक ही ट्री और रनटाइम पर बदले जाने वाले JS शब्दकोश, key कवरेज और
  प्रकाशन समानता के साथ।
- `none` — एकभाषी साइट।
- `auto` (डिफ़ॉल्ट) — लेआउट निर्णय लेता है (वेरिएंट → `baked`, शब्दकोश → `client`,
  दोनों नहीं → `none`)। ट्री का खंडन करने वाला स्पष्ट मोड कॉन्फ़िगरेशन त्रुटि है
  (`verifyConfigurationMapping`)।

### SEO, Netlify, DNS

```yaml
seo:                       # opt-in: canonical, hreflang, OG, Twitter, JSON-LD inject करता है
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

netlify:                   # opt-in अतिरिक्त लक्ष्य (direct upload API)
  siteId: "<site-id>"      # कभी secret नहीं
  tokenEnv: NETLIFY_AUTH_TOKEN   # environment variable का नाम, उसकी value नहीं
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

dns:                       # opt-in OVH provisioning (डिफ़ॉल्ट dry-run)
  provider: "ovh"
  domain: "example.org"
  dryRun: true
  records:
    - { type: "A", name: "@", value: "185.199.108.153", ttl: 3600 }
    - { type: "CNAME", name: "www", value: "<org>.github.io.", ttl: 3600 }
  credentials: { applicationKey: "", applicationSecret: "", consumerKey: "" }
```

### लेख छवियाँ, फ़ॉर्म सुरक्षा, साइट chrome

```yaml
images:                    # opt-in AI लेख कार्ड / og:image (provider श्रृंखला)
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
  # provider credentials environment variable के नाम हैं
  # (cloudflareAccountIdEnv, cloudflareTokenEnv, huggingFaceTokenEnv,
  # geminiApiKeyEnv, qwenApiKeyEnv) — कभी inline मान नहीं

contact:                   # opt-in संपर्क फ़ॉर्म सुदृढ़ीकरण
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

पुराने sections `firebase`, `googleForms`, `firebaseAuth`, `comments`, `analytics`,
`newsletter` और `ollama` उसी आकार में समर्थित रहते हैं (देखें `SiteConfiguration.kt`)।
`ollama` अनुवाद कार्यों द्वारा उपयोग किए जाने वाले LLM endpoint/model को रखता है;
`bakery { ia { … } }` DSL पसंदीदा प्रवेश बिंदु है।

## Data-free साइट संरचना — `site.model.yml`

साइट अपने gitignored `site.yml` के पास एक **संरचना अनुबंध (structure contract)** संस्करणबद्ध
कर सकती है। मॉडल में कोई prose या secret नहीं होता: identity मान `{{placeholders}}` होते
हैं जो निष्पादन समय पर `site.yml` से resolve होते हैं। Parsing सख़्त है — अज्ञात key
स्पष्ट रूप से विफल होती है।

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

वैकल्पिक blocks:

- `subsite: { id, mount, parent }` — किसी पथ के अंतर्गत माउंट किया गया sub-site (जैसे
  `/magic-stick/` के अंतर्गत दस्तावेज़ साइट) मौजूदा मोड का **instance** है, नया मोड नहीं।
- `appearance:` — appearance passes घोषित करता है (contact legend, Pagefind scope,
  search wiring, hreflang, language switcher, header chrome, chrome surfaces,
  sitemap/robots SEO)। labels, slots, anchors और markers साइट डेटा हैं।
- `deployment:` — deployment audit नीति और `verifyDeployedSite` द्वारा उपभोग किए जाने वाले
  artifact/diagram/language-coverage baselines।
- `pos:` — केवल `mode: pos` के लिए; point-of-sale डेटा (मूल्य, प्रशिक्षण, workflows,
  brand book, Firebase/Firestore contracts) रखता है, fail-fast मान्य।

संरचना कार्य (`site.yml` आवश्यक नहीं):

| कार्य | उद्देश्य |
|-------|---------|
| `generateSite -Pstructure=<mode>` | मोड से निर्धारक scaffold (`basic`, `blog`, `personal-brand`, `pos`, `software-lib`) |
| `captureSiteStructure` | साइट से `site.model.yml` निकालें (पथ + `jbake.properties`, कभी content bodies या `site.yml` नहीं) |
| `verifySiteStructure` | अनुबंध guard: डायरेक्टरी, टेम्पलेट, सामग्री, i18n लेआउट, sub-site mount, privacy |
| `applySiteAppearance` | `appearance:` में घोषित appearance passes लागू करें |
| `captureBakedStructure` / `compareBakedSite` | बेक्ड ट्री का fingerprint और संरचनात्मक drift पर विफलता (roles/slots, prose कभी नहीं) |
| `verifyBakedVariants` / `verifyBakedDiagrams` | संदर्भ ट्री के विरुद्ध बेक्ड वेरिएंट और render किए गए diagrams जाँचें |
| `verifyDeployedSite` / `reportDeployedSite` | `deployment:` नीति और baselines के विरुद्ध तैनात artifact का audit |

उपयोगी properties: `-PsiteStructureRoot=<dir>` (डिफ़ॉल्ट `.`),
`-PsiteStructureModel=<file>`, `-PsiteStructureForbiddenTerms=<csv>`,
`-PbakedStructureGolden=<file>`, `-PdeployedSiteReportDir=<dir>`,
`-PdeployedSiteWriteBaseline=true`।

## दैनिक कमांड

```bash
./gradlew generateSite -Pstructure=pos            # निर्धारक scaffold
./gradlew verifySiteStructure -PsiteStructureRoot=.
./gradlew bake                                    # JBake संदर्भ ट्री
./gradlew bakeVariants                            # हर तैनात-योग्य i18n वेरिएंट
./gradlew pagefind                                # full-text खोज सूचकांक
./gradlew serve                                   # स्थानीय स्टैटिक सर्वर (पोर्ट 8820, -PservePort)
./gradlew publishSite                             # bake (+ वेरिएंट, pagefind) + deploy gh-pages
./gradlew publishSiteAll                          # सभी कॉन्फ़िगर किए गए लक्ष्य (Pages + Netlify)
```

पूरा कार्य कैटलॉग (i18n अनुवाद, वेरिएंट रखरखाव और पुनःखोलना, audits, छवियाँ, Netlify, DNS)
और सभी `-P` properties [प्लगइन गाइड](../bakery-plugin/README.md) में प्रलेखित हैं।

## पूर्वापेक्षाएँ

- **Java** 25 (toolchain)
- **Gradle** 9.9.4+ (हर उपभोक्ता में wrapper शामिल)
- **Node.js** 26 (Pagefind, Playwright, Gradle Node plugin `7.1.0` के माध्यम से)
- **Ollama** अनुवाद और लेखन कार्यों के लिए — रोटेशन `11437–11465`; `11435–11436`
  निषिद्ध; `11434` आरक्षित (केवल स्पष्ट dogfooding)। अनुमत मॉडल:
  `gpt-oss:120b-cloud`, `gemma4:31b-cloud`, `deepseek-v4.1-flash:cloud`। CI समर्पित
  पोर्ट `11466–11467` और `qwen3:0.6b` का उपयोग करता है।

## समस्या निवारण

| लक्षण | समाधान |
|-------|--------|
| `configPath is not set` | `bakery { configPath = "site.yml" }`, `gradle.properties` में `bakery.config.path`, या `-Pbakery.config.path=...` सेट करें |
| `Failed to parse configuration file` | YAML ठीक करें; प्लगइन scaffold-only में लौटता है |
| `Unknown site structure '<mode>'` | `basic`, `blog`, `personal-brand`, `pos` या `software-lib` का उपयोग करें |
| `i18n.mode=baked requires a variants tree` | `{bake}/i18n/{lang}/` बनाएँ या `mode: auto` उपयोग करें |
| `missing toc-title label` | `-PvariantTocTitleLabels=<file.properties>` से साइट डेटा फ़ाइल दें |
| Netlify token गायब | `netlify.tokenEnv` द्वारा नामित environment variable export करें |
| `Java heap space` | `export GRADLE_OPTS="-Xmx2g"` |
| Playwright Chromium गायब | `./gradlew installPlaywright` |
| gh-pages push अस्वीकृत | JGit credentials और `site.yml` में `pushPage` जाँचें |

गवर्नेंस के लिए [`bakery-plugin/AGENT.adoc`](../bakery-plugin/AGENT.adoc) और टास्क रनर
गाइड तथा plugin internals के लिए [`bakery-plugin/README.md`](../bakery-plugin/README.md) देखें।

## लाइसेंस

Apache License 2.0 — देखें [`bakery-plugin/LICENCE`](../bakery-plugin/LICENCE)।

---

_CCCP Education पारिस्थितिकी का हिस्सा — `groupId: education.cccp`._
