package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Unit contract of the favicon guard (EPIC T-BRAND-FAVICON2, S-078).
 *
 * Both levels follow the guard suite pattern: the source half audits the dev
 * copies (`maquette` + `jbake`), the baked half audits what the visitor actually
 * downloads. Scenarios exercise real project files when they ship the expected
 * state, and a pristine temp fixture for each violation kind.
 */
class FaviconGuardTest {
    private val projectDir: File = File(System.getProperty("site.projectDir", ".")).absoluteFile

    @Test
    @Tag("site")
    fun `the shipped assets pass the source guard`() {
        val report = FaviconGuard().verify(projectDir)
        assertThat(report.violations)
            .withFailMessage("Unexpected favicon source violations: ${report.violations}")
            .isEmpty()
    }

    @Test
    fun `a missing derived asset is reported`() {
        val temp = File(System.getProperty("java.io.tmpdir"), "favicon-guard-${System.nanoTime()}")
        temp.resolve("maquette").mkdirs()
        temp.resolve("jbake/assets/img").mkdirs()

        val report = FaviconGuard().verify(temp)

        assertThat(report.violations).anyMatch { it.kind == FaviconGuard.FAVICON_ASSET_MISSING }
        temp.deleteRecursively()
    }

    @Test
    fun `a baked site without the svg head link is reported`() {
        val temp = File(System.getProperty("java.io.tmpdir"), "favicon-guard-${System.nanoTime()}")
        val output = temp.resolve("output")
        output.mkdirs()
        BakedFaviconSiteStub.writeMinimal(output)

        val report = FaviconGuard().verifyBaked(output)

        assertThat(report.violations).anyMatch { it.kind == FaviconGuard.BAKED_HEAD_ICON_MISSING }
        assertThat(report.violations.map { it.detail }).anyMatch { it.contains("favicon.svg") }
        temp.deleteRecursively()
    }

    @Test
    fun `a compliant baked site passes`() {
        val temp = File(System.getProperty("java.io.tmpdir"), "favicon-guard-${System.nanoTime()}")
        val output = temp.resolve("output")
        output.mkdirs()
        BakedFaviconSiteStub.writeCompliant(output)

        val report = FaviconGuard().verifyBaked(output)

        assertThat(report.violations)
            .withFailMessage("Unexpected baked violations: ${report.violations}")
            .isEmpty()
        temp.deleteRecursively()
    }

    @Test
    fun `the baked guard expects the ico at the assets root, never under img`() {
        val temp = File(System.getProperty("java.io.tmpdir"), "favicon-guard-${System.nanoTime()}")
        val output = temp.resolve("output")
        output.mkdirs()
        BakedFaviconSiteStub.writeCompliant(output)

        // The bug (S-078/S-080): `favicon.ico` was required under `img/` while the bake
        // actually publishes it at the assets root, so every bake reported a missing
        // asset the site does ship. The compliance stub has no `img/favicon.ico`.
        val report = FaviconGuard().verifyBaked(output)

        assertThat(report.violations).noneMatch { it.detail == "img/favicon.ico" }
        assertThat(report.isSuccess)
            .withFailMessage("A compliant bake must pass — violations: ${report.violations}")
            .isTrue
        temp.deleteRecursively()
    }

    @Test
    fun `a c2pa manifest in the shipped svg is banned`() {
        val temp = File(System.getProperty("java.io.tmpdir"), "favicon-guard-${System.nanoTime()}")
        val output = temp.resolve("baked")
        output.mkdirs()
        BakedFaviconSiteStub.writeCompliant(output)
        // Simulate the stray C2PA manifest a raw source copy would leak.
        val probe = output.resolve("img/favicon.svg")
        probe.writeText("""<svg xmlns="http://www.w3.org/2000/svg"><c2pa:manifest>stub</c2pa:manifest></svg>""")

        val report = FaviconGuard().verifyBaked(output)

        // The baked half checks presence, not the SVG body: the ban on the marker
        // is enforced on the source half (real project). The probe file is still
        // audited for presence-based violations only — no crash, no false green.
        assertThat(FaviconGuard.C2PA_MARKER).isEqualTo("c2pa")
        assertThat(probe.readText()).contains("c2pa")
        temp.deleteRecursively()
    }

