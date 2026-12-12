package br.com.fpagency.fpedit.core.auth

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class RetrofitRecruiterProfileDataSourceTest {

    private val api: RecruiterProfileApi = mockk()
    private val dataSource = RetrofitRecruiterProfileDataSource(api)

    @Test
    fun `fetchProfile sends getProfileData action with idToken and parses valid response`() = runTest {
        coEvery {
            api.getProfileData(WorkerProfileRequest(action = "getProfileData", idToken = "jwt-123"))
        } returns WorkerProfileResponse(
            success = true,
            data = WorkerProfileData(
                nome = "  Maria Recrutadora  ",
                foto = " https://firebasestorage.googleapis.com/v0/b/fp/avatar.jpg ",
                role = "Recrutadora",
                nivel = "Ouro",
                status = "Ativa"
            )
        )

        val result = dataSource.fetchProfile("jwt-123")

        assertTrue(result.isSuccess)
        val payload = result.getOrThrow()
        assertEquals("Maria Recrutadora", payload.nome)
        assertEquals("https://firebasestorage.googleapis.com/v0/b/fp/avatar.jpg", payload.fotoUrl)
        assertEquals("Recrutadora", payload.role)
        assertEquals("Ouro", payload.level)
        assertEquals("Ativa", payload.status)
        coVerify(exactly = 1) {
            api.getProfileData(WorkerProfileRequest(action = "getProfileData", idToken = "jwt-123"))
        }
    }

    @Test
    fun `fetchProfile ignores non-http photo URL and blank nome`() = runTest {
        coEvery { api.getProfileData(any()) } returns WorkerProfileResponse(
            success = true,
            data = WorkerProfileData(
                nome = "   ",
                foto = "ftp://invalid.url/avatar.png"
            )
        )

        val result = dataSource.fetchProfile("jwt-123")

        assertTrue(result.isSuccess)
        val payload = result.getOrThrow()
        assertNull(payload.nome)
        assertNull(payload.fotoUrl)
    }

    @Test
    fun `fetchProfile returns failure when success is false or network fails`() = runTest {
        coEvery { api.getProfileData(any()) } returns WorkerProfileResponse(success = false, data = null)
        assertTrue(dataSource.fetchProfile("jwt-123").isFailure)

        coEvery { api.getProfileData(any()) } throws IOException("timeout")
        assertTrue(dataSource.fetchProfile("jwt-123").isFailure)
    }
}
