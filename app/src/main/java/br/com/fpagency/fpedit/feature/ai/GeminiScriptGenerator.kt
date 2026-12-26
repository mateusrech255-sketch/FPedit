package br.com.fpagency.fpedit.feature.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GeminiScriptGenerator @Inject constructor(
    private val apiService: GeminiApiService
) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun generateScripts(
        rawTopic: String,
        format: AiScriptFormat,
        tone: AiScriptTone
    ): List<GeneratedAiScript> = withContext(Dispatchers.IO) {
        val topic = rawTopic.trim().ifBlank { "criação de vídeos virais no celular" }

        val prompt = """
            Você é um roteirista especialista em vídeos curtos e virais.
            Sua tarefa é gerar três opções diferentes de roteiro de vídeo curto para o tema fornecido pelo usuário: "$topic".
            Os três roteiros devem ter ganchos diferentes (por exemplo: um focando em curiosidade, outro em um passo-a-passo prático, e outro em história/relato).

            Formato escolhido: ${format.name}
            Tom escolhido: ${tone.name}

            Retorne EXATAMENTE um Array JSON válido (sem texto extra) de 3 objetos roteiro contendo as propriedades:
            - "variantLabel": String descritiva (ex: "Opção 1 · Gancho de Curiosidade")
            - "title": Título curto
            - "totalSeconds": Duração estimada total em segundos (Int)
            - "hashtags": Array de 5 strings de hashtags
            - "scenes": Array de 4 a 6 objetos com { "timeRange": "00s - 04s", "phase": "Gancho", "narration": "...", "visualDirection": "...", "durationSeconds": Int }
        """.trimIndent()

        try {
            val request = GeminiInteractionRequest(
                model = MODEL_NAME,
                input = listOf(GeminiInputPart(type = "text", text = prompt))
            )
            val response = apiService.createInteraction(request = request)
            val responseText = if (response.isSuccessful) {
                response.body()?.extractOutputText()
            } else {
                null
            } ?: return@withContext fallbackScripts(topic, format, tone)

            val cleanJson = responseText
                .trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            json.decodeFromString<List<GeneratedAiScript>>(cleanJson)
        } catch (e: Exception) {
            e.printStackTrace()
            fallbackScripts(topic, format, tone)
        }
    }

    private fun fallbackScripts(
        topic: String,
        format: AiScriptFormat,
        tone: AiScriptTone
    ): List<GeneratedAiScript> {
        val hook = "Não foi possível conectar à IA. Mas aqui vai uma dica de ouro sobre $topic."
        val development1 = "Mantenha o movimento no primeiro frame e segure a curiosidade até o final."
        val cta = "Comente o que achou!"

        val scenes = listOf(
            AiScriptScene("00s - 04s", "Gancho inicial", hook, "Visual impactante", 4),
            AiScriptScene("04s - 10s", "Desenvolvimento rápido", development1, "B-roll focado", 6),
            AiScriptScene("10s - 15s", "Conclusão com CTA", cta, "Logo/Inscrição na tela", 5)
        )

        return listOf(
            GeneratedAiScript(
                variantLabel = "Opção 1 · Backup Local",
                title = "Dicas sobre $topic",
                totalSeconds = 15,
                scenes = scenes,
                hashtags = listOf("#$topic", "#fpedit", "#dica")
            )
        )
    }

    private companion object {
        const val MODEL_NAME = "gemini-4-hydrogen"
    }
}
