package br.com.fpagency.fpedit.data.inbox

import br.com.fpagency.fpedit.core.auth.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

interface InboxRepository {
    fun observeAvisos(): Flow<List<Aviso>>
    fun observeUnreadCount(): Flow<Int>
    suspend fun refreshAvisos(): Result<Unit>
    suspend fun markAsRead(avisoId: String)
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
            dtos.mapNotNull { dto ->
                val category = Aviso.extractCategory(dto)
                if (!Aviso.isCategoryAllowed(category)) {
                    return@mapNotNull null
                }
                val rawTitle = dto.title?.trim() ?: return@mapNotNull null
                val rawDate = dto.date?.trim() ?: ""
                val rawBody = dto.body ?: ""
                val type = AvisoType.fromRaw(dto.type)

                val id = dto.id?.trim()?.takeIf { it.isNotBlank() }
                    ?: "${rawTitle.hashCode()}_${rawDate.hashCode()}"

                Aviso(
                    id = id,
                    title = rawTitle,
                    date = rawDate,
                    body = rawBody,
                    type = type,
                    category = category?.trim()?.lowercase() ?: "fpedit",
                    isRead = readIds.contains(id)
                )
            }
        }
    }

    override fun observeUnreadCount(): Flow<Int> {
        return combine(
            localDataSource.cachedAvisosDto,
            localDataSource.readAvisoIds
        ) { dtos, readIds ->
            dtos.count { dto ->
                val category = Aviso.extractCategory(dto)
                if (!Aviso.isCategoryAllowed(category)) {
                    return@count false
                }
                val rawTitle = dto.title?.trim() ?: return@count false
                val rawDate = dto.date?.trim() ?: ""
                val id = dto.id?.trim()?.takeIf { it.isNotBlank() }
                    ?: "${rawTitle.hashCode()}_${rawDate.hashCode()}"
                !readIds.contains(id)
            }
        }
    }

    override suspend fun refreshAvisos(): Result<Unit> {
        val tokenResult = authRepository.getIdToken()
        val idToken = tokenResult.getOrNull()
        if (idToken.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Usuário não autenticado no Firebase Auth."))
        }

        return try {
            val response = inboxApi.getAvisosData(
                WorkerAvisosRequest(
                    action = "getAvisosData",
                    idToken = idToken
                )
            )

            if (!response.success || response.data == null) {
                Result.failure(IllegalStateException(response.message ?: "Falha ao carregar avisos da FP Agency."))
            } else {
                val filteredDtos = response.data.filter { dto ->
                    Aviso.isCategoryAllowed(Aviso.extractCategory(dto))
                }
                localDataSource.saveCachedAvisos(filteredDtos)
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun markAsRead(avisoId: String) {
        localDataSource.markAsRead(avisoId)
    }
}
