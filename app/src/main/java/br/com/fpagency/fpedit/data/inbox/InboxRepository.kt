package br.com.fpagency.fpedit.data.inbox

import br.com.fpagency.fpedit.core.auth.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

interface InboxRepository {
    fun observeAvisos(): Flow<List<Aviso>>
    fun observeUnreadCount(): Flow<Int>
    suspend fun refreshAvisos(): Result<Unit>
    suspend fun markAsRead(avisoId: String)
    suspend fun markAllAsRead()
}

@Singleton
class InboxRepositoryImpl @Inject constructor(
    private val inboxApi: InboxApi,
    private val localDataSource: InboxLocalDataSource,
    private val authRepository: AuthRepository
) : InboxRepository {

    override fun observeAvisos(): Flow<List<Aviso>> {
        return combine(
            localDataSource.cachedAvisosDto,
            localDataSource.readAvisoIds
        ) { dtos, readIds ->
            dtos.mapNotNull { dto -> Aviso.fromDtoOrNull(dto, readIds) }
        }
    }

    override fun observeUnreadCount(): Flow<Int> {
        return observeAvisos().map { avisos ->
            avisos.count { !it.isRead }
        }
    }

    override suspend fun refreshAvisos(): Result<Unit> {
        val tokenResult = authRepository.getIdToken(forceRefresh = false)
        val idToken = tokenResult.getOrNull()
        if (idToken.isNullOrBlank()) {
            return Result.failure(
                IllegalStateException(
                    tokenResult.exceptionOrNull()?.message
                        ?: "Faça login na sua conta FP Agency para carregar os avisos."
                )
            )
        }

        return try {
            val response = fetchWithTokenRetry(idToken)
            if (!response.success || response.data == null) {
                Result.failure(
                    IllegalStateException(
                        response.message?.takeIf { it.isNotBlank() }
                            ?: "Não foi possível carregar os avisos da FP Agency."
                    )
                )
            } else {
                val filteredDtos = response.data.filter { dto ->
                    Aviso.fromDtoOrNull(dto) != null
                }
                localDataSource.saveCachedAvisos(filteredDtos)
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapNetworkError(e), e))
        }
    }

    private suspend fun fetchWithTokenRetry(initialToken: String): WorkerAvisosResponse {
        return try {
            inboxApi.getAvisosData(
                WorkerAvisosRequest(
                    action = "getAvisosData",
                    idToken = initialToken
                )
            )
        } catch (e: HttpException) {
            if (e.code() == 401) {
                val refreshedToken = authRepository.getIdToken(forceRefresh = true).getOrNull()
                if (!refreshedToken.isNullOrBlank()) {
                    return inboxApi.getAvisosData(
                        WorkerAvisosRequest(
                            action = "getAvisosData",
                            idToken = refreshedToken
                        )
                    )
                }
            }
            throw e
        }
    }

    override suspend fun markAsRead(avisoId: String) {
        localDataSource.markAsRead(avisoId)
    }

    override suspend fun markAllAsRead() {
        val currentIds = observeAvisos().first().map { it.id }
        localDataSource.markAllAsRead(currentIds)
    }

    private fun mapNetworkError(error: Exception): String {
        return when (error) {
            is IOException ->
                "Sem conexão com a internet. Verifique sua rede e tente novamente."
            is HttpException ->
                "Servidor da FP Agency indisponível no momento (HTTP ${error.code()})."
            else ->
                error.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Não foi possível sincronizar os avisos agora."
        }
    }
}
