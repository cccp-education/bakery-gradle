package bakery

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Publication guard for issue #5 (rollout): `bakery-plugin` published the
 * workspace BOM platform (its `kotlin-stdlib 2.5.0` constraint) plus the stdlib
 * transitives of graphify/codebase/api-key-pool/document/plantuml. The BOM is
 * build-time only, the stdlib is compileOnly, and the published plugin
 * transitives are excluded.
 */
class PublishedKotlinStdBoundaryTest {
    private val build = File(System.getProperty("user.dir")).resolve("build.gradle.kts").readText()

    @Test
    fun `the workspace BOM is build-time only, never published`() {
        assertTrue(build.contains("compileOnly(platform("), "the workspace BOM must stay compileOnly (issue #5)")
        assertFalse(build.contains("implementation(platform("), "publishing the BOM leaks its kotlin-stdlib constraint")
    }

    @Test
    fun `the Kotlin stdlib is compileOnly and published plugin stdlib is excluded`() {
        assertTrue(build.contains("compileOnly(kotlin(\"stdlib\"))"), "the default Kotlin stdlib must be suppressed")
        assertTrue(
            build.contains("exclude(group = \"org.jetbrains.kotlin\", module = \"kotlin-stdlib\")"),
            "the published plugins' stdlib transitives must be excluded",
        )
    }
}
