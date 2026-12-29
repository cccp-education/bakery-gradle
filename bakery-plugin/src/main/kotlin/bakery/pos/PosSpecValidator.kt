package bakery.pos

/**
 * GBL-024 — fail-closed validation of the POS site data.
 *
 * The POS mode is data-driven: an omitted section or an empty list silently
 * disables the guard that consumes it. This validator makes that class of bug
 * a hard failure at load time, before any guard can pass vacuously.
 */
public object PosSpecValidator {
    public fun validate(spec: PosSpec): List<PosSpecViolation> =
        buildList {
            if (spec.schemaVersion != PosSpec.SCHEMA_VERSION) {
                add(
                    PosSpecViolation(
                        "unsupported-schema",
                        "pos.schemaVersion",
                        "expected ${PosSpec.SCHEMA_VERSION}, got ${spec.schemaVersion}",
                    ),
                )
            }
            validateCommerce(spec.commerce)
            validateWorkflows(spec.workflows)
            validateBrand(spec.brand)
            validateFavicon(spec.favicon)
            if (spec.content.forbiddenPhrases.isEmpty()) {
                missing("pos.content.forbiddenPhrases", "must declare the forbidden positioning phrases")
            }
            if (spec.editorial.referenceLanguages.isEmpty()) {
                missing("pos.editorial.referenceLanguages", "must declare the reference languages")
            }
            if (spec.editorial.sections.isEmpty()) {
                missing("pos.editorial.sections", "must declare the editorial sections")
            }
            validateFixedHeader(spec.design.fixedHeader)
            validateBrandScroll(spec.design.brandScroll)
            validateResponsive(spec.design.responsive)
            validateJbake(spec.design.jbake)
            validateMaquetteDesign(spec.design.maquette)
            validateFirebase(spec.firebase)
            validateFirestore(spec.firestore)
            validatePhone(spec.phone)
            validateContact(spec.contact)
            validateMaquetteParity(spec.maquette)
        }.sortedWith(compareBy({ it.path }, { it.code }))

    private fun MutableList<PosSpecViolation>.missing(
        path: String,
        message: String,
    ) = add(PosSpecViolation("missing", path, message))

    private fun MutableList<PosSpecViolation>.text(
        path: String,
        value: String,
    ) {
        if (value.isBlank()) missing(path, "must be non-blank")
    }

    private fun MutableList<PosSpecViolation>.list(
        path: String,
        value: Collection<*>,
    ) {
        if (value.isEmpty()) missing(path, "must be non-empty")
    }

    private fun MutableList<PosSpecViolation>.positive(
        path: String,
        value: Int,
    ) {
        if (value <= 0) missing(path, "must be > 0")
    }

    private fun MutableList<PosSpecViolation>.pattern(
        path: String,
        value: String,
    ) {
        regexViolation(path, value)?.let { add(it) }
    }

    /** Validates one regex field; public so tests can exercise the diagnostic directly. */
    public fun regexViolation(
        path: String,
        value: String,
    ): PosSpecViolation? {
        if (value.isBlank()) {
            return PosSpecViolation("missing", path, "must be a non-blank regex")
        }
        return try {
            Regex(value).let { }
            null
        } catch (e: IllegalArgumentException) {
            PosSpecViolation("invalid-regex", path, e.message ?: "invalid regex")
        }
    }

    private fun MutableList<PosSpecViolation>.validateCommerce(commerce: CommerceSpec) {
        positive("pos.commerce.pricePerModule", commerce.pricePerModule)
        positive("pos.commerce.modulesPerFormation", commerce.modulesPerFormation)
        list("pos.commerce.trainings", commerce.trainings)
        commerce.trainings.forEachIndexed { index, training ->
            text("pos.commerce.trainings[$index].id", training.id)
            text("pos.commerce.trainings[$index].name", training.name)
            text("pos.commerce.trainings[$index].modulePrefix", training.modulePrefix)
        }
    }

    private fun MutableList<PosSpecViolation>.validateWorkflows(workflows: WorkflowSpec) {
        text("pos.workflows.validate", workflows.validate)
        text("pos.workflows.deploy", workflows.deploy)
    }

