package bakery.image.provider

/**
 * BKY-ARTICLE-IMAGES (option) — Qwen-Image (20B, Apache 2.0) text-to-image.
 *
 * Served by Hugging Face Inference for the model `Qwen/Qwen-Image`, which
 * answers with the image bytes (a binary image content type) — the same contract
 * as FLUX.1-schnell. It shares [HfInferenceImageProvider] (seuil à 2) and is used
 * through the `qwen-image` provider id; credentials come from `QWEN_API_KEY`
 * (never `site.yml`).
 */
class QwenImageProvider(
    token: String,
    model: String = "Qwen/Qwen-Image",
    http: ImageHttp,
    baseUrl: String = "https://api-inference.huggingface.co/models",
) : HfInferenceImageProvider("qwen-image", token, model, http, baseUrl)
