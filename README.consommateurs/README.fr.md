<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — Exemple Consommateur

> Exemple consommateur clonable du plugin `bakery-gradle` — configuration du build script et de `site.yml` pour un générateur de site statique construit sur **JBake 2.7.0 + Thymeleaf**, avec structures de site data-free, i18n sur 22 langues, maintenance déterministe des variantes, rédaction assistée par LLM et publication multi-cibles.

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![Licence](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=Licence)](../bakery-plugin/LICENCE)

- **Version du plugin** : `0.0.85` · **Groupe** : `education.cccp` · **ID plugin** : `education.cccp.bakery`
- **Toolchain** : Java 25 · Kotlin 2.5.0 · Gradle 9.9.4
- **Publication** : Maven Central **et** Gradle Plugin Portal — même commit, tag `vX.Y.Z`

🌐 Langues : [English](../README.md) | [中文](README.zh.md) | [हिन्दी](README.hi.md) | [Español](README.es.md) | **Français** | [العربية](README.ar.md) | [বাংলা](README.bn.md) | [Português](README.pt.md) | [Русский](README.ru.md) | [اردو](README.ur.md)

---

## Ce qu'est ce dépôt

Ce dépôt est un **exemple consommateur prêt à cloner** : le build racine applique le
plugin publié exactement comme le ferait un projet externe et montre la configuration
`site.yml` attendue. Le plugin vit dans son propre **build indépendant** sous
[`bakery-plugin/`](../bakery-plugin/README.md) (son wrapper, son settings, son
catalogue de versions, ses sources, ses tests et sa CI). La racine ne builde jamais
le plugin : elle consomme une version publiée.

```
.
├── build.gradle.kts              # build consommateur — applique education.cccp.bakery
├── settings.gradle.kts           # rootProject.name = "bakery-gradle"
├── gradle/libs.versions.toml     # catalogue consommateur minimal (versions du plugin)
├── site.yml                      # valeurs d'instance et secrets (gitignoré — ne jamais commiter)
├── site/                         # contenu, templates et assets JBake (site de démo)
├── maquette/                     # maquette UI et assets client
└── bakery-plugin/                # build indépendant du plugin (voir son README pour le guide du runner de tâches)
```

`site.yml` est **gitignoré** et porte les valeurs d'instance (hôte, marque, dépôt,
jetons, providers). La structure versionnée appartient à `site.model.yml` (voir ci-dessous).

## Démarrage rapide

```bash
git clone <url-du-dépôt>
cd bakery-gradle

./gradlew tasks                       # le build consommateur résout le plugin publié
./gradlew bake                        # rend le site de démo avec JBake
./gradlew serve                       # sert le site baké en local (port 8820)
```

Pour exercer un build local du plugin au lieu de la version publiée :

```bash
cd bakery-plugin && ./gradlew publishToMavenLocal && cd ..
./gradlew tasks
```

## Consommer le plugin dans un build script

`settings.gradle.kts` résout le plugin depuis les dépôts standard
(`mavenLocal()` donne la priorité à un build publié localement) :

```kotlin
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        mavenLocal()
    }
}
```

`build.gradle.kts` applique le plugin et pointe vers la configuration YAML :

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

`configPath` peut aussi venir de `gradle.properties` (`bakery.config.path=site.yml`)
ou de la ligne de commande (`-Pbakery.config.path=site.yml`). Quand `configPath` est
absent, manquant ou invalide, le plugin bascule en **mode scaffold-only** :
`generateSite`, `generateSiteFromIntention` et `deployProfile` restent disponibles.
Tous les autres chemins de `site.yml` (`bake.srcPath`, `pushPage.from`,
`pushMaquette.from`, `pushProfile.from`) sont résolus relativement au dossier du
fichier de configuration.

## Configuration YAML — `site.yml`

Les sections de premier niveau sont optionnelles : un site n'active que ce qu'il
déclare. Les secrets vivent ici (le fichier est gitignoré) et sont masqués dans
les logs et les rapports.

### Bake et déploiement

```yaml
bake:
  srcPath: "site"          # racine source JBake (content, templates, assets)
  destDirPath: "bake"      # sortie bakée, relative au répertoire de build
  cname: ""                # CNAME écrit dans le payload Pages

pushPage:                  # déploiement GitHub Pages (git push, JGit)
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

pushMaquette:              # optionnel : pousse la maquette UI
  from: "maquette"
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "maquette"

pushProfile:               # optionnel : pousse les fichiers de profil (README.adoc, …)
  from: "."
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "profile"
profileFiles: ["README.adoc"]

pushCiMirror:              # optionnel : publie source du site + miroir CI vers un autre dépôt
  from: "."
  to: "ci-mirror-push"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "ci mirror"
```

