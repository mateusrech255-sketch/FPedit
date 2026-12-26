package br.com.fpagency.fpedit.data.templates

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.StorageReference
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.text.Normalizer
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class VideoTemplate(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val videoUrl: String,
    val aspectRatio: String = "9:16",
    val clipsCount: Int = 1,
    val durationSeconds: Int = 15,
    val authorName: String = "FP Agency",
    val authorAvatar: String? = null,
    val resolution: String = "1080p",
    val fps: Int = 30,
    val authorUid: String? = null
) {
    val durationFormatted: String
        get() {
            val safeSeconds = durationSeconds.coerceAtLeast(0)
            val minutes = safeSeconds / 60
            val seconds = safeSeconds % 60
            return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
        }

    val aspectRatioFloat: Float
        get() = when (aspectRatio.trim()) {
            "16:9" -> 16f / 9f
            "1:1" -> 1f
            else -> 9f / 16f
        }

    val targetDimensions: Pair<Int, Int>
        get() = when (aspectRatio.trim()) {
            "16:9" -> 1920 to 1080
            "1:1" -> 1080 to 1080
            else -> 1080 to 1920
        }
}

data class PublishTemplateRequest(
    val videoUriString: String,
    val title: String,
    val description: String,
    val category: String,
    val aspectRatio: String,
    val clipsCount: Int,
    val durationSeconds: Int,
    val resolution: String,
    val fps: Int,
    val format: String,
    val authorName: String,
    val authorUid: String,
    val authorAvatar: String? = null
)

sealed interface PublishTemplateState {
    data object Idle : PublishTemplateState
    data class Uploading(val progress: Float) : PublishTemplateState
    data class Success(val template: VideoTemplate) : PublishTemplateState
    data class Error(val message: String) : PublishTemplateState
}

interface TemplatesRepository {
    val templatesUpdates: Flow<Unit>
    suspend fun getTemplates(): Result<List<VideoTemplate>>
    fun publishTemplate(request: PublishTemplateRequest): Flow<PublishTemplateState>
    suspend fun deleteTemplate(templateId: String): Result<Unit>
}