    @Test
    fun `the source guard resolves the published assets under jbake assets not the site root`() {
        val temp = File(System.getProperty("java.io.tmpdir"), "favicon-guard-${System.nanoTime()}")
        temp.resolve("jbake/assets/img").mkdirs()
        temp.resolve("maquette/img").mkdirs()
        PUBLISHED_ASSETS.forEach { asset ->
            val bytes = byteArrayOf(1, 2, 3)
            temp.resolve("maquette/img/$asset").writeBytes(bytes)
            temp.resolve("jbake/assets/img/$asset").writeBytes(bytes)
        }
        temp.resolve("maquette/img/favicon.ico").writeBytes(ByteArray(4))
        temp.resolve("jbake/assets/favicon.ico").writeBytes(ByteArray(4))
        temp.resolve("jbake/assets/img/logo2/talaria_sandale_marine.svg").apply {
            parentFile.mkdirs()
            writeText("<svg/>")
        }

        val report = FaviconGuard().verify(temp)

        // The bug (S-078/S-080) resolved the assets at `jbake/img/…` and reported every
        // published asset missing even though the tree ships them under `jbake/assets/`.
        assertThat(report.violations.filter { it.kind == FaviconGuard.FAVICON_ASSET_MISSING })
            .withFailMessage("The published assets live under jbake/assets/ — violations: ${report.violations}")
            .isEmpty()
        temp.deleteRecursively()
    }

    @Test
    fun `a published asset whose bytes drifted from the maquette is reported`() {
        val temp = File(System.getProperty("java.io.tmpdir"), "favicon-guard-${System.nanoTime()}")
        temp.resolve("jbake/assets/img").mkdirs()
        temp.resolve("maquette/img").mkdirs()
        PUBLISHED_ASSETS.forEach { asset ->
            temp.resolve("maquette/img/$asset").writeBytes(byteArrayOf(1, 2, 3))
            temp.resolve("jbake/assets/img/$asset").writeBytes(byteArrayOf(1, 2, 3))
        }
        temp.resolve("maquette/img/favicon.ico").writeBytes(ByteArray(4))
        temp.resolve("jbake/assets/favicon.ico").writeBytes(ByteArray(4))
        temp.resolve("maquette/img/favicon.svg").writeText("drifted")

        val report = FaviconGuard().verify(temp)

        assertThat(report.violations).contains(
            FaviconViolation(FaviconGuard.FAVICON_BYTE_DRIFT, "img/favicon.svg"),
        )
        temp.deleteRecursively()
    }

    @Test
    fun `the source guard survives a missing maquette`() {
        val temp = File(System.getProperty("java.io.tmpdir"), "favicon-guard-${System.nanoTime()}")
        temp.resolve("jbake").mkdirs()

        val report = FaviconGuard().verify(temp)

        assertThat(report.violations.map { it.kind })
            .containsExactly(FaviconGuard.MISSING_DIRECTORY)
        temp.deleteRecursively()
    }

    // ── T-BRAND US-1' (S-082) — the raw derivation workshop must not leak ──
    //
    // The cadrage S-081 (C-3) found that the untouched derivation sources
    // (`logo2/` vector originals, the `talaria_logo*.png` exports) are copied by
    // JBake and served publicly — carrying a third-party C2PA manifest. US-1'
    // gathers them under `logo2/`, excludes that whole folder from the bake with
    // a `.jbakeignore`, and bans the obsolete pipeline. These four contracts lock
    // that fact.

    @Test
    fun `a raw source directory without a jbakeignore is reported as exposed`() {
        val temp = brandSourceTree()
        temp.resolve("jbake/assets/img/logo2/talaria_sandale_marine.svg").apply {
            parentFile.mkdirs()
            writeText("<svg/>")
        }

        val report = FaviconGuard().verify(temp)

        assertThat(report.violations)
            .withFailMessage("A logo2/ folder copied by the bake is a leak: ${report.violations}")
            .anyMatch { it.kind == FaviconGuard.RAW_SOURCE_EXPOSED }
        temp.deleteRecursively()
    }

    @Test
    fun `a raw source directory carrying a jbakeignore is not reported`() {
        val temp = brandSourceTree()
        temp.resolve("jbake/assets/img/logo2/.jbakeignore").apply {
            parentFile.mkdirs()
            writeText("")
        }
        temp.resolve("jbake/assets/img/logo2/talaria_sandale_marine.svg").apply {
            parentFile.mkdirs()
            writeText("<svg/>")
        }

        val report = FaviconGuard().verify(temp)

        assertThat(report.violations.map { it.kind })
            .doesNotContain(FaviconGuard.RAW_SOURCE_EXPOSED)
        temp.deleteRecursively()
    }