### Langue et i18n

```yaml
language: "fr"             # langue de référence active
supportedLanguages: [fr, en, ar]   # restriction optionnelle (catalogue N0 : 22 langues)

i18n:
  mode: auto               # auto | baked | client | none
  sourceLanguage: "fr"
  languages: [fr, en, ar]  # vide = catalogue N0
  dictionaries: []         # mode client : chemins i18n*.js (détectés par convention)
```

- `baked` — un arbre de variantes par langue sous `{bake}/i18n/{lang}/`, baké
  avec son propre head, son bundle Pagefind et son sélecteur de langue.
- `client` — un seul arbre plus des dictionnaires JS permutés à l'exécution, avec
  couverture des clés et parité de publication.
- `none` — site monolingue.
- `auto` (défaut) — la disposition décide (variantes → `baked`, dictionnaires →
  `client`, ni l'un ni l'autre → `none`). Un mode explicite qui contredit l'arbre
  est une erreur de configuration (`verifyConfigurationMapping`).

### SEO, Netlify, DNS

```yaml
seo:                       # opt-in : injecte canonical, hreflang, OG, Twitter, JSON-LD
  siteName: "<nom du site>"
  brand: "<marque>"
  defaultOgImage: "/img/og-default.png"
  twitterHandle: "@handle"
  websiteUrl: "https://example.org/"
  inLanguage: "fr"
  person:
    name: "<auteur>"
    url: "https://example.org/about/"
    jobTitle: "<titre>"
    sameAs: ["https://github.com/<user>"]

netlify:                   # cible additive opt-in (API d'upload direct)
  siteId: "<site-id>"      # jamais un secret
  tokenEnv: NETLIFY_AUTH_TOKEN   # NOM de la variable d'environnement, jamais sa valeur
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

dns:                       # provisionnement OVH opt-in (dry-run par défaut)
  provider: "ovh"
  domain: "example.org"
  dryRun: true
  records:
    - { type: "A", name: "@", value: "185.199.108.153", ttl: 3600 }
    - { type: "CNAME", name: "www", value: "<org>.github.io.", ttl: 3600 }
  credentials: { applicationKey: "", applicationSecret: "", consumerKey: "" }
```

### Images d'articles, sécurité du formulaire, chrome du site

