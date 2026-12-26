package br.com.fpagency.fpedit.feature.ai

import androidx.annotation.Keep
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@Keep
@JsonClass(generateAdapter = true)
data class GeminiInteractionRequest(
    @Json(name = "model") val model: String,
    @Json(name = "input") val input: List<GeminiInputPart>,
    @Json(name = "previous_interaction_id") val previousInteractionId: String? = null,
    @Json(name = "response_modalities") val responseModalities: List<String>? = null,
    @Json(name = "response_format") val responseFormat: GeminiResponseFormat? = null
)

@Keep
@JsonClass(generateAdapter = true)
data class GeminiInputPart(
    @Json(name = "type") val type: String,
    @Json(name = "text") val text: String? = null,
    @Json(name = "mime_type") val mimeType: String? = null,
    @Json(name = "data") val dataBase64: String? = null
)

data class GeminiGeneratedMedia(
    val filePath: String,
    val interactionId: String? = null
)

@Keep
@JsonClass(generateAdapter = true)
data class GeminiResponseFormat(
    @Json(name = "type") val type: String,
    @Json(name = "mime_type") val mimeType: String? = null,
    @Json(name = "aspect_ratio") val aspectRatio: String? = null,
    @Json(name = "image_size") val imageSize: String? = null
)

@Keep
@JsonClass(generateAdapter = true)
data class GeminiInteractionResponse(
    @Json(name = "id") val id: String? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "steps") val steps: List<GeminiInteractionStep>? = null,
    @Json(name = "output_video") val outputVideo: GeminiOutputData? = null,
    @Json(name = "output_image") val outputImage: GeminiOutputData? = null
) {
    fun extractLastMediaContent(mediaType: String): GeminiInteractionContent? {
        val stepItems = steps.orEmpty()
            .filter { it.type == null || it.type == "model_output" }
            .flatMap { it.content.orEmpty() }

        return stepItems.lastOrNull { item ->
            item.type == mediaType && !item.dataBase64.isNullOrBlank()
        }
    }

    fun extractOutputText(): String? {
        val text = steps.orEmpty()
            .filter { it.type == null || it.type == "model_output" }
            .flatMap { it.content.orEmpty() }
            .filter { it.type == "text" && !it.text.isNullOrBlank() }
            .joinToString("\n") { it.text.orEmpty() }
            .trim()
        return text.ifBlank { null }
    }
}

@Keep
@JsonClass(generateAdapter = true)
data class GeminiInteractionStep(
    @Json(name = "type") val type: String? = null,
    @Json(name = "content") val content: List<GeminiInteractionContent>? = null
)

@Keep
@JsonClass(generateAdapter = true)
data class GeminiInteractionContent(
    @Json(name = "type") val type: String? = null,
    @Json(name = "data") val dataBase64: String? = null,
    @Json(name = "mime_type") val mimeType: String? = null,
    @Json(name = "uri") val uri: String? = null,
    @Json(name = "text") val text: String? = null
)

@Keep
@JsonClass(generateAdapter = true)
data class GeminiOutputData(
    @Json(name = "data") val dataBase64: String,
    @Json(name = "mime_type") val mimeType: String? = null
)

internal fun formatGeminiApiError(
    code: Int,
    httpMessage: String,
    rawErrorBody: String?
): String {
    val parsedServerError = rawErrorBody?.let { body ->
        Regex("\"error\"\\s*:\\s*\"([^\"]+)\"").find(body)?.groupValues?.getOrNull(1)
    }
    return when (code) {
        401 -> "Faça login novamente para usar os recursos de IA."
        402 -> parsedServerError ?: "Créditos insuficientes para gerar esta mídia."
        403 -> parsedServerError ?: "Ação ou resolução não permitida no seu plano atual."
        413 -> parsedServerError ?: "A imagem enviada é muito grande (máximo 10 MB)."
        429 -> parsedServerError ?: "Muitas solicitações em sequência. Aguarde alguns minutos e tente novamente."
        else -> {
            val detail = parsedServerError ?: rawErrorBody?.take(220).orEmpty()
            "Erro na API ($code): ${detail.ifBlank { httpMessage }}".trim()
        }
    }
}
