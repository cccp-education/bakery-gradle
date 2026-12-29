package bakery.pos.deploy

import java.io.File

public data class PublicationViolation(
    val kind: String,
    val detail: String,
)

public data class PublicationTargetReport(
    val violations: List<PublicationViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the publication *target* of the site (EPIC T-DEPLOY-404, S-061).
 *
 * Symptom: the canonical host served GitHub Pages' "Site not found" 404
 * even though the CI deploy was green. Root cause: the Pages repository
 * (`pages-content/trainings`) is shared by a second producer that force-pushes
 * its own tree **without a `CNAME`**, so GitHub Pages detaches the custom
 * domain (`gh api repos/pages-content/trainings/contents/CNAME` → 404).
 *
 * This guard cannot reach the remote (Cercle 1 is hermetic), so it locks the
 * **committed declaration** whose loss produces exactly that 404:
 *
 *   - `site.yml.example` exists and declares a non-blank `bake.cname`;
 *   - that `cname` equals the canonical host of `jbake.properties`
 *     (`site.host`) — a sitemap/feed pointing at another host is silent drift;
 *   - `site.yml.example` declares a non-blank push target repository;
 *   - **single-writer rule**: two sibling `site.yml.example` in the same `sites/`
 *     tree never declare the *same* publication target. Sharing one Pages repo
 *     between two producers is what let a foreign force-push drop the `CNAME`.
 *
 * `site.yml` itself is gitignored (credentials) and is **never read** — the
 * committed example is the contract. The actual remote repair (exclusive Pages
 * repo + CI secret + re-deploy) is the pilot action US-2.
 */
public class PublicationTargetGuard {
    public fun verify(projectDir: File): PublicationTargetReport {
        if (!projectDir.exists() || !projectDir.isDirectory) {
            return PublicationTargetReport(
                listOf(PublicationViolation(MISSING_PROJECT_DIRECTORY, MISSING_PROJECT_DIRECTORY)),
            )
        }

        val example = projectDir.resolve(EXAMPLE_FILE)
        if (!example.exists() || !example.isFile) {
            return PublicationTargetReport(
                listOf(PublicationViolation(MISSING_SITE_EXAMPLE, EXAMPLE_FILE)),
            )
        }

        val exampleText = example.readText()
        val cname = cnameOf(exampleText)
        val target = repositoryOf(exampleText)
        val host = hostOf(projectDir.resolve(JBAKE_PROPERTIES))

        val violations =
            buildList {
                if (cname.isBlank()) {
                    add(PublicationViolation(MISSING_CNAME, "$EXAMPLE_FILE → bake.cname"))
                }
                if (target.isBlank()) {
                    add(PublicationViolation(MISSING_PUBLICATION_TARGET, "$EXAMPLE_FILE → pushPage.repo.repository"))
                }
                if (cname.isNotBlank() && host.isNotBlank() && cname != host) {
                    add(
                        PublicationViolation(
                            CNAME_HOST_MISMATCH,
                            "$EXAMPLE_FILE → bake.cname=$cname ≠ $JBAKE_PROPERTIES → site.host=$host",
                        ),
                    )
                }
                addAll(sharedTargetViolations(projectDir, target))
            }

        return PublicationTargetReport(violations)
    }

    /**
     * Single-writer rule: the site's publication target must not be claimed by a
     * sibling site's committed example. Only sibling folders of `sites/` are
     * inspected, so the check stays hermetic and cheap.
     */
    private fun sharedTargetViolations(
        projectDir: File,
        target: String,
    ): List<PublicationViolation> {
        if (target.isBlank()) return emptyList()
        val sitesDir = projectDir.parentFile ?: return emptyList()
        if (!sitesDir.isDirectory) return emptyList()

        return sitesDir
            .listFiles()
            .orEmpty()
            .filter { it.isDirectory && it != projectDir }
            .mapNotNull { sibling ->
                val siblingExample = sibling.resolve(EXAMPLE_FILE)
                if (!siblingExample.isFile) return@mapNotNull null
                repositoryOf(siblingExample.readText()).takeIf { it == target }
            }.map { other ->
                PublicationViolation(
                    SHARED_PUBLICATION_TARGET,
                    "$EXAMPLE_FILE → $target (also declared by a sibling site)",
                )
            }
    }

    public companion object {
        public const val EXAMPLE_FILE: String = "site.yml.example"
        public const val JBAKE_PROPERTIES: String = "jbake/jbake.properties"

        public const val MISSING_PROJECT_DIRECTORY: String = "<project-directory-missing>"
        public const val MISSING_SITE_EXAMPLE: String = "missing-site-example"
        public const val MISSING_CNAME: String = "missing-cname"
        public const val MISSING_PUBLICATION_TARGET: String = "missing-publication-target"
        public const val CNAME_HOST_MISMATCH: String = "cname-host-mismatch"
        public const val SHARED_PUBLICATION_TARGET: String = "shared-publication-target"

        private val CNAME_LINE = Regex("""^\s*cname\s*:\s*["']?([^"'\s#]+)""", RegexOption.MULTILINE)
        private val REPOSITORY_LINE = Regex("""^\s*repository\s*:\s*["']?([^"'\s#]+)""", RegexOption.MULTILINE)
        private val HOST_LINE = Regex("""^\s*site\.host\s*=\s*(\S+)""", RegexOption.MULTILINE)

        /** The declared canonical domain of the site (`bake.cname`), or blank. */
        public fun cnameOf(exampleText: String): String =
            CNAME_LINE
                .find(exampleText)
                ?.groupValues
                ?.get(1)
                .orEmpty()

        /** The declared publication target repository URL, or blank. */
        public fun repositoryOf(exampleText: String): String =
            REPOSITORY_LINE
                .find(exampleText)
                ?.groupValues
                ?.get(1)
                .orEmpty()

        /** The canonical host from `jbake.properties` (`https://host/` → `host`). */
        public fun hostOf(jbakeProperties: File): String {
            if (!jbakeProperties.isFile) return ""
            return hostOf(jbakeProperties.readText())
        }

        /** The canonical host of a `site.host=https://host/` line, scheme and slash stripped. */
        public fun hostOf(propertiesText: String): String =
            HOST_LINE
                .find(propertiesText)
                ?.groupValues
                ?.get(1)
                .orEmpty()
                .removePrefix("https://")
                .removePrefix("http://")
                .trimEnd('/')
    }
}