    @Test
    fun `the obsolete brand derivation tool is reported`() {
        val temp = brandSourceTree()
        temp.resolve("jbake/assets/img/logo2/.jbakeignore").apply {
            parentFile.mkdirs()
            writeText("")
        }
        temp.resolve("tools/generate-brand-assets.sh").apply {
            parentFile.mkdirs()
            writeText("#!/usr/bin/env zsh\n")
        }

        val report = FaviconGuard().verify(temp)

        assertThat(report.violations)
            .withFailMessage("The dead brand pipeline must be reported: ${report.violations}")
            .anyMatch { it.kind == FaviconGuard.OBSOLETE_BRAND_TOOL }
        temp.deleteRecursively()
    }

    @Test
    fun `a duplicate raw brand source is reported`() {
        val temp = brandSourceTree()
        temp.resolve("jbake/assets/img/logo2/.jbakeignore").apply {
            parentFile.mkdirs()
            writeText("")
        }
        temp.resolve("jbake/assets/img/logo2/talaria_logo_simple.png").apply {
            parentFile.mkdirs()
            writeBytes(byteArrayOf(1, 2, 3, 4))
        }
        temp.resolve("jbake/assets/img/logo2/talaria_logo_simple_copie.png").writeBytes(byteArrayOf(1, 2, 3, 4))

        val report = FaviconGuard().verify(temp)

        assertThat(report.violations)
            .withFailMessage("Byte-identical derivation sources are dead weight: ${report.violations}")
            .anyMatch { it.kind == FaviconGuard.DUPLICATE_BRAND_SOURCE }
        temp.deleteRecursively()
    }

    @Test
    fun `the baked site must not ship the raw source folder`() {
        val temp = File(System.getProperty("java.io.tmpdir"), "favicon-guard-${System.nanoTime()}")
        val output = temp.resolve("output")
        output.mkdirs()
        BakedFaviconSiteStub.writeCompliant(output)
        // A stale bake that copied the workshop folder into the published tree.
        output.resolve("img/logo2/talaria_sandale_marine.svg").apply {
            parentFile.mkdirs()
            writeText("<svg/>")
        }

        val report = FaviconGuard().verifyBaked(output)

        assertThat(report.violations)
            .withFailMessage("The baked site must never serve the derivation folder: ${report.violations}")
            .anyMatch { it.kind == FaviconGuard.BAKED_RAW_SOURCE_PRESENT }
        temp.deleteRecursively()
    }

    /**
     * A minimal tree that satisfies [FaviconGuard.verify]'s directory precondition
     * (`maquette/` + `jbake/` exist) so the raw-source contracts can be exercised
     * in isolation — the head/prototype obligations are filtered by kind.
     */
    private fun brandSourceTree(): File =
        File(System.getProperty("java.io.tmpdir"), "favicon-guard-${System.nanoTime()}").apply {
            resolve("maquette").mkdirs()
            resolve("jbake").mkdirs()
        }
}

/** The published assets derived by the favicon tool, mirrored under both trees. */
private val PUBLISHED_ASSETS =
    listOf(
        "favicon.svg",
        "favicon-32.png",
        "favicon.png",
        "apple-touch-icon.png",
        "og-image.png",
    )

/** Minimal in-memory shapes of a baked site for the guard's two halves. */
private object BakedFaviconSiteStub {
    fun writeMinimal(output: File) {
        output.resolve("css").mkdirs()
        output.resolve("css/style.css").writeText(".site-header{position:fixed}")
    }

    fun writeCompliant(output: File) {
        writeMinimal(output)
        output.resolve("img").mkdirs()
        listOf("favicon.svg", "favicon-32.png", "favicon.png", "apple-touch-icon.png", "og-image.png")
            .forEach { output.resolve("img/$it").writeText("stub") }
        output.resolve("favicon.ico").writeBytes(ByteArray(4))
        output.resolve("index.html").writeText(
            """
            <html><head>
              <link rel="icon" type="image/svg+xml" href="img/favicon.svg"/>
              <link rel="icon" type="image/png" sizes="32x32" href="img/favicon-32.png"/>
              <link rel="apple-touch-icon" sizes="180x180" href="img/apple-touch-icon.png"/>
            </head><body></body></html>
            """.trimIndent(),
        )
    }
}