    private fun MutableList<PosSpecViolation>.validateBrand(brand: BrandSpec) {
        text("pos.brand.brandBook", brand.brandBook)
        text("pos.brand.agentFile", brand.agentFile)
        text("pos.brand.derivationTool", brand.derivationTool)
        text("pos.brand.sourceAsset", brand.sourceAsset)
        text("pos.brand.stylesheet", brand.stylesheet)
        list("pos.brand.servedAssets", brand.servedAssets)
        list("pos.brand.docAnchors", brand.docAnchors)
        if (brand.palette.isEmpty()) missing("pos.brand.palette", "must declare the palette")
        list("pos.brand.toolPaletteValues", brand.toolPaletteValues)
        list("pos.brand.geometryInvariants", brand.geometryInvariants)
        list("pos.brand.geometryTokens", brand.geometryTokens)
        list("pos.brand.identityGuards", brand.identityGuards)
    }

    private fun MutableList<PosSpecViolation>.validateFavicon(favicon: FaviconSpec) {
        list("pos.favicon.headFragments", favicon.headFragments)
        list("pos.favicon.bakedHeadFragments", favicon.bakedHeadFragments)
        list("pos.favicon.sourceAssets", favicon.sourceAssets)
        list("pos.favicon.publishedAssets", favicon.publishedAssets)
        list("pos.favicon.bakedAssets", favicon.bakedAssets)
        text("pos.favicon.svgIconLink", favicon.svgIconLink)
        text("pos.favicon.marineSource", favicon.marineSource)
        text("pos.favicon.rawSourceDir", favicon.rawSourceDir)
        text("pos.favicon.bakedRawSourceDir", favicon.bakedRawSourceDir)
        list("pos.favicon.imageExtensions", favicon.imageExtensions)
        list("pos.favicon.prototypePages", favicon.prototypePages)
    }

    private fun MutableList<PosSpecViolation>.validateFixedHeader(fixedHeader: FixedHeaderSpec) {
        pattern("pos.design.fixedHeader.stickyPattern", fixedHeader.stickyPattern)
        pattern("pos.design.fixedHeader.fixedPattern", fixedHeader.fixedPattern)
        pattern("pos.design.fixedHeader.bodyOffsetPattern", fixedHeader.bodyOffsetPattern)
        text("pos.design.fixedHeader.headerMount", fixedHeader.headerMount)
    }

    private fun MutableList<PosSpecViolation>.validateBrandScroll(brandScroll: BrandScrollSpec) {
        text("pos.design.brandScroll.navTitleSwapper", brandScroll.navTitleSwapper)
        text("pos.design.brandScroll.brandVisibilityManager", brandScroll.brandVisibilityManager)
        text("pos.design.brandScroll.brandTextSelector", brandScroll.brandTextSelector)
        text("pos.design.brandScroll.brandMarkImage", brandScroll.brandMarkImage)
        pattern("pos.design.brandScroll.brandTextPastillePattern", brandScroll.brandTextPastillePattern)
        text("pos.design.brandScroll.brandMarkStyleToken", brandScroll.brandMarkStyleToken)
        text("pos.design.brandScroll.brandLogoFile", brandScroll.brandLogoFile)
        text("pos.design.brandScroll.appleTouchLink", brandScroll.appleTouchLink)
        text("pos.design.brandScroll.ogImageMeta", brandScroll.ogImageMeta)
        text("pos.design.brandScroll.brandHeroMarker", brandScroll.brandHeroMarker)
        text("pos.design.brandScroll.rtlBrandRule", brandScroll.rtlBrandRule)
        list("pos.design.brandScroll.heroHomeFiles", brandScroll.heroHomeFiles)
        text("pos.design.brandScroll.hideScope", brandScroll.hideScope)
        pattern("pos.design.brandScroll.scopedHiddenPattern", brandScroll.scopedHiddenPattern)
        pattern("pos.design.brandScroll.globalHiddenPattern", brandScroll.globalHiddenPattern)
    }