```yaml
images:                    # cartes d'articles IA / og:image opt-in (chaîne de providers)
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
  # les credentials des providers sont des NOMS de variables d'env
  # (cloudflareAccountIdEnv, cloudflareTokenEnv, huggingFaceTokenEnv,
  # geminiApiKeyEnv, qwenApiKeyEnv) — jamais de valeurs en clair

contact:                   # durcissement du formulaire de contact opt-in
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

Les sections historiques `firebase`, `googleForms`, `firebaseAuth`, `comments`,
`analytics`, `newsletter` et `ollama` restent supportées avec la même forme (voir
`SiteConfiguration.kt`). `ollama` porte l'endpoint/modèle LLM utilisé par les
tâches de traduction ; le DSL `bakery { ia { … } }` est le point d'entrée préféré.

## Structure de site data-free — `site.model.yml`

Un site peut versionner un **contrat de structure** à côté de son `site.yml`
gitignoré. Le modèle ne contient ni prose ni secret : les valeurs d'identité sont
des `{{placeholders}}` résolus depuis `site.yml` à l'exécution. Le parsing est
strict — une clé inconnue échoue explicitement.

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

Blocs optionnels :

- `subsite: { id, mount, parent }` — un sous-site monté sous un chemin (par exemple
  un site de documentation sous `/magic-stick/`) est une **instance** d'un mode
  existant, pas un nouveau mode.
- `appearance:` — déclare les passes d'apparence (légende de contact, portée
  Pagefind, câblage recherche, hreflang, sélecteur de langue, chrome d'en-tête,
  surfaces de chrome, SEO sitemap/robots). Libellés, slots, ancres et marqueurs
  sont des données du site.
- `deployment:` — politique d'audit de déploiement et baselines
  d'artefacts/diagrammes/couverture de langues consommées par `verifyDeployedSite`.
- `pos:` — uniquement pour `mode: pos` ; porte les données du point de vente
  (tarification commerce, formations, workflows, brand book, contrats
  Firebase/Firestore), validées fail-fast.

Tâches de structure (aucun `site.yml` requis) :

| Tâche | Rôle |
|-------|------|
| `generateSite -Pstructure=<mode>` | Scaffold déterministe depuis un mode (`basic`, `blog`, `personal-brand`, `pos`, `software-lib`) |
| `captureSiteStructure` | Dérive un `site.model.yml` depuis un site (chemins + `jbake.properties`, jamais les corps de contenu, jamais `site.yml`) |
| `verifySiteStructure` | Garde de contrat : répertoires, templates, contenu, disposition i18n, montage de sous-site, vie privée |
| `applySiteAppearance` | Applique les passes d'apparence déclarées dans `appearance:` |
| `captureBakedStructure` / `compareBakedSite` | Empreinte d'un arbre baké et échec sur dérive structurelle (rôles/slots, jamais la prose) |
| `verifyBakedVariants` / `verifyBakedDiagrams` | Vérifie les variantes bakées et les diagrammes rendus par rapport à l'arbre de référence |
| `verifyDeployedSite` / `reportDeployedSite` | Audite l'artefact déployé contre la politique `deployment:` et les baselines |

Propriétés utiles : `-PsiteStructureRoot=<dir>` (défaut `.`),
`-PsiteStructureModel=<file>`, `-PsiteStructureForbiddenTerms=<csv>`,
`-PbakedStructureGolden=<file>`, `-PdeployedSiteReportDir=<dir>`,
`-PdeployedSiteWriteBaseline=true`.

## Commandes du quotidien

```bash
./gradlew generateSite -Pstructure=pos            # scaffold déterministe
./gradlew verifySiteStructure -PsiteStructureRoot=.
./gradlew bake                                    # arbre de référence JBake
./gradlew bakeVariants                            # chaque variante i18n déployable
./gradlew pagefind                                # index de recherche plein texte
./gradlew serve                                   # serveur statique local (port 8820, -PservePort)
./gradlew publishSite                             # bake (+ variantes, pagefind) + deploy gh-pages
./gradlew publishSiteAll                          # toutes les cibles configurées (Pages + Netlify)
```

Le catalogue complet des tâches (traduction i18n, maintenance et réouverture des
variantes, audits, images, Netlify, DNS) et toutes les propriétés `-P` sont
documentés dans le [guide du plugin](../bakery-plugin/README.md).

## Prérequis

- **Java** 25 (toolchain)
- **Gradle** 9.9.4+ (wrapper fourni dans chaque consommateur)
- **Node.js** 26 (Pagefind, Playwright, via le plugin Gradle Node `7.1.0`)
- **Ollama** pour les tâches de traduction et de rédaction — rotation `11437–11465` ;
  `11435–11436` interdits ; `11434` réservé (dogfooding explicite uniquement).
  Modèles autorisés : `gpt-oss:120b-cloud`, `gemma4:31b-cloud`,
  `deepseek-v4.1-flash:cloud`. La CI utilise les ports dédiés `11466–11467` avec
  `qwen3:0.6b`.

## Dépannage

| Symptôme | Solution |
|----------|----------|
| `configPath is not set` | Définir `bakery { configPath = "site.yml" }`, `bakery.config.path` dans `gradle.properties`, ou `-Pbakery.config.path=...` |
| `Failed to parse configuration file` | Corriger le YAML ; le plugin bascule en scaffold-only |
| `Unknown site structure '<mode>'` | Utiliser `basic`, `blog`, `personal-brand`, `pos` ou `software-lib` |
| `i18n.mode=baked requires a variants tree` | Créer `{bake}/i18n/{lang}/` ou utiliser `mode: auto` |
| `missing toc-title label` | Fournir le fichier de données du site via `-PvariantTocTitleLabels=<file.properties>` |
| Jeton Netlify manquant | Exporter la variable d'environnement nommée par `netlify.tokenEnv` |
| `Java heap space` | `export GRADLE_OPTS="-Xmx2g"` |
| Chromium Playwright manquant | `./gradlew installPlaywright` |
| Push gh-pages refusé | Vérifier les credentials JGit et `pushPage` dans `site.yml` |

Voir [`bakery-plugin/AGENT.adoc`](../bakery-plugin/AGENT.adoc) pour la gouvernance et
[`bakery-plugin/README.md`](../bakery-plugin/README.md) pour le guide du runner de
tâches et les internes du plugin.

## Licence

Apache License 2.0 — voir [`bakery-plugin/LICENCE`](../bakery-plugin/LICENCE).

---

_Fait partie de l'écosystème CCCP Education — `groupId: education.cccp`._
