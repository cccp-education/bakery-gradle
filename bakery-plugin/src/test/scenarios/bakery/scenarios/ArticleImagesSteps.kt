package bakery.scenarios

import bakery.image.ArticleImage
import bakery.image.ArticleImagePlanner
import bakery.image.ImageCacheKey
import bakery.image.ImagePromptBuilder
import image.ImageAsset
import image.ImageDimensions
import image.ImageFormat
import image.ImageGenerationException
import image.ImageGenerator
import image.ImageProvider
import image.ImagePurpose
import image.ImageRequest
import io.cucumber.java.en.Given
import io.cucumber.java.en.Then
import io.cucumber.java.en.When
import org.assertj.core.api.Assertions.assertThat

class ArticleImagesSteps {
    private var articles: List<ArticleImage> = emptyList()
    private var selected: List<ArticleImage> = emptyList()
    private var prompt: String = ""
    private var cacheKeys: List<String> = emptyList()
    private var generated: ImageAsset? = null
    private lateinit var failing: ImageProvider
    private lateinit var succeeding: ImageProvider

    @Given("ten articles for image planning")
    fun tenArticles() {
        articles = (1..10).map { ArticleImage(uri = "/blog/$it.html", title = "Title $it") }
    }

    @When("I plan images with scope {string}")
    fun plan(scope: String) {
        selected = ArticleImagePlanner.select(articles, scope, 25)
    }

    @Then("the image plan has {int} articles")
    fun planSize(expected: Int) {
        assertThat(selected).hasSize(expected)
    }

    @Given("an image article titled {string} tagged {string}")
    fun article(
        title: String,
        tags: String,
    ) {
        articles =
            listOf(
                ArticleImage(
                    uri = "/blog/a.html",
                    title = title,
                    summary = "Short summary",
                    tags = tags.split(',').map { it.trim() },
                ),
            )
    }

    @When("I build the image prompt with style {string}")
    fun buildPrompt(style: String) {
        prompt = ImagePromptBuilder.build(articles.single(), style)
    }

    @Then("the image prompt contains the title and the style")
    fun promptContains() {
        assertThat(prompt).contains(articles.single().title).contains("flat")
    }

    @When("I compute an image cache key with seed {long}")
    fun computeCacheKey(seed: Long) {
        cacheKeys += ImageCacheKey.forRequest("p", "m", 1024, 1024, seed)
    }

    @Then("the image cache keys differ")
    fun cacheKeysDiffer() {
        assertThat(cacheKeys).hasSize(2)
        assertThat(cacheKeys[0]).isNotEqualTo(cacheKeys[1])
    }

    @Given("a failing image provider and a succeeding image provider")
    fun providers() {
        failing =
            object : ImageProvider {
                override val id = "failing"

                override fun generate(request: ImageRequest): ImageAsset = throw ImageGenerationException("boom")
            }
        succeeding =
            object : ImageProvider {
                override val id = "ok"

                override fun generate(request: ImageRequest): ImageAsset =
                    ImageAsset(
                        ImageFormat.PNG,
                        ImageDimensions.ogCard(),
                        byteArrayOf(1),
                        id,
                        request.prompt,
                    )
            }
    }

    @When("I generate an image")
    fun generateImage() {
        generated = ImageGenerator(listOf(failing, succeeding)).generate(ImageRequest.forPurpose("p", ImagePurpose.OG_CARD))
    }

    @Then("the image comes from the succeeding provider")
    fun imageProvider() {
        assertThat(generated?.provider).isEqualTo("ok")
    }
}