@Singleton
class FirebaseTemplatesRepository @Inject constructor(
    private val firebaseStorage: FirebaseStorage?,
    @param:ApplicationContext private val context: Context
) : TemplatesRepository {

    private val _templatesUpdates = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val templatesUpdates: Flow<Unit> = _templatesUpdates.asSharedFlow()

    override suspend fun getTemplates(): Result<List<VideoTemplate>> = withContext(Dispatchers.IO) {
        val storage = firebaseStorage
            ?: return@withContext Result.failure(
                IllegalStateException("Firebase Storage não inicializado neste build.")
            )

        try {
            val primaryRef = storage.reference.child(TEMPLATES_FOLDER)
            val primaryResult = runCatching { collectVideoItems(primaryRef, maxDepth = 2) }
            val videoItems = primaryResult.getOrNull()?.takeIf { it.isNotEmpty() } ?: run {
                val legacyRef = storage.reference.child(LEGACY_TEMPLATES_FOLDER)
                val legacyResult = runCatching { collectVideoItems(legacyRef, maxDepth = 2) }
                val legacyItems = legacyResult.getOrNull()
                if (!legacyItems.isNullOrEmpty()) {
                    legacyItems
                } else {
                    primaryResult.getOrThrow()
                }
            }
            Log.d(TAG, "Encontrados ${videoItems.size} arquivos de vídeo em $TEMPLATES_FOLDER")

            if (videoItems.isEmpty()) {
                return@withContext Result.success(emptyList())
            }

            val templates = coroutineScope {
                videoItems.map { item ->
                    async {
                        runCatching {
                            val urlDeferred = async { item.downloadUrl.await().toString() }
                            val metadataDeferred = async { item.metadata.await() }
                            val downloadUrl = urlDeferred.await()
                            val metadata = metadataDeferred.await()
                            mapToVideoTemplate(
                                fileName = item.name,
                                fullPath = item.path,
                                downloadUrl = downloadUrl,
                                metadata = metadata
                            )
                        }.onFailure { itemError ->
                            Log.w(TAG, "Falha ao ler metadados/URL de ${item.path}", itemError)
                        }.getOrNull()
                    }
                }.awaitAll().filterNotNull()
            }

            if (templates.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Os modelos foram listados, mas não foi possível abrir os arquivos de vídeo no Storage."
                    )
                )
            }

            Result.success(templates.sortedBy { it.title.lowercase(Locale.ROOT) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is StorageException) {
                Log.e(
                    TAG,
                    "StorageException ao listar $TEMPLATES_FOLDER: errorCode=${e.errorCode}, http=${e.httpResultCode}, msg=${e.message}",
                    e
                )
            } else {
                Log.e(TAG, "Erro ao listar $TEMPLATES_FOLDER: ${e.message}", e)
            }
            Result.failure(IllegalStateException(mapStorageError(e), e))
        }
    }

    override suspend fun deleteTemplate(templateId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val storage = firebaseStorage
            ?: return@withContext Result.failure(
                IllegalStateException("Firebase Storage não inicializado neste build.")
            )

        try {
            val fileRef = storage.reference.child(templateId)
            fileRef.delete().await()
            _templatesUpdates.tryEmit(Unit)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is StorageException) {
                Log.e(
                    TAG,
                    "StorageException ao excluir $templateId: errorCode=${e.errorCode}, http=${e.httpResultCode}, msg=${e.message}",
                    e
                )
            } else {
                Log.e(TAG, "Erro ao excluir modelo $templateId: ${e.message}", e)
            }
            Result.failure(IllegalStateException(mapStorageError(e), e))
        }
    }

    override fun publishTemplate(request: PublishTemplateRequest): Flow<PublishTemplateState> = callbackFlow {
        val storage = firebaseStorage
        if (storage == null) {
            trySend(PublishTemplateState.Error("Firebase Storage não inicializado neste build."))
            close()
            return@callbackFlow
        }

        val cleanTitle = request.title.trim().take(80)
        if (cleanTitle.isEmpty()) {
            trySend(PublishTemplateState.Error("Informe um título para publicar o modelo."))
            close()
            return@callbackFlow
        }

        val extension = resolveUploadExtension(request.format, request.videoUriString)
        if (extension == null) {
            trySend(
                PublishTemplateState.Error(
                    "Formato MKV não é compatível com modelos online. Exporte em MP4 ou MOV para publicar."
                )
            )
            close()
            return@callbackFlow
        }

        val videoUri = resolveVideoUri(request.videoUriString)
        val fileSizeBytes = resolveVideoSizeBytes(videoUri)
        if (fileSizeBytes != null && fileSizeBytes > MAX_TEMPLATE_FILE_BYTES) {
            trySend(
                PublishTemplateState.Error(
                    "O vídeo exportado excede o limite de 120 MB para publicação como modelo."
                )
            )
            close()
            return@callbackFlow
        }

        val fileName = "${slugifyTitle(cleanTitle)}-${System.currentTimeMillis()}.$extension"
        val storagePath = "$TEMPLATES_FOLDER/$fileName"
        val fileRef = storage.reference.child(storagePath)

        val categorySlug = toCategorySlug(request.category)
        val normalizedCategory = normalizeCategory(categorySlug)
        val normalizedAspectRatio = when (request.aspectRatio.trim()) {
            "16:9", "1:1", "9:16" -> request.aspectRatio.trim()
            else -> "9:16"
        }
        val clipsCount = request.clipsCount.coerceAtLeast(1)
        val durationSeconds = request.durationSeconds.coerceAtLeast(1)
        val fps = request.fps.coerceIn(24, 144)
        val resolution = request.resolution.trim().ifBlank { "1080p" }
        val cleanDescription = request.description.trim().take(240)
        val cleanAuthorName = request.authorName.trim().ifBlank { "Recrutador FP Agency" }
        val mimeType = when (extension) {
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            else -> "video/mp4"
        }

        val metadataBuilder = StorageMetadata.Builder()
            .setContentType(mimeType)
            .setCustomMetadata("title", cleanTitle)
            .setCustomMetadata("category", categorySlug)
            .setCustomMetadata("aspectRatio", normalizedAspectRatio)
            .setCustomMetadata("clipsCount", clipsCount.toString())
            .setCustomMetadata("durationSeconds", durationSeconds.toString())
            .setCustomMetadata("description", cleanDescription)
            .setCustomMetadata("resolution", resolution)
            .setCustomMetadata("fps", fps.toString())
            .setCustomMetadata("authorName", cleanAuthorName)
            .setCustomMetadata("authorUid", request.authorUid)
            .setCustomMetadata("source", "fpedit-android")

        val cleanAvatar = request.authorAvatar?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) }
        if (cleanAvatar != null) {
            metadataBuilder.setCustomMetadata("authorAvatar", cleanAvatar)
        }

        trySend(PublishTemplateState.Uploading(0f))
        val uploadTask = fileRef.putFile(videoUri, metadataBuilder.build())

        uploadTask
            .addOnProgressListener { snapshot ->
                val total = snapshot.totalByteCount
                val progress = if (total > 0L) {
                    (snapshot.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0f, 0.99f)
                } else {
                    0f
                }
                trySend(PublishTemplateState.Uploading(progress))
            }
            .addOnSuccessListener {
                launch {
                    try {
                        val downloadUrl = fileRef.downloadUrl.await().toString()
                        val publishedTemplate = VideoTemplate(
                            id = fileRef.path,
                            title = cleanTitle,
                            description = cleanDescription,
                            category = normalizedCategory,
                            videoUrl = downloadUrl,
                            aspectRatio = normalizedAspectRatio,
                            clipsCount = clipsCount,
                            durationSeconds = durationSeconds,
                            authorName = cleanAuthorName,
                            authorAvatar = cleanAvatar,
                            resolution = resolution,
                            fps = fps
                        )
                        _templatesUpdates.tryEmit(Unit)
                        trySend(PublishTemplateState.Success(publishedTemplate))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Erro ao obter URL após upload do modelo $storagePath", e)
                        trySend(PublishTemplateState.Error(mapStorageError(e)))
                    } finally {
                        close()
                    }
                }
            }
            .addOnFailureListener { error ->
                if (error is StorageException) {
                    Log.e(
                        TAG,
                        "StorageException ao publicar $storagePath: errorCode=${error.errorCode}, http=${error.httpResultCode}, msg=${error.message}",
                        error
                    )
                } else {
                    Log.e(TAG, "Erro ao publicar modelo $storagePath: ${error.message}", error)
                }
                trySend(PublishTemplateState.Error(mapStorageError(error)))
                close()
            }

        awaitClose {
            if (uploadTask.isInProgress) {
                uploadTask.cancel()
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun resolveVideoUri(uriString: String): Uri {
        val parsed = Uri.parse(uriString)
        return if (parsed.scheme.isNullOrBlank()) {
            Uri.fromFile(File(uriString))
        } else {
            parsed
        }
    }

    private fun resolveVideoSizeBytes(uri: Uri): Long? {
        if (uri.scheme == "file") {
            val path = uri.path ?: return null
            val file = File(path)
            return if (file.exists()) file.length() else null
        }
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.length.takeIf { it >= 0L }
            } ?: context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private suspend fun collectVideoItems(
        folderRef: StorageReference,
        maxDepth: Int
    ): List<StorageReference> {
        val listResult = folderRef.listAll().await()
        val directVideos = listResult.items.filter { isSupportedVideoFile(it.name) }
        if (maxDepth <= 0 || listResult.prefixes.isEmpty()) {
            return directVideos
        }
        val nestedVideos = coroutineScope {
            listResult.prefixes.map { subFolder ->
                async {
                    runCatching {
                        collectVideoItems(subFolder, maxDepth - 1)
                    }.onFailure { subError ->
                        Log.w(TAG, "Falha ao listar subpasta ${subFolder.path}", subError)
                    }.getOrDefault(emptyList())
                }
            }.awaitAll().flatten()
        }
        return directVideos + nestedVideos
    }

    private fun mapToVideoTemplate(
        fileName: String,
        fullPath: String,
        downloadUrl: String,
        metadata: StorageMetadata
    ): VideoTemplate {
        val fallbackTitle = fileName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .ifEmpty { "Modelo FPEdit" }

        val title = metadata.customString("title") ?: fallbackTitle
        val description = metadata.customString("description").orEmpty()
        val category = normalizeCategory(metadata.customString("category"))
        val rawAspect = metadata.customString("aspectRatio") ?: "9:16"
        val aspectRatio = when (rawAspect) {
            "9:16", "16:9", "1:1" -> rawAspect
            else -> "9:16"
        }
        val clipsCount = metadata.customInt("clipsCount")?.coerceAtLeast(1) ?: 1
        val durationSeconds = metadata.customInt("durationSeconds")?.coerceAtLeast(1) ?: 15
        val authorName = metadata.customString("authorName") ?: "FP Agency"
        val authorAvatar = metadata.customString("authorAvatar")
            ?.takeIf { it.startsWith("http", ignoreCase = true) }
        val authorUid = metadata.customString("authorUid")
        val resolution = metadata.customString("resolution") ?: "1080p"
        val fps = metadata.customInt("fps")?.coerceIn(24, 60) ?: 30

        return VideoTemplate(
            id = fullPath,
            title = title,
            description = description,
            category = category,
            videoUrl = downloadUrl,
            aspectRatio = aspectRatio,
            clipsCount = clipsCount,
            durationSeconds = durationSeconds,
            authorName = authorName,
            authorAvatar = authorAvatar,
            resolution = resolution,
            fps = fps,
            authorUid = authorUid
        )
    }

    private fun StorageMetadata.customString(key: String): String? =
        getCustomMetadata(key)?.trim()?.takeIf { it.isNotBlank() }

    private fun StorageMetadata.customInt(key: String): Int? =
        getCustomMetadata(key)?.trim()?.toIntOrNull()

    companion object {
        private const val TAG = "TemplatesRepository"
        const val STORAGE_BUCKET_URL = "gs://fp-agency---recrutador.firebasestorage.app"
        const val TEMPLATES_FOLDER = "vídeos-modelos"
        const val LEGACY_TEMPLATES_FOLDER = "videos_modelos"
        const val MAX_TEMPLATE_FILE_BYTES = 120L * 1024L * 1024L
        private val SUPPORTED_EXTENSIONS = setOf("mp4", "webm", "mov", "m4v")

        private val CATEGORY_SLUG_MAP = mapOf(
            "kwai-cut" to "Kwai Cut",
            "narrastars" to "Narrastars",
            "reels-tiktok" to "Reels & TikTok",
            "transicoes-beat" to "Beat & Transições",
            "legendas-ia" to "Legendas Dinâmicas",
            "ganchos-virais" to "Ganchos de Retenção"
        )

        private val DISPLAY_TO_CATEGORY_SLUG = CATEGORY_SLUG_MAP.entries.associate { (slug, display) ->
            display.lowercase(Locale.ROOT) to slug
        }

        fun normalizeCategory(rawCategory: String?): String {
            val trimmed = rawCategory?.trim().orEmpty()
            if (trimmed.isEmpty()) return "Reels & TikTok"
            return CATEGORY_SLUG_MAP[trimmed.lowercase(Locale.ROOT)] ?: trimmed
        }

        fun toCategorySlug(category: String): String {
            val trimmed = category.trim()
            if (trimmed.isEmpty()) return "kwai-cut"
            val lower = trimmed.lowercase(Locale.ROOT)
            if (CATEGORY_SLUG_MAP.containsKey(lower)) return lower
            return DISPLAY_TO_CATEGORY_SLUG[lower] ?: "reels-tiktok"
        }

        fun resolveUploadExtension(format: String, uriString: String): String? {
            val cleanFormat = format.trim().lowercase(Locale.ROOT)
            if (cleanFormat == "mkv") return null
            if (cleanFormat in SUPPORTED_EXTENSIONS) return cleanFormat
            val fromUri = uriString.substringBefore('?').substringAfterLast('.', "").lowercase(Locale.ROOT)
            return fromUri.takeIf { it in SUPPORTED_EXTENSIONS } ?: "mp4"
        }

        fun slugifyTitle(title: String): String {
            val normalized = Normalizer.normalize(title.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            val slug = normalized
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
            return slug.ifEmpty { "modelo-fpedit" }.take(50)
        }

        fun isSupportedVideoFile(fileName: String): Boolean {
            val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            return ext in SUPPORTED_EXTENSIONS
        }

        fun mapStorageError(error: Exception): String {
            return when (error) {
                is StorageException -> mapStorageErrorCode(error.errorCode, error.httpResultCode)
                is FirebaseNetworkException, is IOException ->
                    "Sem conexão com a internet para carregar os modelos. Verifique sua rede e tente novamente."
                else ->
                    "Não foi possível carregar os modelos agora. Tente novamente em instantes."
            }
        }

        fun mapStorageErrorCode(errorCode: Int, httpResultCode: Int = 0): String {
            return when (errorCode) {
                StorageException.ERROR_NOT_AUTHENTICATED ->
                    "Sua sessão expirou. Faça login novamente para acessar os modelos."
                StorageException.ERROR_NOT_AUTHORIZED ->
                    "Sem permissão no Firebase Storage para acessar a pasta $TEMPLATES_FOLDER (HTTP $httpResultCode)."
                StorageException.ERROR_OBJECT_NOT_FOUND ->
                    "A pasta $TEMPLATES_FOLDER não foi encontrada no Firebase Storage."
                StorageException.ERROR_BUCKET_NOT_FOUND,
                StorageException.ERROR_PROJECT_NOT_FOUND ->
                    "Bucket do Firebase Storage não encontrado ou mal configurado."
                StorageException.ERROR_QUOTA_EXCEEDED ->
                    "Cota do Firebase Storage excedida temporariamente."
                StorageException.ERROR_RETRY_LIMIT_EXCEEDED ->
                    "Tempo limite esgotado ao conectar ao Firebase Storage. Verifique sua conexão."
                else ->
                    "Erro ao acessar o Storage (código $errorCode, HTTP $httpResultCode)."
            }
        }
    }
}
