package br.com.fpagency.fpedit.data.assets

import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.domain.assets.CloudAssetRuntimeRegistry
import br.com.fpagency.fpedit.domain.assets.CloudStickerPayload
import br.com.fpagency.fpedit.domain.assets.CreativeAssetType
import br.com.fpagency.fpedit.domain.assets.DefaultCloudAssetsSeed
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.Response
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class CloudAssetsRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val api: CloudAssetsApi = mockk()
    private val userPreferencesRepository: UserPreferencesRepository = mockk(relaxed = true)
    private val fakeRasterizer = object : StickerGraphicGenerator {
        override fun generatePng(template: String, payload: CloudStickerPayload, outputFile: File): Boolean {
            outputFile.parentFile?.mkdirs()
            outputFile.writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))
            return true
        }
    }

    private lateinit var assetsRoot: File
    private lateinit var repository: CloudAssetsRepositoryImpl

    @Before
    fun setUp() {
        CloudAssetRuntimeRegistry.clearAll()
        assetsRoot = tempFolder.newFolder("fpedit_assets")
        repository = CloudAssetsRepositoryImpl(
            api = api,
            userPreferencesRepository = userPreferencesRepository,
            stickerGraphicGenerator = fakeRasterizer,
            assetsRootDir = assetsRoot,
            ioDispatcher = testDispatcher
        )
    }

    @After
    fun tearDown() {
        CloudAssetRuntimeRegistry.clearAll()
    }

    @Test
    fun `syncCatalog falls back to 26 seed assets when network fails`() = runTest(testDispatcher) {
        coEvery { api.getCatalog(any(), any()) } throws IOException("offline")

        val result = repository.syncCatalog(force = true)

        assertTrue(result.isSuccess)
        val items = result.getOrThrow()
        assertEquals(26, items.size)
        assertEquals(6, items.count { it.assetType == CreativeAssetType.TEXT_STYLE })
        assertEquals(6, items.count { it.assetType == CreativeAssetType.STICKER })
        assertEquals(5, items.count { it.assetType == CreativeAssetType.EFFECT })
        assertEquals(5, items.count { it.assetType == CreativeAssetType.FILTER })
        assertEquals(4, items.count { it.assetType == CreativeAssetType.TRANSITION })
    }

    @Test
    fun `downloadAsset blocks PRO asset for free user`() = runTest(testDispatcher) {
        coEvery { userPreferencesRepository.hasActivePaidSubscription(any()) } returns false
        repository.warmUpInstalledAssets()

        val result = repository.downloadAsset("cloud_filter_cyber_tokyo")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ProAssetRequiredException)
    }

    @Test
    fun `downloadAsset caches free filter bundle and registers in runtime registry`() = runTest(testDispatcher) {
        val bundleJson = DefaultCloudAssetsSeed.bundleJsonFor("cloud_filter_teal_orange")!!
        coEvery { api.downloadBundle("cloud_filter_teal_orange") } returns Response.success(
            bundleJson.toResponseBody("application/json".toMediaType())
        )
        repository.warmUpInstalledAssets()

        val result = repository.downloadAsset("cloud_filter_teal_orange")

        assertTrue(result.isSuccess)
        val asset = result.getOrThrow()
        assertTrue(asset.isDownloaded)
        assertNotNull(asset.localBundlePath)
        assertTrue(File(asset.localBundlePath!!).exists())
        assertNotNull(CloudAssetRuntimeRegistry.getFilter("cloud_filter_teal_orange"))

        val (count, bytes) = repository.getStorageSummary()
        assertEquals(1, count)
        assertTrue(bytes > 0L)
    }

    @Test
    fun `downloadAsset rasterizes graphic sticker and falls back on HTTP 404`() = runTest(testDispatcher) {
        coEvery { api.downloadBundle("cloud_sticker_live_rec") } returns Response.error(
            404,
            """{"error":"Not found"}""".toResponseBody("application/json".toMediaType())
        )
        repository.warmUpInstalledAssets()

        val result = repository.downloadAsset("cloud_sticker_live_rec")

        assertTrue(result.isSuccess)
        val sticker = result.getOrThrow()
        assertTrue(sticker.isDownloaded)
        assertNotNull(sticker.localExtraFilePath)
        assertTrue(File(sticker.localExtraFilePath!!).exists())
        assertNotNull(CloudAssetRuntimeRegistry.getSticker("cloud_sticker_live_rec"))
    }

    @Test
    fun `clearDownloadedAssets wipes disk cache and runtime registry`() = runTest(testDispatcher) {
        val bundleJson = DefaultCloudAssetsSeed.bundleJsonFor("cloud_fx_bass_drop")!!
        coEvery { api.downloadBundle("cloud_fx_bass_drop") } returns Response.success(
            bundleJson.toResponseBody("application/json".toMediaType())
        )
        repository.warmUpInstalledAssets()
        repository.downloadAsset("cloud_fx_bass_drop")
        assertNotNull(CloudAssetRuntimeRegistry.getEffect("cloud_fx_bass_drop"))

        repository.clearDownloadedAssets()

        val (count, bytes) = repository.getStorageSummary()
        assertEquals(0, count)
        assertEquals(0L, bytes)
        assertEquals(null, CloudAssetRuntimeRegistry.getEffect("cloud_fx_bass_drop"))
        assertFalse(repository.assetsFlow.value.any { it.isDownloaded })
    }
}
