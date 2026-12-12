package br.com.fpagency.fpedit.data.inbox

import retrofit2.http.Body
import retrofit2.http.POST

interface InboxApi {
    @POST("api/worker")
    suspend fun getAvisosData(
        @Body request: WorkerAvisosRequest
    ): WorkerAvisosResponse
}
