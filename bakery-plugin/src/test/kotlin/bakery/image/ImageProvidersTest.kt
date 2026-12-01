package bakery.image

import bakery.image.provider.CloudflareFluxProvider
import bakery.image.provider.GeminiImageProvider
import bakery.image.provider.HuggingFaceImageProvider
import bakery.image.provider.ImageHttp
import bakery.image.provider.ImageHttpResponse
import bakery.image.provider.PollinationsImageProvider
import bakery.image.provider.QwenImageProvider
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.util.Base64

class ImageProvidersTest {
    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)

    private class FakeHttp(
        private val getResponse: ImageHttpResponse? = null,
        private val postResponse: ImageHttpResponse? = null,
    ) : ImageHttp {
        val urls = mutableListOf<String>()
        val bodies = mutableListOf<String>()
        val headers = mutableListOf<Map<String, String>>()

        override fun get(
            url: String,
            headers: Map<String, String>,
        ): ImageHttpResponse {
            urls += url
            this.headers += headers
            return getResponse ?: error("unexpected GET")
        }

        override fun postJson(
            url: String,
            headers: Map<String, String>,
            body: String,
        ): ImageHttpResponse {
            urls += url
            this.headers += headers
            bodies += body
            return postResponse ?: error("unexpected POST")
        }
    }

    private fun base64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    @Test
    fun `cloudflare decodes the base64 result image`() {
        val http =
            FakeHttp(
                postResponse =
                    ImageHttpResponse(
                        200,
                        """{"success":true,"result":{"image":"${base64(png)}"}}""".toByteArray(),
                        "application/json",
                    ),
            )

        val image = CloudflareFluxProvider("account", "token", http = http).generate(ImageGenerationRequest("p"))

        assertThat(image.bytes).isEqualTo(png)
        assertThat(image.provider).isEqualTo("cloudflare-flux")
        assertThat(http.urls.single()).contains("/accounts/account/ai/run/")
        assertThat(http.headers.single()).containsEntry("Authorization", "Bearer token")
    }

    @Test
    fun `cloudflare maps an http error without leaking the token`() {
        val http = FakeHttp(postResponse = ImageHttpResponse(401, ByteArray(0), "application/json"))

        assertThatThrownBy {
            CloudflareFluxProvider("account", "secret", http = http).generate(ImageGenerationRequest("p"))
        }.isInstanceOf(ImageGenerationException::class.java)
            .hasMessageContaining("401")
            .hasMessageNotContaining("secret")
    }

    @Test
    fun `gemini decodes inlineData and keeps the key out of the url`() {
        val body =
            """
            {"candidates":[{"content":{"parts":[{"inlineData":{"mimeType":"image/png","data":"${base64(png)}"}}]}}]}
            """.trimIndent()
        val http = FakeHttp(postResponse = ImageHttpResponse(200, body.toByteArray(), "application/json"))

        val image = GeminiImageProvider("gemini-key", http = http).generate(ImageGenerationRequest("p"))

        assertThat(image.bytes).isEqualTo(png)
        assertThat(image.provider).isEqualTo("gemini")
        assertThat(http.urls.single()).doesNotContain("gemini-key")
        assertThat(http.headers.single()).containsEntry("x-goog-api-key", "gemini-key")
    }

    @Test
    fun `gemini fails when the response has no image`() {
        val http =
            FakeHttp(
                postResponse =
                    ImageHttpResponse(
                        200,
                        """{"candidates":[{"finishReason":"SAFETY"}]}""".toByteArray(),
                        "application/json",
                    ),
            )

        assertThatThrownBy {
            GeminiImageProvider("key", http = http).generate(ImageGenerationRequest("p"))
        }.isInstanceOf(ImageGenerationException::class.java)
    }

    @Test
    fun `hugging face returns the binary image`() {
        val http = FakeHttp(postResponse = ImageHttpResponse(200, png, "image/png"))

        val image = HuggingFaceImageProvider("hf-token", http = http).generate(ImageGenerationRequest("p"))

        assertThat(image.bytes).isEqualTo(png)
        assertThat(image.provider).isEqualTo("huggingface")
        assertThat(http.headers.single()).containsEntry("Authorization", "Bearer hf-token")
    }

    @Test
    fun `hugging face rejects a json error body`() {
        val http =
            FakeHttp(
                postResponse =
                    ImageHttpResponse(503, """{"error":"loading"}""".toByteArray(), "application/json"),
            )

        assertThatThrownBy {
            HuggingFaceImageProvider("hf-token", http = http).generate(ImageGenerationRequest("p"))
        }.isInstanceOf(ImageGenerationException::class.java)
            .hasMessageContaining("503")
    }

    @Test
    fun `qwen-image returns the binary image through the shared hf contract`() {
        val http = FakeHttp(postResponse = ImageHttpResponse(200, png, "image/png"))

        val image = QwenImageProvider("qwen-key", http = http).generate(ImageGenerationRequest("p"))

        assertThat(image.bytes).isEqualTo(png)
        assertThat(image.provider).isEqualTo("qwen-image")
        assertThat(image.model).isEqualTo("Qwen/Qwen-Image")
        assertThat(http.headers.single()).containsEntry("Authorization", "Bearer qwen-key")
        assertThat(http.urls.single()).endsWith("/Qwen/Qwen-Image")
    }

    @Test
    fun `qwen-image rejects a non image response`() {
        val http = FakeHttp(postResponse = ImageHttpResponse(200, """{"oops":1}""".toByteArray(), "application/json"))

        assertThatThrownBy {
            QwenImageProvider("qwen-key", http = http).generate(ImageGenerationRequest("p"))
        }.isInstanceOf(ImageGenerationException::class.java)
            .hasMessageContaining("qwen-image")
    }

    @Test
    fun `pollinations returns the binary image and encodes the prompt`() {
        val http = FakeHttp(getResponse = ImageHttpResponse(200, png, "image/jpeg"))

        val image = PollinationsImageProvider(http = http).generate(ImageGenerationRequest("a b/c", seed = 9))

        assertThat(image.bytes).isEqualTo(png)
        assertThat(image.provider).isEqualTo("pollinations")
        assertThat(http.urls.single()).contains("a%20b%2Fc")
        assertThat(http.urls.single()).contains("seed=9")
    }

    @Test
    fun `pollinations rejects a non image response`() {
        val http = FakeHttp(getResponse = ImageHttpResponse(429, ByteArray(0), "application/json"))

        assertThatThrownBy {
            PollinationsImageProvider(http = http).generate(ImageGenerationRequest("p"))
        }.isInstanceOf(ImageGenerationException::class.java)
    }
}
