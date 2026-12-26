package br.com.fpagency.fpedit.feature.ai

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

interface AiVoiceSynthesizer {
    suspend fun synthesizeToWav(text: String, preset: AiVoicePreset): Result<File>
}

@Singleton
class AndroidTtsVoiceSynthesizer @Inject constructor(
    @param:ApplicationContext private val context: Context
) : AiVoiceSynthesizer {

    override suspend fun synthesizeToWav(
        text: String,
        preset: AiVoicePreset
    ): Result<File> = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Digite um texto ou roteiro para gerar a narração.")
            )
        }

        val voicesDir = File(context.filesDir, "ai_voices").apply { mkdirs() }
        val outputFile = File(voicesDir, "tts_${System.currentTimeMillis()}.wav")
        val utteranceId = "fpedit_tts_${UUID.randomUUID()}"

        var ttsRef: TextToSpeech? = null
        try {
            val synthesized = withTimeoutOrNull(25_000L) {
                suspendCancellableCoroutine<Result<File>> { cont ->
                    var engine: TextToSpeech? = null
                    engine = TextToSpeech(context) { status ->
                        val activeTts = engine
                        if (status != TextToSpeech.SUCCESS || activeTts == null) {
                            if (cont.isActive) {
                                cont.resume(
                                    Result.failure(
                                        IllegalStateException(
                                            "Motor de voz (TTS) não disponível neste dispositivo."
                                        )
                                    )
                                )
                            }
                            return@TextToSpeech
                        }

                        val ptBr = Locale.forLanguageTag("pt-BR")
                        val langResult = activeTts.setLanguage(ptBr)
                        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                            langResult == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            activeTts.setLanguage(Locale.getDefault())
                        }

                        activeTts.setPitch(preset.pitch.coerceIn(0.5f, 1.8f))
                        activeTts.setSpeechRate(preset.speechRate.coerceIn(0.5f, 2.0f))

                        activeTts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(id: String?) = Unit

                            override fun onDone(id: String?) {
                                if (cont.isActive) {
                                    if (outputFile.exists() && outputFile.length() > 44L) {
                                        cont.resume(Result.success(outputFile))
                                    } else {
                                        cont.resume(
                                            Result.failure(
                                                IllegalStateException("Arquivo de áudio gerado está vazio.")
                                            )
                                        )
                                    }
                                }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(id: String?) {
                                if (cont.isActive) {
                                    cont.resume(
                                        Result.failure(
                                            IllegalStateException("Não foi possível sintetizar a voz agora.")
                                        )
                                    )
                                }
                            }

                            override fun onError(id: String?, errorCode: Int) {
                                if (cont.isActive) {
                                    cont.resume(
                                        Result.failure(
                                            IllegalStateException(
                                                "Erro ao sintetizar narração (código $errorCode)."
                                            )
                                        )
                                    )
                                }
                            }
                        })

                        val callResult = activeTts.synthesizeToFile(
                            cleanText,
                            Bundle(),
                            outputFile,
                            utteranceId
                        )
                        if (callResult != TextToSpeech.SUCCESS && cont.isActive) {
                            cont.resume(
                                Result.failure(
                                    IllegalStateException("Falha ao iniciar síntese de voz no Android.")
                                )
                            )
                        }
                    }
                    ttsRef = engine

                    cont.invokeOnCancellation {
                        runCatching { engine?.stop() }
                        runCatching { engine?.shutdown() }
                    }
                }
            }

            synthesized ?: Result.failure(
                IllegalStateException("Tempo esgotado ao gerar a narração por IA.")
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Não foi possível gerar a narração por IA.",
                    e
                )
            )
        } finally {
            runCatching { ttsRef?.stop() }
            runCatching { ttsRef?.shutdown() }
        }
    }
}
