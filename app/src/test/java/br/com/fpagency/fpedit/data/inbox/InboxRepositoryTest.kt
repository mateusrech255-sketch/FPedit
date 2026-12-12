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
    fun `observeAvisos filters out recruiter and invalid category avisos`() = runTest {
        // Given
        val dtos = listOf(
            AvisoDto(id = "1", title = "Aviso FPedit", body = "B1", categoria = "fpedit"),
            AvisoDto(id = "2", title = "Aviso Recrutador", body = "B2", categoria = "recrutador"),
            AvisoDto(id = "3", title = "Aviso Todos", body = "B3", categoria = "todos"),
            AvisoDto(id = "4", title = "Aviso Sem Categoria", body = "B4", categoria = null)
        )
        every { localDataSource.cachedAvisosDto } returns MutableStateFlow(dtos)
        every { localDataSource.readAvisoIds } returns MutableStateFlow(setOf("1"))

        val repository = InboxRepositoryImpl(inboxApi, localDataSource, authRepository)

        // When
        val avisos = repository.observeAvisos().first()

        // Then
        assertEquals(2, avisos.size)
        assertEquals("1", avisos[0].id)
        assertTrue(avisos[0].isRead)
        assertEquals("3", avisos[1].id)
        assertFalse(avisos[1].isRead)
    }

    @Test
    fun `refreshAvisos calls getIdToken and saves allowed dtos to localDataSource`() = runTest {
        // Given
        coEvery { authRepository.getIdToken() } returns Result.success("valid_id_token")
        val remoteDtos = listOf(
            AvisoDto(id = "10", title = "Aviso 10", categoria = "fpedit"),
            AvisoDto(id = "11", title = "Aviso 11", categoria = "recrutador")
        )
        coEvery { inboxApi.getAvisosData(any()) } returns WorkerAvisosResponse(
            success = true,
            data = remoteDtos
        )

        val repository = InboxRepositoryImpl(inboxApi, localDataSource, authRepository)

        // When
        val result = repository.refreshAvisos()

        // Then
        assertTrue(result.isSuccess)
        coVerify(exactly = 1) {
            localDataSource.saveCachedAvisos(match { list ->
                list.size == 1 && list[0].id == "10"
            })
        }
    }
}
