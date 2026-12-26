package br.com.fpagency.fpedit.data.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import br.com.fpagency.fpedit.core.hardware.HardwareAccelerationManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ThumbnailRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val hardwareAccelerationManager: HardwareAccelerationManager
) {
    private class PooledRetriever(val retriever: MediaMetadataRetriever) {
        val mutex = Mutex()
    }

    private val maxMemory = (Runtime.getRuntime().maxMemory() / 1024).toInt()
    private val cacheSize = (maxMemory / 8).coerceAtLeast(1024)

    private val memoryCache = object : LruCache<String, Bitmap>(cacheSize) {
        override fun sizeOf(key: String, bitmap: Bitmap): Int {
            return bitmap.byteCount / 1024
        }
    }

    private val poolMutex = Mutex()
    private val retrieverPool = object : LruCache<String, PooledRetriever>(4) {
        override fun entryRemoved(
            evicted: Boolean,
            key: String,
            oldValue: PooledRetriever,
            newValue: PooledRetriever?
        ) {
            if (oldValue !== newValue) {
                runCatching { oldValue.retriever.release() }
            }
        }
    }

    private val decodeSemaphore: Semaphore by lazy {
        Semaphore(hardwareAccelerationManager.recommendedThumbnailConcurrency().coerceIn(1, 3))
    }

    suspend fun getThumbnail(uriString: String, timeUs: Long): Bitmap? = withContext(Dispatchers.IO) {
        val quantizedUs = (timeUs / 50_000L) * 50_000L
        val cacheKey = "${uriString}_$quantizedUs"
        memoryCache.get(cacheKey)?.let { return@withContext it }

        decodeSemaphore.withPermit {
            memoryCache.get(cacheKey)?.let { return@withPermit it }
            val pooled = obtainRetriever(uriString) ?: return@withPermit null
            val frame = pooled.mutex.withLock {
                try {
                    pooled.retriever.getScaledFrameAtTime(
                        quantizedUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        THUMBNAIL_MAX_EDGE_PX,
                        THUMBNAIL_MAX_EDGE_PX
                    )
                } catch (_: Exception) {
                    null
                }
            }
            if (frame != null) {
                memoryCache.put(cacheKey, frame)
            }
            frame
        }
    }

    private suspend fun obtainRetriever(uriString: String): PooledRetriever? = poolMutex.withLock {
        retrieverPool.get(uriString)?.let { return@withLock it }
        val retriever = MediaMetadataRetriever()
        return@withLock try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "content" || uri.scheme == "file") {
                retriever.setDataSource(context, uri)
            } else {
                try {
                    retriever.setDataSource(context, uri)
                } catch (_: Exception) {
                    retriever.setDataSource(uriString)
                }
            }
            PooledRetriever(retriever).also { retrieverPool.put(uriString, it) }
        } catch (_: Exception) {
            runCatching { retriever.release() }
            null
        }
    }

    fun clearCache() {
        memoryCache.evictAll()
        retrieverPool.evictAll()
    }

    private companion object {
        private const val THUMBNAIL_MAX_EDGE_PX = 180
    }
}
