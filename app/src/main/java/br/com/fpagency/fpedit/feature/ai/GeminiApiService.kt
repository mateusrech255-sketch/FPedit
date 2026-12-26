package br.com.fpagency.fpedit.feature.ai

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface GeminiApiService {

    // Endpoint proxy no Cloudflare Worker que injeta a GEMINI_API_KEY no servidor
    // após validar o Firebase ID Token enviado no header Authorization.
    @POST("v1beta/interactions")
    suspend fun createInteraction(
        @Body request: GeminiInteractionRequest
    ): Response<GeminiInteractionResponse>

}
