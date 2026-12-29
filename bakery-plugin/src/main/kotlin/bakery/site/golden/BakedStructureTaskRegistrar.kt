package bakery.site.golden

import org.gradle.api.Project

/**
 * CHE-SITE-DATA-ONLY SS-7-2 — registers the structural parity tasks:
 * `captureBakedStructure` (writes the golden manifest) and `compareBakedSite`
 * (fails on drift). Configuration (`-P`) : `bakeDir` (défaut `build/bake`),
 * `bakedStructureGolden` (golden manifest path).
 */
public object BakedStructureTaskRegistrar {
    public fun Project.registerBakedStructureTasks() {
        val bakeRoot = providers.gradleProperty("bakeDir").orNull ?: "build/bake"
        tasks.register("captureBakedStructure", CaptureBakedStructureTask::class.java) { task ->
            task.group = "verification"
            task.description = "Fingerprints a baked site (relative path → structural digest) into a golden manifest"
            task.bakeDir.set(layout.projectDirectory.dir(bakeRoot))
            task.outputFile.set(layout.buildDirectory.file("bakery/baked-structure.txt"))
        }
        tasks.register("compareBakedSite", CompareBakedSiteTask::class.java) { task ->
            task.group = "verification"
            task.description = "Compares a baked site to the golden manifest (roles/slots, never prose)"
            task.bakeDir.set(layout.projectDirectory.dir(bakeRoot))
            task.goldenFile.set(
                layout.projectDirectory.file(
                    providers.gradleProperty("bakedStructureGolden").orNull
                        ?: "build/bakery/baked-structure.golden.txt",
                ),
            )
        }
    }
}