    private fun MutableList<PosSpecViolation>.validateResponsive(responsive: ResponsiveSpec) {
        list("pos.design.responsive.requiredSelectors", responsive.requiredSelectors)
        list("pos.design.responsive.disclosureSelectors", responsive.disclosureSelectors)
        list("pos.design.responsive.breakpointTokens", responsive.breakpointTokens)
        list("pos.design.responsive.allowedBreakpoints", responsive.allowedBreakpoints)
        positive("pos.design.responsive.gridTrackBudgetPx", responsive.gridTrackBudgetPx)
        pattern("pos.design.responsive.maxWidthBreakpointPattern", responsive.maxWidthBreakpointPattern)
        pattern("pos.design.responsive.fixedGridTrackPattern", responsive.fixedGridTrackPattern)
        pattern("pos.design.responsive.orphanStatsCellPattern", responsive.orphanStatsCellPattern)
        list("pos.design.responsive.contentPanels", responsive.contentPanels)
        pattern("pos.design.responsive.audiencePillZigzagPattern", responsive.audiencePillZigzagPattern)
        pattern("pos.design.responsive.rowStepPattern", responsive.rowStepPattern)
        pattern("pos.design.responsive.bareOneFrStepsPattern", responsive.bareOneFrStepsPattern)
        pattern("pos.design.responsive.clippedHeaderPattern", responsive.clippedHeaderPattern)
        pattern("pos.design.responsive.langMenuLeftPattern", responsive.langMenuLeftPattern)
        list("pos.design.responsive.mobileReductions", responsive.mobileReductions)
        responsive.mobileReductions.forEachIndexed { index, reduction ->
            text("pos.design.responsive.mobileReductions[$index].detail", reduction.detail)
            pattern("pos.design.responsive.mobileReductions[$index].pattern", reduction.pattern)
        }
        list("pos.design.responsive.requiredHeaderMarkers", responsive.requiredHeaderMarkers)
        pattern("pos.design.responsive.hiddenMainNavPattern", responsive.hiddenMainNavPattern)
    }

    private fun MutableList<PosSpecViolation>.validateJbake(jbake: JbakeDesignSystemSpec) {
        list("pos.design.jbake.designTokens", jbake.designTokens)
        list("pos.design.jbake.compatSelectors", jbake.compatSelectors)
        if (jbake.pageSelectors.isEmpty()) missing("pos.design.jbake.pageSelectors", "must be non-empty")
        if (jbake.pageMarkers.isEmpty()) missing("pos.design.jbake.pageMarkers", "must be non-empty")
        list("pos.design.jbake.orphanBootstrapClasses", jbake.orphanBootstrapClasses)
        text("pos.design.jbake.viewportMeta", jbake.viewportMeta)
        list("pos.design.jbake.disclosureMounts", jbake.disclosureMounts)
        list("pos.design.jbake.allowedBreakpoints", jbake.allowedBreakpoints)
        list("pos.design.jbake.sharedFragments", jbake.sharedFragments)
        list("pos.design.jbake.nonHtmlTemplates", jbake.nonHtmlTemplates)
    }

    private fun MutableList<PosSpecViolation>.validateMaquetteDesign(maquette: MaquetteDesignSystemSpec) {
        list("pos.design.maquette.designTokens", maquette.designTokens)
        if (maquette.pageSelectors.isEmpty()) missing("pos.design.maquette.pageSelectors", "must be non-empty")
        if (maquette.pageMarkers.isEmpty()) missing("pos.design.maquette.pageMarkers", "must be non-empty")
        text("pos.design.maquette.viewportMeta", maquette.viewportMeta)
        text("pos.design.maquette.headerModule", maquette.headerModule)
        text("pos.design.maquette.iconButtonSelector", maquette.iconButtonSelector)
        text("pos.design.maquette.iconButtonResetToken", maquette.iconButtonResetToken)
        text("pos.design.maquette.iconButtonIconSelector", maquette.iconButtonIconSelector)
    }

    private fun MutableList<PosSpecViolation>.validateFirebase(firebase: FirebaseSpec) {
        text("pos.firebase.localConfigFile", firebase.localConfigFile)
        text("pos.firebase.configModule", firebase.configModule)
        text("pos.firebase.bootstrapModule", firebase.bootstrapModule)
        text("pos.firebase.footerTemplate", firebase.footerTemplate)
        text("pos.firebase.footerLocalFragment", firebase.footerLocalFragment)
        text("pos.firebase.footerConfigFragment", firebase.footerConfigFragment)
        text("pos.firebase.footerBootstrapFragment", firebase.footerBootstrapFragment)
        text("pos.firebase.exampleFile", firebase.exampleFile)
        text("pos.firebase.exampleSurface", firebase.exampleSurface)
        list("pos.firebase.secretPatterns", firebase.secretPatterns)
    }

