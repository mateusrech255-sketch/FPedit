package br.com.fpagency.fpedit.data.templates

import android.content.Context
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.storage.StorageException
import io.mockk.mockk
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class TemplatesRepositoryTest {

    private val context: Context = mockk(relaxed = true)

    @Test
    fun `getTemplates returns failure when FirebaseStorage is null`() = runTest {
        val repository = FirebaseTemplatesRepository(firebaseStorage = null, context = context)
        val result = repository.getTemplates()

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("não inicializado") == true)
    }

    @Test
    fun `publishTemplate emits Error when FirebaseStorage is null or title blank or mkv`() = runTest {
        val nullRepo = FirebaseTemplatesRepository(firebaseStorage = null, context = context)
        val baseRequest = PublishTemplateRequest(
            videoUriString = "content://media/external/video/media/1",
            title = "Corte Rápido",
            description = "Teste",
            category = "Kwai Cut",
            aspectRatio = "9:16",
            clipsCount = 3,
            durationSeconds = 15,
            resolution = "1080p",
            fps = 30,
            format = "mp4",
            authorName = "FP",
            authorUid = "uid-1"
        )

        val nullStates = nullRepo.publishTemplate(baseRequest).toList()
        assertTrue(nullStates.first() is PublishTemplateState.Error)

        val repoWithStorage = FirebaseTemplatesRepository(
            firebaseStorage = mockk(relaxed = true),
            context = context
        )
        val blankTitleStates = repoWithStorage.publishTemplate(baseRequest.copy(title = "   ")).toList()
        assertTrue(blankTitleStates.first() is PublishTemplateState.Error)

        val mkvStates = repoWithStorage.publishTemplate(baseRequest.copy(format = "mkv")).toList()
        val mkvError = mkvStates.first() as PublishTemplateState.Error
        assertTrue(mkvError.message.contains("MKV"))
    }

    @Test
    fun `isSupportedVideoFile accepts mp4 webm mov m4v case-insensitively and rejects others`() {
        assertTrue(FirebaseTemplatesRepository.isSupportedVideoFile("gancho.mp4"))
        assertTrue(FirebaseTemplatesRepository.isSupportedVideoFile("CLIP.MOV"))
        assertTrue(FirebaseTemplatesRepository.isSupportedVideoFile("story.webm"))
        assertTrue(FirebaseTemplatesRepository.isSupportedVideoFile("extra.M4V"))
        assertFalse(FirebaseTemplatesRepository.isSupportedVideoFile("catalogo-info.json"))
        assertFalse(FirebaseTemplatesRepository.isSupportedVideoFile("thumb.png"))
        assertFalse(FirebaseTemplatesRepository.isSupportedVideoFile("sem_extensao"))
    }

    @Test
    fun `normalizeCategory and toCategorySlug convert bidirectionally`() {
        assertEquals("Kwai Cut", FirebaseTemplatesRepository.normalizeCategory("kwai-cut"))
        assertEquals("Narrastars", FirebaseTemplatesRepository.normalizeCategory("narrastars"))
        assertEquals("Reels & TikTok", FirebaseTemplatesRepository.normalizeCategory("reels-tiktok"))
        assertEquals("Beat & Transições", FirebaseTemplatesRepository.normalizeCategory("transicoes-beat"))
        assertEquals("Legendas Dinâmicas", FirebaseTemplatesRepository.normalizeCategory("legendas-ia"))
        assertEquals("Ganchos de Retenção", FirebaseTemplatesRepository.normalizeCategory("ganchos-virais"))
        assertEquals("Kwai Cut", FirebaseTemplatesRepository.normalizeCategory("Kwai Cut"))
        assertEquals("Reels & TikTok", FirebaseTemplatesRepository.normalizeCategory(null))
        assertEquals("Reels & TikTok", FirebaseTemplatesRepository.normalizeCategory("   "))

        assertEquals("kwai-cut", FirebaseTemplatesRepository.toCategorySlug("Kwai Cut"))
        assertEquals("narrastars", FirebaseTemplatesRepository.toCategorySlug("Narrastars"))
        assertEquals("transicoes-beat", FirebaseTemplatesRepository.toCategorySlug("Beat & Transições"))
        assertEquals("legendas-ia", FirebaseTemplatesRepository.toCategorySlug("Legendas Dinâmicas"))
        assertEquals("ganchos-virais", FirebaseTemplatesRepository.toCategorySlug("Ganchos de Retenção"))
        assertEquals("reels-tiktok", FirebaseTemplatesRepository.toCategorySlug("Reels & TikTok"))
    }

    @Test
    fun `slugifyTitle and resolveUploadExtension handle accented titles and formats`() {
        assertEquals(
            "corte-rapido-kwai-transicao",
            FirebaseTemplatesRepository.slugifyTitle("Corte Rápido Kwai & Transição!")
        )
        assertEquals("mp4", FirebaseTemplatesRepository.resolveUploadExtension("mp4", "content://video/1"))
        assertEquals("mov", FirebaseTemplatesRepository.resolveUploadExtension("MOV", "content://video/1"))
        assertNull(FirebaseTemplatesRepository.resolveUploadExtension("mkv", "content://video/1"))
    }

    @Test
    fun `mapStorageErrorCode returns specific messages for StorageException codes`() {
        val forbidden = FirebaseTemplatesRepository.mapStorageErrorCode(
            StorageException.ERROR_NOT_AUTHORIZED,
            403
        )
        assertTrue(forbidden.contains("vídeos-modelos"))
        assertTrue(forbidden.contains("403"))

        val unauthenticated = FirebaseTemplatesRepository.mapStorageErrorCode(
            StorageException.ERROR_NOT_AUTHENTICATED,
            401
        )
        assertTrue(unauthenticated.contains("login"))

        val notFound = FirebaseTemplatesRepository.mapStorageErrorCode(
            StorageException.ERROR_OBJECT_NOT_FOUND,
            404
        )
        assertTrue(notFound.contains("não foi encontrada"))

        val timeout = FirebaseTemplatesRepository.mapStorageErrorCode(
            StorageException.ERROR_RETRY_LIMIT_EXCEEDED,
            0
        )
        assertTrue(timeout.contains("conexão"))
    }

    @Test
    fun `mapStorageError handles IOException and FirebaseNetworkException`() {
        val ioMsg = FirebaseTemplatesRepository.mapStorageError(IOException("offline"))
        assertTrue(ioMsg.contains("Sem conexão"))

        val netMsg = FirebaseTemplatesRepository.mapStorageError(mockk<FirebaseNetworkException>(relaxed = true))
        assertTrue(netMsg.contains("Sem conexão"))
    }

    @Test
    fun `VideoTemplate formats duration aspect ratio and target dimensions`() {
        val portrait = VideoTemplate(
            id = "1",
            title = "Vertical",
            description = "",
            category = "Kwai Cut",
            videoUrl = "https://example.com/1.mp4",
            aspectRatio = "9:16",
            durationSeconds = 65
        )
        assertEquals("01:05", portrait.durationFormatted)
        assertEquals(9f / 16f, portrait.aspectRatioFloat, 0.001f)
        assertEquals(1080 to 1920, portrait.targetDimensions)

        val landscape = portrait.copy(aspectRatio = "16:9", durationSeconds = 9)
        assertEquals("00:09", landscape.durationFormatted)
        assertEquals(16f / 9f, landscape.aspectRatioFloat, 0.001f)
        assertEquals(1920 to 1080, landscape.targetDimensions)

        val square = portrait.copy(aspectRatio = "1:1")
        assertEquals(1f, square.aspectRatioFloat, 0.001f)
        assertEquals(1080 to 1080, square.targetDimensions)
    }
}
