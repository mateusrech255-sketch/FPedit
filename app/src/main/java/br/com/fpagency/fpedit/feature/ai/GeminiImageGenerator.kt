package br.com.fpagency.fpedit.feature.ai

import android.content.Context
import android.net.Uri
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject

class GeminiImageGenerator @Inject constructor(
    private val apiService: GeminiApiService,
    @ApplicationContext private val context: Context
) {

    suspend fun generateImage(
        prompt: String,
        aspectRatio: String = "16:9",
        sourceImageUri: String? = null,
        previousInteractionId: String? = null,
        isExtend: Boolean = false
    ): Result<GeminiGeneratedMedia> = withContext(Dispatchers.IO) {
        try {
            val inputParts = mutableListOf<GeminiInputPart>()

            if (previousInteractionId == null && !sourceImageUri.isNullOrBlank()) {
                val encoded = readImageAsBase64(sourceImageUri)
                    ?: return@withContext Result.failure(Exception("Não foi possível ler a foto selecionada."))
                inputParts.add(
                    GeminiInputPart(
                        type = "image",
                        mimeType = encoded.second,
                        dataBase64 = encoded.first
                    )
                )
            }

            val trimmedPrompt = prompt.trim()
            val effectivePrompt = when {
                isExtend && trimmedPrompt.isNotBlank() ->
                    "Expand and extend this image naturally to fill the $aspectRatio frame, seamlessly continuing the scenery, lighting, and style. $trimmedPrompt"
                isExtend ->
                    "Expand and extend this image naturally to fill the $aspectRatio frame, seamlessly continuing the background, lighting, textures, and perspective while preserving the original subject."
                !sourceImageUri.isNullOrBlank() && trimmedPrompt.isBlank() ->
                    "Expand and extend this image naturally to fill the $aspectRatio frame, seamlessly continuing the background and lighting."
                else -> trimmedPrompt
            }

            inputParts.add(
                GeminiInputPart(
                    type = "text",
                    text = effectivePrompt
                )
            )

            val request = GeminiInteractionRequest(
                model = "gemini-nano-banana-3",
                input = inputParts,
                previousInteractionId = previousInteractionId,
                responseModalities = listOf("image"),
                responseFormat = GeminiResponseFormat(
                    type = "image",
                    mimeType = "image/png",
                    aspectRatio = aspectRatio,
                    imageSize = "2K"
                )
            )

            val response = apiService.createInteraction(
                request = request
            )

            if (response.isSuccessful) {
                val body = response.body()
                val imageContent = body?.extractLastMediaContent("image")
                val base64Data = imageContent?.dataBase64 ?: body?.outputImage?.dataBase64
                val mimeType = imageContent?.mimeType ?: body?.outputImage?.mimeType

                if (!base64Data.isNullOrBlank()) {
                    val filePath = decodeAndSaveImage(base64Data, mimeType)
                    Result.success(
                        GeminiGeneratedMedia(
                            filePath = filePath,
                            interactionId = body?.id
                        )
                    )
                } else {
                    val textReason = body?.extractOutputText()
                    val statusInfo = body?.status?.let { " (status: $it)" }.orEmpty()
                    val detail = textReason?.let { " Detalhe: $it" }.orEmpty()
                    Result.failure(Exception("Resposta da API de Imagem retornou vazia ou sem data$statusInfo.$detail"))
                }
            } else {
                val errorBody = response.errorBody()?.string()
                Result.failure(
                    Exception(formatGeminiApiError(response.code(), response.message(), errorBody))
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }

    private fun readImageAsBase64(uriString: String): Pair<String, String>? {
        return try {
            val uri = Uri.parse(uriString)
            val mimeType = context.contentResolver.getType(uri)
                ?.takeIf { it.startsWith("image/") }
                ?: "image/jpeg"
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            Base64.encodeToString(bytes, Base64.NO_WRAP) to mimeType
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun decodeAndSaveImage(base64: String, mimeType: String? = null): String {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        val extension = when (mimeType?.lowercase()) {
            "image/jpeg", "image/jpg" -> "jpg"
            "image/webp" -> "webp"
            else -> "png"
        }
        val fileName = "nano_banana_${UUID.randomUUID()}.$extension"
        val file = File(context.cacheDir, fileName)
        FileOutputStream(file).use { fos ->
            fos.write(bytes)
        }
        return file.absolutePath
    }
}