    private fun MutableList<PosSpecViolation>.validateFirestore(firestore: FirestoreSpec) {
        text("pos.firestore.firebaseJson", firestore.firebaseJson)
        text("pos.firestore.rulesFile", firestore.rulesFile)
        text("pos.firestore.indexesFile", firestore.indexesFile)
        text("pos.firestore.orders", firestore.orders)
        text("pos.firestore.contactMessages", firestore.contactMessages)
        list("pos.firestore.knownCollections", firestore.knownCollections)
        list("pos.firestore.clientModules", firestore.clientModules)
        list("pos.firestore.compositeFields", firestore.compositeFields)
        list("pos.firestore.contactSearchFields", firestore.contactSearchFields)
        list("pos.firestore.secretPatterns", firestore.secretPatterns)
        text("pos.firestore.rootMatch", firestore.rootMatch)
    }

    private fun MutableList<PosSpecViolation>.validatePhone(phone: PhoneSpec) {
        text("pos.phone.version", phone.version)
        text("pos.phone.headerStylesheet", phone.headerStylesheet)
        text("pos.phone.footerLibrary", phone.footerLibrary)
        text("pos.phone.footerModule", phone.footerModule)
        text("pos.phone.footerFormatModule", phone.footerFormatModule)
        text("pos.phone.moduleInit", phone.moduleInit)
        text("pos.phone.formatMarker", phone.formatMarker)
    }

    private fun MutableList<PosSpecViolation>.validateContact(contact: ContactSpec) {
        list("pos.contact.pages", contact.pages)
        text("pos.contact.contactFormId", contact.contactFormId)
        text("pos.contact.turnstileMount", contact.turnstileMount)
        text("pos.contact.tokenField", contact.tokenField)
        text("pos.contact.footerTemplate", contact.footerTemplate)
        list("pos.contact.turnstileWiring", contact.turnstileWiring)
        list("pos.contact.turnstileModules", contact.turnstileModules)
        list("pos.contact.leakGuardedFiles", contact.leakGuardedFiles)
        text("pos.contact.successMessageId", contact.successMessageId)
        text("pos.contact.successMessageName", contact.successMessageName)
        text("pos.contact.turnstileMountName", contact.turnstileMountName)
        text("pos.contact.tokenFieldName", contact.tokenFieldName)
        pattern("pos.contact.toastShowPattern", contact.toastShowPattern)
        pattern("pos.contact.siteKeyPattern", contact.siteKeyPattern)
    }

    private fun MutableList<PosSpecViolation>.validateMaquetteParity(maquette: MaquetteParitySpec) {
        text("pos.maquette.mainContent", maquette.mainContent)
        text("pos.maquette.skipLink", maquette.skipLink)
        text("pos.maquette.contactForm", maquette.contactForm)
        text("pos.maquette.phoneField", maquette.phoneField)
        text("pos.maquette.skipLinkSelector", maquette.skipLinkSelector)
        list("pos.maquette.firebaseWiring", maquette.firebaseWiring)
        list("pos.maquette.turnstileWiring", maquette.turnstileWiring)
        list("pos.maquette.secretPatterns", maquette.secretPatterns)
        pattern("pos.maquette.i18nAttributePattern", maquette.i18nAttributePattern)
        pattern("pos.maquette.pageLinkPattern", maquette.pageLinkPattern)
        list("pos.maquette.navigationModules", maquette.navigationModules)
        list("pos.maquette.sharedModules", maquette.sharedModules)
        list("pos.maquette.requiredModules", maquette.requiredModules)
        list("pos.maquette.imageExtensions", maquette.imageExtensions)
        text("pos.maquette.rawSourceDir", maquette.rawSourceDir)
        if (maquette.mirroredPages.isEmpty()) missing("pos.maquette.mirroredPages", "must be non-empty")
    }
}

/** One fail-closed finding of the POS data contract. */
public data class PosSpecViolation(
    val code: String,
    val path: String,
    val message: String,
)
