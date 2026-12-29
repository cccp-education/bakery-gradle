package bakery.pos.deploy

import bakery.pos.PosSpec
import bakery.pos.loadPosSpec
import java.io.File

public data class MaquetteParityViolation(
    val kind: String,
    val detail: String,
)

public data class MaquetteParityReport(
    val violations: List<MaquetteParityViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the `maquette/` prototype against drifting behind the JBake site.
 *
 * `maquette/` is the visual reference the site was migrated from (EPIC T-UI2-BAKE,
 * S-022). Once the migration was complete nothing kept it in sync, so it silently
 * fell behind the hardening sessions: the contact form (T-CONTACT), the dial-code
 * selector and E.164 normalisation (T-PHONE-INTL/E164), the editorial sections
 * (T-2), the WCAG baseline (T-5a) and the Firebase bootstrap (T-PAYMENT) all landed
 * in `jbake/` only.
 *
 * This guard makes the drift a build failure instead of a latent surprise:
 *
 *   - every module shared between the two trees must be byte-identical;
 *   - the migrated plumbing modules must exist under `maquette/js/`;
 *   - every page must carry the `#main-content` landmark and a skip link
 *     (mirroring the WCAG baseline baked into the templates);
 *   - every page must expose the i18n keys its JBake template exposes;
 *   - the support page must carry the contact form and its plumbing;
 *   - a page with a phone input must load the dial-code plumbing;
 *   - every page linked by the shared navigation exists in the prototype.
 *
 * The comparison is one-way (maquette ⊇ jbake): the prototype may be a superset,
 * never a subset, of the shipped site.
 *
 * Scope decision (US-3): the editorial JBake pages (`about`, `contact`, `blog`,
 * `archive`) have no maquette counterpart and are deliberately out of scope. They
 * are not reachable from the shared navigation, so the reachable-page rule never
 * sees them — but a page that *is* linked by `header.js`/`nav.js` must exist.
 */
public class MaquetteParityGuard(
    private val spec: PosSpec = loadPosSpec(File(System.getProperty("site.projectDir", "."))),
) {
    private val parity = spec.maquette
    private val navigationModules = parity.navigationModules
    private val pageLinkPattern = Regex(parity.pageLinkPattern)
    private val i18nAttributePattern = Regex(parity.i18nAttributePattern)
    private val imageExtensions = parity.imageExtensions.map { it.lowercase() }.toSet()

    public fun verify(projectDir: File): MaquetteParityReport {
        val maquette = projectDir.resolve("maquette")
        if (!maquette.exists() || !maquette.isDirectory) {
            return MaquetteParityReport(
                listOf(MaquetteParityViolation(MISSING_DIRECTORY, MISSING_DIRECTORY)),
            )
        }

        val violations =
            buildList {
                addAll(moduleViolations(projectDir, maquette))
                addAll(inventoryViolations(projectDir, maquette))
                addAll(imageInventoryViolations(projectDir, maquette))
                addAll(pageViolations(projectDir, maquette))
                addAll(reachablePageViolations(maquette))
                addAll(stylesheetViolations(maquette))
                addAll(leakedSecretViolations(maquette))
            }
        return MaquetteParityReport(violations)
    }

    /**
     * `maquette/` is the development source of the site's JavaScript: every module
     * that lands in `jbake/assets/js/` must be ported here and kept byte-identical.
     * The shared/required lists above only cover the modules that existed when the
     * guard was written — a *new* module (Firebase bootstrap, S-036) silently
     * escaped parity because nothing was watching for additions. This inventory
     * rule closes that blind spot, for existence **and** for drift: the maquette
     * can never lag behind by omission again.
     */
    private fun inventoryViolations(
        projectDir: File,
        maquette: File,
    ): List<MaquetteParityViolation> {
        val assets = projectDir.resolve("jbake/assets/js")
        if (!assets.exists() || !assets.isDirectory) {
            return emptyList()
        }
        val known = (parity.sharedModules + parity.requiredModules).toSet()
        return assets
            .listFiles()
            .orEmpty()
            .filter { it.isFile && it.name.endsWith(".js") }
            .map { it.name }
            .filterNot { it in known }
            .sorted()
            .mapNotNull { module ->
                val prototype = maquette.resolve("js/$module")
                val asset = assets.resolve(module)
                when {
                    !prototype.exists() -> MaquetteParityViolation(MISSING_MODULE, "js/$module")
                    prototype.readText() != asset.readText() ->
                        MaquetteParityViolation(DRIFTED_MODULE, "js/$module")
                    else -> null
                }
            }
    }

    /**
     * The JS inventory rule ([inventoryViolations]) closed the blind spot for
     * modules, but a *raster/vector* asset added to `jbake/assets/img/` still
     * escaped parity — the S-075 logo and S-078 favicons landed in the site only
     * before being mirrored by hand. This rule mirrors the module inventory for
     * the published images: every `*.png`/`*.svg` served from `jbake/assets/img/`
     * must exist byte-identically under `maquette/img/`.
     *
     * The raw brand *sources* (the untouched `talaria_logo*.png` exports and the
     * `logo2/` vector originals the derivation tools read) live only in the site
     * tree by design — they are not served assets and never get a maquette copy.
     * They are exempted by the `pos.maquette.rawImageSources` / `rawSourceDir`
     * site data so the rule keeps its one-way meaning (maquette mirrors the
     * published site, not its working files).
     */
    private fun imageInventoryViolations(
        projectDir: File,
        maquette: File,
    ): List<MaquetteParityViolation> {
        val img = projectDir.resolve("jbake/assets/img")
        if (!img.exists() || !img.isDirectory) {
            return emptyList()
        }
        return img
            .walkTopDown()
            .filter { it.isFile && it.extension.lowercase() in imageExtensions }
            .map { file ->
                val relative =
                    img
                        .toPath()
                        .relativize(file.toPath())
                        .toString()
                        .replace('\\', '/')
                relative to file
            }.filterNot { (relative, _) -> isRawImageSource(relative) }
            .map { (relative, asset) ->
                val prototype = maquette.resolve("img/$relative")
                when {
                    !prototype.exists() -> MaquetteParityViolation(MISSING_IMAGE, "img/$relative")
                    !prototype.readBytes().contentEquals(asset.readBytes()) ->
                        MaquetteParityViolation(DRIFTED_IMAGE, "img/$relative")
                    else -> null
                }
            }.filterNotNull()
            .sortedWith(compareBy({ it.kind }, { it.detail }))
            .toList()
    }

    /** The raw derivation sources that live only in the site tree (never served directly). */
    private fun isRawImageSource(relative: String): Boolean = relative.startsWith(parity.rawSourceDir) || relative in parity.rawImageSources

    /** The maquette must never carry a committed Firebase project identity. */
    private fun leakedSecretViolations(maquette: File): List<MaquetteParityViolation> =
        maquette
            .walkTopDown()
            .filter { it.isFile }
            .flatMap { file ->
                val text =
                    try {
                        file.readText()
                    } catch (_: Exception) {
                        return@flatMap emptyList()
                    }
                val relative =
                    maquette
                        .toPath()
                        .relativize(file.toPath())
                        .toString()
                        .replace('\\', '/')
                parity.secretPatterns
                    .filter { text.contains(it) }
                    .map { MaquetteParityViolation(LEAKED_SECRET, "$relative → $it") }
            }.sortedWith(compareBy({ it.kind }, { it.detail }))
            .toList()

    private fun moduleViolations(
        projectDir: File,
        maquette: File,
    ): List<MaquetteParityViolation> =
        (parity.sharedModules + parity.requiredModules).flatMap { module ->
            val prototype = maquette.resolve("js/$module")
            val asset = projectDir.resolve("jbake/assets/js/$module")
            when {
                !prototype.exists() ->
                    listOf(MaquetteParityViolation(MISSING_MODULE, "js/$module"))
                asset.exists() && prototype.readText() != asset.readText() ->
                    listOf(MaquetteParityViolation(DRIFTED_MODULE, "js/$module"))
                else -> emptyList()
            }
        }

    private fun pageViolations(
        projectDir: File,
        maquette: File,
    ): List<MaquetteParityViolation> =
        parity.mirroredPages.entries
            .map { (maquetteFile, templateFile) -> MirroredPage(maquetteFile, templateFile) }
            .flatMap { page ->
                val prototype = maquette.resolve(page.maquetteFile)
                if (!prototype.exists()) {
                    return@flatMap listOf(MaquetteParityViolation(MISSING_PAGE, page.maquetteFile))
                }
                val html = prototype.readText()
                val template = projectDir.resolve(page.templateFile)
                buildList {
                    if (!html.contains(parity.mainContent)) {
                        add(MaquetteParityViolation(MISSING_LANDMARK, page.maquetteFile))
                    }
                    if (!html.contains(parity.skipLink)) {
                        add(MaquetteParityViolation(MISSING_SKIP_LINK, page.maquetteFile))
                    }
                    if (template.exists()) {
                        val templateKeys = i18nKeys(template.readText())
                        val pageKeys = i18nKeys(html)
                        templateKeys
                            .filterNot { it in pageKeys }
                            .sorted()
                            .forEach { key ->
                                add(MaquetteParityViolation(MISSING_I18N_KEY, "${page.maquetteFile} → $key"))
                            }
                    }
                    if (html.contains(parity.contactForm) && !html.contains("js/contact.js")) {
                        add(MaquetteParityViolation(MISSING_CONTACT_FORM, page.maquetteFile))
                    }
                    if (html.contains(parity.phoneField) &&
                        (!html.contains("js/phone-format.js") || !html.contains("js/phone-input.js"))
                    ) {
                        add(MaquetteParityViolation(MISSING_PHONE_PLUMBING, page.maquetteFile))
                    }
                    if (parity.firebaseWiring.any { !html.contains(it) }) {
                        add(MaquetteParityViolation(MISSING_FIREBASE_WIRING, page.maquetteFile))
                    }
                    if (html.contains(parity.contactForm) && parity.turnstileWiring.any { !html.contains(it) }) {
                        add(MaquetteParityViolation(MISSING_TURNSTILE_WIRING, page.maquetteFile))
                    }
                    if (template.exists() &&
                        markupSkeleton(html) != markupSkeleton(template.readText())
                    ) {
                        add(MaquetteParityViolation(DRIFTED_PAGE_MARKUP, page.maquetteFile))
                    }
                }
            }.let { violations ->
                val support = maquette.resolve("support.html")
                if (support.exists() && !support.readText().contains(parity.contactForm)) {
                    violations + MaquetteParityViolation(MISSING_CONTACT_FORM, "support.html")
                } else {
                    violations
                }
            }

    private fun stylesheetViolations(maquette: File): List<MaquetteParityViolation> {
        val stylesheet = maquette.resolve("css/style.css")
        if (!stylesheet.exists()) {
            return listOf(MaquetteParityViolation(MISSING_SKIP_LINK_STYLE, "css/style.css"))
        }
        return if (stylesheet.readText().contains(parity.skipLinkSelector)) {
            emptyList()
        } else {
            listOf(
                MaquetteParityViolation(
                    MISSING_SKIP_LINK_STYLE,
                    "css/style.css → ${parity.skipLinkSelector}",
                ),
            )
        }
    }

    /**
     * Every page linked by the shared navigation module must live in the prototype.
     *
     * Editorial JBake pages (`about`, `contact`, `blog`, `archive`) have no maquette
     * counterpart and are deliberately **out of scope** (US-3): they are not reachable
     * from the shared nav, so this rule never sees them. A page that *is* linked by
     * `header.js`/`nav.js` would break the prototype on click — that is a parity
     * violation.
     */
    private fun reachablePageViolations(maquette: File): List<MaquetteParityViolation> =
        navigationModules.flatMap { module ->
            val navigation = maquette.resolve("js/$module")
            if (!navigation.exists()) {
                emptyList()
            } else {
                pageLinkPattern
                    .findAll(navigation.readText())
                    .map { it.groupValues[1] }
                    .filter { !it.startsWith("http") }
                    .distinct()
                    .filterNot { maquette.resolve(it).exists() }
                    .sorted()
                    .map { MaquetteParityViolation(MISSING_REACHABLE_PAGE, it) }
                    .toList()
            }
        }

    private fun i18nKeys(html: String): List<String> =
        i18nAttributePattern
            .findAll(html)
            .map { it.groupValues[1] }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()

    /**
     * Canonical markup skeleton of a page, used to compare the prototype and its
     * JBake template.
     *
     * Both trees deliberately differ in the *plumbing* — the prototype inlines
     * `<head>`, the shared skip-link, the header/footer mounts and the script
     * tags, while the template replaces them with fragments and `th:` attributes.
     * Those are normalised away; what remains is the page proper: element
     * structure, class/id markers, i18n keys and visible text — the surface that
     * silently drifts when one side is edited alone (the S-045 catalogue drift:
     * the template moved to the v2 markup while the prototype kept the old one).
     */
    private fun markupSkeleton(html: String): String {
        var text = html
        listOf(
            DOCTYPE_PATTERN,
            SELF_CLOSING_HEAD_PATTERN,
            HEAD_BLOCK_PATTERN,
            COMMENT_PATTERN,
            SCRIPT_BLOCK_PATTERN,
            SKIP_LINK_PATTERN,
            MENU_MOUNT_PATTERN,
            FOOTER_MOUNT_PATTERN,
            HEADER_MOUNT_PATTERN,
            FOOTER_MOUNT_DIV_PATTERN,
            HTML_TAG_PATTERN,
            TH_ATTRIBUTE_PATTERN,
        ).forEach { pattern -> text = pattern.replace(text, " ") }
        text = WHITESPACE_PATTERN.replace(text, " ")
        text = text.replace("> <", "><").replace(" />", "/>")
        return text.trim()
    }

    private data class MirroredPage(
        val maquetteFile: String,
        val templateFile: String,
    )

    public companion object {
        public const val MISSING_DIRECTORY: String = "<maquette-directory-missing>"
        public const val MISSING_MODULE: String = "missing-module"
        public const val DRIFTED_MODULE: String = "drifted-module"
        public const val MISSING_IMAGE: String = "missing-image"
        public const val DRIFTED_IMAGE: String = "drifted-image"
        public const val MISSING_PAGE: String = "missing-page"
        public const val MISSING_LANDMARK: String = "missing-landmark"
        public const val MISSING_SKIP_LINK: String = "missing-skip-link"
        public const val MISSING_SKIP_LINK_STYLE: String = "missing-skip-link-style"
        public const val MISSING_I18N_KEY: String = "missing-i18n-key"
        public const val MISSING_CONTACT_FORM: String = "missing-contact-form"
        public const val MISSING_PHONE_PLUMBING: String = "missing-phone-plumbing"
        public const val MISSING_REACHABLE_PAGE: String = "missing-reachable-page"
        public const val MISSING_FIREBASE_WIRING: String = "missing-firebase-wiring"
        public const val MISSING_TURNSTILE_WIRING: String = "missing-turnstile-wiring"
        public const val DRIFTED_PAGE_MARKUP: String = "drifted-page-markup"
        public const val LEAKED_SECRET: String = "leaked-secret"

        /**
         * Normalisation patterns for [markupSkeleton] — everything that differs by
         * construction between the prototype and the JBake template.
         */
        private val DOCTYPE_PATTERN = Regex("""<!DOCTYPE[^>]*>""")
        private val SELF_CLOSING_HEAD_PATTERN = Regex("""<head\s+th:replace[^>]*/>""")
        private val HEAD_BLOCK_PATTERN = Regex("""<head>.*?</head>|<head/>""", RegexOption.DOT_MATCHES_ALL)
        private val COMMENT_PATTERN = Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL)
        private val SCRIPT_BLOCK_PATTERN = Regex("""<script\b.*?</script>""", RegexOption.DOT_MATCHES_ALL)
        private val SKIP_LINK_PATTERN = Regex("""<a class="skip-link"[^>]*>[^<]*</a>""")
        private val MENU_MOUNT_PATTERN = Regex("""<div th:replace="menu\.thyme::menu"\s*/>""")
        private val FOOTER_MOUNT_PATTERN = Regex("""<div th:replace="footer\.thyme::footer"\s*/>""")
        private val HEADER_MOUNT_PATTERN = Regex("""<div id="site-header"></div>""")
        private val FOOTER_MOUNT_DIV_PATTERN = Regex("""<div id="site-footer"></div>""")
        private val HTML_TAG_PATTERN = Regex("""</?html[^>]*>""")
        private val TH_ATTRIBUTE_PATTERN = Regex("""\bth:[a-zA-Z-]+="[^"]*"""")
        private val WHITESPACE_PATTERN = Regex("""\s+""")

        /** Default inventory the POS mode ships (site data mirrors it). */
        public val SHARED_MODULES: List<String> =
            listOf(
                "cart.js",
                "checkout.js",
                "data.js",
                "db.js",
                "details.js",
                "firebase-app.js",
                "firebase-config.js",
                "firebase-config.local.js",
                "firebase-order-store.js",
                "firebase-payment-gateway.js",
                "header.js",
                "i18n-content.js",
                "i18n-extra-langs.js",
                "i18n.js",
                "lang-switch.js",
                "nav.js",
                "suivi.js",
                "turnstile.js",
                "turnstile-config.local.js",
            )

        /** Modules migrated to the site only — the prototype must still ship them. */
        public val REQUIRED_MODULES: List<String> =
            listOf(
                "contact.js",
                "phone-format.js",
                "phone-input.js",
            )
    }
}
