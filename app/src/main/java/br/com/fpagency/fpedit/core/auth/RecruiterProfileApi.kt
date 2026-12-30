package br.com.fpagency.fpedit.core.auth

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.HttpException
import retrofit2.http.Body
import retrofit2.http.POST
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Indica que o backend da FP Agency recusou explicitamente o acesso (ex.: HTTP 401/403).
 * Diferente de falhas de rede/offline, em que a sessão local permanece preservada.
 */
class RecruiterAuthorizationException(
    val httpCode: Int,
    cause: Throwable? = null,
) : Exception("Conta sem autorização no ecossistema FP Agency.", cause)

@JsonClass(generateAdapter = true)
data class WorkerProfileRequest(
    @param:Json(name = "action") val action: String = "getProfileData",
    @param:Json(name = "idToken") val idToken: String
)

@JsonClass(generateAdapter = true)
data class WorkerProfileResponse(
    @param:Json(name = "success") val success: Boolean = false,
    @param:Json(name = "data") val data: WorkerProfileData? = null
)

@JsonClass(generateAdapter = true)
data class WorkerProfileData(
    @param:Json(name = "nome") val nome: String? = null,
    @param:Json(name = "foto") val foto: String? = null,
    @param:Json(name = "role") val role: String? = null,
    @param:Json(name = "nivel") val nivel: String? = null,
    @param:Json(name = "status") val status: String? = null
)

interface RecruiterProfileApi {
    @POST("api/worker")
    suspend fun getProfileData(
        @Body request: WorkerProfileRequest
    ): WorkerProfileResponse
}

data class RecruiterProfilePayload(
    val nome: String? = null,
    val fotoUrl: String? = null,
    val role: String? = null,
    val level: String? = null,
    val status: String? = null
)

interface RecruiterProfileDataSource {
    suspend fun fetchProfile(idToken: String): Result<RecruiterProfilePayload>
}

@Singleton
class RetrofitRecruiterProfileDataSource @Inject constructor(
    private val api: RecruiterProfileApi
) : RecruiterProfileDataSource {

    override suspend fun fetchProfile(idToken: String): Result<RecruiterProfilePayload> {
        if (idToken.isBlank()) {
            return Result.failure(IllegalArgumentException("idToken vazio."))
        }
        return try {
            val response = api.getProfileData(
                WorkerProfileRequest(
                    action = "getProfileData",
                    idToken = idToken
                )
            )
            if (!response.success || response.data == null) {
                Result.failure(IllegalStateException("Perfil indisponível."))
            } else {
                val data = response.data
                Result.success(
                    RecruiterProfilePayload(
                        nome = data.nome?.trim()?.takeIf { it.isNotBlank() },
                        fotoUrl = data.foto?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) },
                        role = data.role?.trim()?.takeIf { it.isNotBlank() },
                        level = data.nivel?.trim()?.takeIf { it.isNotBlank() },
                        status = data.status?.trim()?.takeIf { it.isNotBlank() }
                    )
                )
            }
        } catch (e: HttpException) {
            if (e.code() == 401 || e.code() == 403) {
                Result.failure(RecruiterAuthorizationException(e.code(), e))
            } else {
                Result.failure(e)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
