package br.com.fpagency.fpedit.data.assets

import android.content.Context
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.domain.assets.CloudAssetRuntimeRegistry
import br.com.fpagency.fpedit.domain.assets.CloudCreativeAsset
import br.com.fpagency.fpedit.domain.assets.CloudEffectPayload
import br.com.fpagency.fpedit.domain.assets.CloudFilterPayload
import br.com.fpagency.fpedit.domain.assets.CloudStickerPayload
import br.com.fpagency.fpedit.domain.assets.CloudTextStylePayload
import br.com.fpagency.fpedit.domain.assets.CloudTransitionPayload
import br.com.fpagency.fpedit.domain.assets.CreativeAssetType
import br.com.fpagency.fpedit.domain.assets.DefaultCloudAssetsSeed
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

class ProAssetRequiredException(
    val assetName: String,
    override val message: String = "\"$assetName\" é exclusivo para assinantes FPedit PRO."
) : Exception(message)

interface CloudAssetsRepository {
    val assetsFlow: StateFlow<List<CloudCreativeAsset>>
    val downloadingIds: StateFlow<Set<String>>
    val isSyncingCatalog: StateFlow<Boolean>

    suspend fun warmUpInstalledAssets()
    suspend fun syncCatalog(force: Boolean = false): Result<List<CloudCreativeAsset>>
    suspend fun downloadAsset(assetId: String): Result<CloudCreativeAsset>
    suspend fun getStorageSummary(): Pair<Int, Long>
    suspend fun clearDownloadedAssets()
}

