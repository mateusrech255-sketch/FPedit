package br.com.fpagency.fpedit

import android.app.Application
import br.com.fpagency.fpedit.core.security.AppCheckInitializer
import br.com.fpagency.fpedit.data.media.SpeechTranscriber
import br.com.fpagency.fpedit.data.media.ThumbnailRepository
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class FPEditApplication : Application(), ImageLoaderFactory {

    @Inject
    lateinit var thumbnailRepository: ThumbnailRepository

    @Inject
    lateinit var speechTranscriber: SpeechTranscriber

    override fun onCreate() {
        super.onCreate()
        AppCheckInitializer.init(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND || level == TRIM_MEMORY_UI_HIDDEN) {
            thumbnailRepository.clearCache()
            speechTranscriber.releaseCachedModels()
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }
}
