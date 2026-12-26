package br.com.fpagency.fpedit.data.inbox

import br.com.fpagency.fpedit.core.auth.AuthRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class InboxRepositoryTest {

    private val inboxApi: InboxApi = mockk(relaxed = true)
    private val localDataSource: InboxLocalDataSource = mockk(relaxed = true)
    private val authRepository: AuthRepository = mockk(relaxed = true)

    @Test
    fun `isCategoryAllowed returns true only for fpedit todos all ambos case-insensitive`() {
        assertTrue(Aviso.isCategoryAllowed("fpedit"))
        assertTrue(Aviso.isCategoryAllowed("FPEDIT"))
        assertTrue(Aviso.isCategoryAllowed("todos"))
        assertTrue(Aviso.isCategoryAllowed("ALL"))
        assertTrue(Aviso.isCategoryAllowed("ambos"))

        assertFalse(Aviso.isCategoryAllowed("recrutador"))
        assertFalse(Aviso.isCategoryAllowed("RECRUTADOR"))
        assertFalse(Aviso.isCategoryAllowed(null))
        assertFalse(Aviso.isCategoryAllowed(""))
        assertFalse(Aviso.isCategoryAllowed("  "))
        assertFalse(Aviso.isCategoryAllowed("outra_categoria"))
    }

    @Test
    fun `observeAvisos and observeUnreadCount filter categories and generate deterministic IDs when id omitted`() = runTest {
        val dtoWithoutId = AvisoDto(
            title = "Aviso Sem ID Explícito",
            date = "12/12/2026 18:00",
            body = "Conteúdo",
            type = "atenção",
            destino = "AMBOS"
        )
        val expectedGeneratedId = Aviso.resolveId(dtoWithoutId)

        val dtos = listOf(
            AvisoDto(id = "1", title = "Aviso FPedit", body = "B1", categoria = "fpedit"),
            AvisoDto(id = "2", title = "Aviso Recrutador", body = "B2", categoria = "recrutador"),
            AvisoDto(id = "3", title = "Aviso Todos", body = "B3", category = "todos"),
            dtoWithoutId,
            AvisoDto(id = "4", title = "Aviso Sem Categoria", body = "B4", categoria = null)
        )
        every { localDataSource.cachedAvisosDto } returns MutableStateFlow(dtos)
        every { localDataSource.readAvisoIds } returns MutableStateFlow(setOf("1"))

        val repository = InboxRepositoryImpl(inboxApi, localDataSource, authRepository)

        val avisos = repository.observeAvisos().first()
        val unreadCount = repository.observeUnreadCount().first()

        assertEquals(3, avisos.size)
        assertEquals(2, unreadCount)
        assertEquals("1", avisos[0].id)
        assertTrue(avisos[0].isRead)
        assertEquals("3", avisos[1].id)
        assertFalse(avisos[1].isRead)
        assertEquals(expectedGeneratedId, avisos[2].id)
        assertEquals(AvisoType.ATENCAO, avisos[2].type)
    }

    @Test
    fun `refreshAvisos calls getIdToken and saves only allowed dtos to localDataSource`() = runTest {
        coEvery { authRepository.getIdToken(false) } returns Result.success("valid_id_token")
        val remoteDtos = listOf(
            AvisoDto(id = "10", title = "Aviso 10", categoria = "fpedit"),
            AvisoDto(id = "11", title = "Aviso 11", categoria = "recrutador"),
            AvisoDto(id = "12", title = "Aviso 12", destino = "todos")
        )
        coEvery {
            inboxApi.getAvisosData(
                WorkerAvisosRequest(action = "getAvisosData", idToken = "valid_id_token")
            )
        } returns WorkerAvisosResponse(
            success = true,
            data = remoteDtos
        )

        val repository = InboxRepositoryImpl(inboxApi, localDataSource, authRepository)

        val result = repository.refreshAvisos()

        assertTrue(result.isSuccess)
        coVerify(exactly = 1) {
            localDataSource.saveCachedAvisos(
                match { list ->
                    list.map { it.id } == listOf("10", "12")
                }
            )
        }
    }

    @Test
    fun `refreshAvisos maps IOException to friendly Portuguese offline message`() = runTest {
        coEvery { authRepository.getIdToken(false) } returns Result.success("valid_id_token")
        coEvery { inboxApi.getAvisosData(any()) } throws IOException("Unable to resolve host")

        val repository = InboxRepositoryImpl(inboxApi, localDataSource, authRepository)
        val result = repository.refreshAvisos()

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("Sem conexão") == true)
    }

    @Test
    fun `markAllAsRead marks all currently allowed avisos as read`() = runTest {
        val dtos = listOf(
            AvisoDto(id = "a1", title = "Aviso 1", categoria = "fpedit"),
            AvisoDto(id = "a2", title = "Aviso 2", category = "all")
        )
        every { localDataSource.cachedAvisosDto } returns MutableStateFlow(dtos)
        every { localDataSource.readAvisoIds } returns MutableStateFlow(emptySet())

        val repository = InboxRepositoryImpl(inboxApi, localDataSource, authRepository)
        repository.markAllAsRead()

        coVerify(exactly = 1) { localDataSource.markAllAsRead(listOf("a1", "a2")) }
    }
}