@Singleton
class CloudAssetsRepositoryImpl internal constructor(
    private val api: CloudAssetsApi,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val stickerGraphicGenerator: StickerGraphicGenerator,
    private val assetsRootDir: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : CloudAssetsRepository {

    @Inject
    constructor(
        api: CloudAssetsApi,
        userPreferencesRepository: UserPreferencesRepository,
        stickerGraphicGenerator: StickerGraphicGenerator,
        @ApplicationContext context: Context
    ) : this(
        api = api,
        userPreferencesRepository = userPreferencesRepository,
        stickerGraphicGenerator = stickerGraphicGenerator,
        assetsRootDir = File(context.filesDir, "fpedit_assets"),
        ioDispatcher = Dispatchers.IO
    )

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val catalogFile: File
        get() = File(assetsRootDir, "catalog.json")

    private val etagFile: File
        get() = File(assetsRootDir, "catalog_etag.txt")

    private val _assetsFlow = MutableStateFlow<List<CloudCreativeAsset>>(emptyList())
    override val assetsFlow: StateFlow<List<CloudCreativeAsset>> = _assetsFlow.asStateFlow()

    private val _downloadingIds = MutableStateFlow<Set<String>>(emptySet())
    override val downloadingIds: StateFlow<Set<String>> = _downloadingIds.asStateFlow()

    private val _isSyncingCatalog = MutableStateFlow(false)
    override val isSyncingCatalog: StateFlow<Boolean> = _isSyncingCatalog.asStateFlow()

    override suspend fun warmUpInstalledAssets() = withContext(ioDispatcher) {
        val loadedCatalog = readCachedCatalogOrSeed()
        val hydrated = loadedCatalog.map { hydrateAndRegisterIfInstalled(it) }
        _assetsFlow.value = hydrated
    }

    override suspend fun syncCatalog(force: Boolean): Result<List<CloudCreativeAsset>> = withContext(ioDispatcher) {
        _isSyncingCatalog.value = true
        try {
            val savedEtag = if (!force && etagFile.exists()) {
                runCatching { etagFile.readText().trim().ifBlank { null } }.getOrNull()
            } else {
                null
            }
            val response = api.getCatalog(type = "all", ifNoneMatch = savedEtag)
            val catalogItems: List<CloudCreativeAsset> = when {
                response.code() == 304 -> readCachedCatalogOrSeed()
                response.isSuccessful -> {
                    val body = response.body()
                    val mapped = body?.assets.orEmpty().map { it.toDomain() }
                    if (mapped.isNotEmpty()) {
                        writeCatalogCache(mapped, response.headers()["ETag"])
                        mapped
                    } else {
                        readCachedCatalogOrSeed()
                    }
                }
                else -> readCachedCatalogOrSeed()
            }
            val hydrated = catalogItems.map { hydrateAndRegisterIfInstalled(it) }
            _assetsFlow.value = hydrated
            Result.success(hydrated)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            val fallback = readCachedCatalogOrSeed().map { hydrateAndRegisterIfInstalled(it) }
            _assetsFlow.value = fallback
            Result.success(fallback)
        } finally {
            _isSyncingCatalog.value = false
        }
    }

    override suspend fun downloadAsset(assetId: String): Result<CloudCreativeAsset> = withContext(ioDispatcher) {
        val currentList = _assetsFlow.value.ifEmpty {
            val seed = readCachedCatalogOrSeed().map { hydrateAndRegisterIfInstalled(it) }
            _assetsFlow.value = seed
            seed
        }
        val target = currentList.firstOrNull { it.id == assetId }
            ?: return@withContext Result.failure(IllegalArgumentException("Asset não encontrado: $assetId"))

        if (target.isPro) {
            val hasPaid = runCatching {
                userPreferencesRepository.hasActivePaidSubscription()
            }.getOrDefault(false)
            if (!hasPaid) {
                return@withContext Result.failure(ProAssetRequiredException(target.name))
            }
        }

        if (target.isDownloaded && !target.localBundlePath.isNullOrBlank() && File(target.localBundlePath).exists()) {
            registerBundleFromDisk(target, File(target.localBundlePath), target.localExtraFilePath?.let(::File))
            return@withContext Result.success(target)
        }

        _downloadingIds.update { it + assetId }
        try {
            val typeDir = File(assetsRootDir, target.type)
            val assetDir = File(typeDir, target.id)
            val versionDir = File(assetDir, "v${target.version}")
            versionDir.mkdirs()

            val bundleBytes = fetchBundleBytesWithFallback(target)
                .getOrElse { return@withContext Result.failure(it) }

            target.sha256?.takeIf { it.isNotBlank() }?.let { expectedSha ->
                val actualSha = sha256Hex(bundleBytes)
                if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                    return@withContext Result.failure(
                        IllegalStateException("Verificação de integridade (SHA-256) falhou para ${target.name}.")
                    )
                }
            }

            val bundleFile = File(versionDir, "bundle.json")
            writeFileAtomically(bundleFile, bundleBytes)

            val extraFile = downloadOrRasterizeExtraFile(target, bundleBytes.decodeToString(), versionDir)

            // Limpa versões antigas do mesmo asset
            assetDir.listFiles()?.forEach { sibling ->
                if (sibling.isDirectory && sibling.name.startsWith("v") && sibling.name != versionDir.name) {
                    sibling.deleteRecursively()
                }
            }

            registerBundleFromDisk(target, bundleFile, extraFile)

            val updatedAsset = target.copy(
                isDownloaded = true,
                sizeBytes = maxOf(target.sizeBytes, bundleFile.length() + (extraFile?.length() ?: 0L)),
                localBundlePath = bundleFile.absolutePath,
                localExtraFilePath = extraFile?.absolutePath
            )
            _assetsFlow.update { list ->
                list.map { if (it.id == updatedAsset.id) updatedAsset else it }
            }
            Result.success(updatedAsset)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _downloadingIds.update { it - assetId }
        }
    }

    override suspend fun getStorageSummary(): Pair<Int, Long> = withContext(ioDispatcher) {
        if (!assetsRootDir.exists()) return@withContext 0 to 0L
        var count = 0
        var totalBytes = 0L
        CreativeAssetType.entries.forEach { assetType ->
            val typeDir = File(assetsRootDir, assetType.apiValue)
            typeDir.listFiles()?.filter { it.isDirectory }?.forEach { assetDir ->
                val hasBundle = assetDir.walkTopDown().any { it.isFile && it.name == "bundle.json" }
                if (hasBundle) count++
                totalBytes += assetDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            }
        }
        count to totalBytes
    }

    override suspend fun clearDownloadedAssets() = withContext(ioDispatcher) {
        CreativeAssetType.entries.forEach { assetType ->
            val typeDir = File(assetsRootDir, assetType.apiValue)
            if (typeDir.exists()) {
                typeDir.deleteRecursively()
            }
        }
        CloudAssetRuntimeRegistry.clearAll()
        _assetsFlow.update { list ->
            list.map {
                it.copy(
                    isDownloaded = false,
                    localBundlePath = null,
                    localExtraFilePath = null
                )
            }
        }
    }

    private suspend fun fetchBundleBytesWithFallback(target: CloudCreativeAsset): Result<ByteArray> {
        return try {
            val response = api.downloadBundle(target.id)
            when {
                response.isSuccessful -> {
                    val bytes = response.body()?.bytes()
                        ?: return Result.failure(IllegalStateException("Pacote vazio recebido para ${target.name}."))
                    Result.success(bytes)
                }
                response.code() == 403 -> {
                    Result.failure(ProAssetRequiredException(target.name))
                }
                response.code() == 404 -> {
                    val seedJson = DefaultCloudAssetsSeed.bundleJsonFor(target.id)
                        ?: return Result.failure(IllegalStateException("Asset ${target.id} não encontrado no servidor."))
                    Result.success(seedJson.encodeToByteArray())
                }
                else -> {
                    Result.failure(IllegalStateException("Erro ao baixar ${target.name} (HTTP ${response.code()})."))
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val seedJson = DefaultCloudAssetsSeed.bundleJsonFor(target.id)
            if (seedJson != null) {
                Result.success(seedJson.encodeToByteArray())
            } else {
                Result.failure(e)
            }
        }
    }

    private suspend fun downloadOrRasterizeExtraFile(
        target: CloudCreativeAsset,
        bundleJson: String,
        versionDir: File
    ): File? {
        if (!target.extraFileUrl.isNullOrBlank()) {
            val safeName = target.extraFileName?.replace(Regex("[^A-Za-z0-9_.-]"), "_") ?: "extra.bin"
            val extraFile = File(versionDir, safeName)
            val downloaded = runCatching {
                val resp = api.downloadExtraFile(target.id)
                if (resp.isSuccessful) {
                    val bytes = resp.body()?.bytes()
                    if (bytes != null && bytes.isNotEmpty()) {
                        writeFileAtomically(extraFile, bytes)
                        true
                    } else false
                } else false
            }.getOrDefault(false)
            if (downloaded && extraFile.exists()) return extraFile
        }

        if (target.assetType == CreativeAssetType.STICKER) {
            val payload = runCatching { json.decodeFromString<CloudStickerPayload>(bundleJson) }.getOrNull()
            if (payload != null && payload.kind.equals("graphic", ignoreCase = true)) {
                val pngFile = File(versionDir, "sticker.png")
                val ok = stickerGraphicGenerator.generatePng(payload.template, payload, pngFile)
                if (ok && pngFile.exists()) return pngFile
            }
        }
        return null
    }

    private fun hydrateAndRegisterIfInstalled(asset: CloudCreativeAsset): CloudCreativeAsset {
        val versionDir = File(assetsRootDir, "${asset.type}/${asset.id}/v${asset.version}")
        val bundleFile = File(versionDir, "bundle.json")
        if (!bundleFile.exists()) {
            return asset.copy(isDownloaded = false, localBundlePath = null, localExtraFilePath = null)
        }
        val extraFile = findExtraFile(versionDir, asset.extraFileName)
        registerBundleFromDisk(asset, bundleFile, extraFile)
        return asset.copy(
            isDownloaded = true,
            localBundlePath = bundleFile.absolutePath,
            localExtraFilePath = extraFile?.absolutePath
        )
    }

    private fun findExtraFile(versionDir: File, preferredName: String?): File? {
        if (!preferredName.isNullOrBlank()) {
            val candidate = File(versionDir, preferredName)
            if (candidate.exists()) return candidate
        }
        val stickerPng = File(versionDir, "sticker.png")
        if (stickerPng.exists()) return stickerPng
        return versionDir.listFiles()?.firstOrNull {
            it.isFile && it.name != "bundle.json" && !it.name.endsWith(".tmp")
        }
    }

    private fun registerBundleFromDisk(asset: CloudCreativeAsset, bundleFile: File, extraFile: File?) {
        val raw = runCatching { bundleFile.readText() }.getOrNull() ?: return
        when (asset.assetType) {
            CreativeAssetType.FILTER -> {
                runCatching { json.decodeFromString<CloudFilterPayload>(raw) }
                    .getOrNull()?.let { CloudAssetRuntimeRegistry.registerFilter(asset.id, it) }
            }
            CreativeAssetType.EFFECT -> {
                runCatching { json.decodeFromString<CloudEffectPayload>(raw) }
                    .getOrNull()?.let { CloudAssetRuntimeRegistry.registerEffect(asset.id, it) }
            }
            CreativeAssetType.TRANSITION -> {
                runCatching { json.decodeFromString<CloudTransitionPayload>(raw) }
                    .getOrNull()?.let { CloudAssetRuntimeRegistry.registerTransition(asset.id, it) }
            }
            CreativeAssetType.TEXT_STYLE -> {
                runCatching { json.decodeFromString<CloudTextStylePayload>(raw) }
                    .getOrNull()?.let { CloudAssetRuntimeRegistry.registerTextStyle(asset.id, it) }
                if (extraFile != null && extraFile.exists() &&
                    (extraFile.name.endsWith(".ttf", true) || extraFile.name.endsWith(".otf", true))
                ) {
                    CloudAssetRuntimeRegistry.registerFontFile(asset.id, extraFile.absolutePath)
                }
            }
            CreativeAssetType.STICKER -> {
                runCatching { json.decodeFromString<CloudStickerPayload>(raw) }
                    .getOrNull()?.let { CloudAssetRuntimeRegistry.registerSticker(asset.id, it) }
            }
            null -> Unit
        }
    }

    private fun readCachedCatalogOrSeed(): List<CloudCreativeAsset> {
        if (catalogFile.exists()) {
            val cached = runCatching {
                json.decodeFromString<List<CloudCreativeAsset>>(catalogFile.readText())
            }.getOrNull()
            if (!cached.isNullOrEmpty()) return cached
        }
        return DefaultCloudAssetsSeed.catalog
    }

    private fun writeCatalogCache(items: List<CloudCreativeAsset>, etag: String?) {
        runCatching {
            assetsRootDir.mkdirs()
            writeFileAtomically(catalogFile, json.encodeToString(items).encodeToByteArray())
            if (!etag.isNullOrBlank()) {
                writeFileAtomically(etagFile, etag.encodeToByteArray())
            }
        }
    }

    private fun writeFileAtomically(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            target.writeBytes(bytes)
            tmp.delete()
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
