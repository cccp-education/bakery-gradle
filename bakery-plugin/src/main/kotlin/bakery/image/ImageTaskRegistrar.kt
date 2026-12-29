package bakery.image

import bakery.BakeryConstants
import bakery.SiteConfiguration
import org.gradle.api.Project
import java.io.File

public object ImageTaskRegistrar {
    internal fun Project.registerGenerateArticleImagesTask(
        site: SiteConfiguration,
        config: ImagesConfig,
    ) {
        val contentDir = File(site.bake.srcPath, "content")
        val assetsDir = File(site.bake.srcPath, "assets")
        val manifest = layout.buildDirectory.file("bakery/article-images/manifest.json")
        tasks.register("generateArticleImages", GenerateArticleImagesTask::class.java) { task ->
            task.group = BakeryConstants.GENERATE_GROUP
            task.description = "Generates AI illustrations for article cards (opt-in, manifest-cached)"
            task.contentDir = contentDir
            task.assetsDir = assetsDir
            task.manifestFile = manifest.get().asFile
            task.language = site.language.ifBlank { "fr" }
            task.config = config
        }
        if (config.enabled) {
            tasks.named(BakeryConstants.BAKE_TASK) { it.dependsOn("generateArticleImages") }
        }
    }
}
