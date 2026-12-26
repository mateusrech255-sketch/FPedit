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

class GeminiVideoGenerator @Inject constructor(
    private val apiService: GeminiApiService,
    @ApplicationContext private val context: Context
) {

    suspend fun generateVideo(
        prompt: String,
        aspectRatio: String = "16:9",
        sourceImageUri: String? = null,
        previousInteractionId: String? = null,
        isExtend: Boolean = false
    ): Result<GeminiGeneratedMedia> = withContext(Dispatchers.IO) {
        try {
            val inputParts = mutableListOf<GeminiInputPart>()

            if (previousInteractionId == null && !sourceImageUri.isNullOrBlank()) {
                val encoded = convertImageUriToBase64(sourceImageUri)
                    ?: return@withContext Result.failure(Exception("Não foi possível ler a imagem base selecionada."))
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
                isExtend -> {
                    if (trimmedPrompt.isBlank()) {
                        "Extend this video naturally, continuing the motion, camera movement, and atmosphere smoothly."
                    } else {
                        "Extend this video. $trimmedPrompt"
                    }
                }
                !sourceImageUri.isNullOrBlank() && previousInteractionId == null -> {
                    if (trimmedPrompt.isBlank()) {
                        "Animate this image naturally with cinematic motion. Use this image as the starting frame."
                    } else {
                        "$trimmedPrompt. Use this image as the starting frame."
                    }
                }
                else -> trimmedPrompt
            }

            inputParts.add(
                GeminiInputPart(
                    type = "text",
                    text = effectivePrompt
                )
            )

            val responseFormat = if (isExtend && previousInteractionId != null) {
                GeminiResponseFormat(type = "video")
            } else {
                GeminiResponseFormat(
                    type = "video",
                    aspectRatio = aspectRatio
                )
            }

            val request = GeminiInteractionRequest(
                model = "gemini-omni-1.2-flash",
                input = inputParts,
                previousInteractionId = previousInteractionId,
                responseFormat = responseFormat
            )

            val response = apiService.createInteraction(
                request = request
            )

            if (response.isSuccessful) {
                val body = response.body()
                val base64Data = body?.extractLastMediaContent("video")?.dataBase64
                    ?: body?.outputVideo?.dataBase64
                if (!base64Data.isNullOrBlank()) {
                    val filePath = decodeAndSaveVideo(base64Data)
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
                    Result.failure(Exception("Resposta da API de Vídeo retornou vazia ou sem data$statusInfo.$detail"))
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

    private fun decodeAndSaveVideo(base64: String): String {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        val fileName = "omni_video_${UUID.randomUUID()}.mp4"
        val file = File(context.cacheDir, fileName)
        FileOutputStream(file).use { fos ->
            fos.write(bytes)
        }
        return file.absolutePath
    }

    private fun convertImageUriToBase64(uriString: String): Pair<String, String>? {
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
}
