package br.com.fpagency.fpedit.di

import android.content.Context
import br.com.fpagency.fpedit.core.hardware.HardwareAccelerationManager
import br.com.fpagency.fpedit.core.media.Media3PlayerControllerImpl
import br.com.fpagency.fpedit.core.media.MediaPlayerController
import br.com.fpagency.fpedit.data.media.AndroidSpeechTranscriber
import br.com.fpagency.fpedit.data.media.AndroidVideoToAudioConverter
import br.com.fpagency.fpedit.data.media.MediaInspector
import br.com.fpagency.fpedit.data.media.SpeechTranscriber
import br.com.fpagency.fpedit.data.media.ThumbnailRepository
import br.com.fpagency.fpedit.data.media.VideoToAudioConverter
import br.com.fpagency.fpedit.domain.timeline.TimelineEngine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object MediaModule {

    @Provides
    @Singleton
    fun provideMediaPlayerController(
        @ApplicationContext context: Context
    ): MediaPlayerController = Media3PlayerControllerImpl(context)

    @Provides
    @Singleton
    fun provideMediaInspector(
        @ApplicationContext context: Context
    ): MediaInspector = MediaInspector(context)

    @Provides
    @Singleton
    fun provideThumbnailRepository(
        @ApplicationContext context: Context,
        hardwareAccelerationManager: HardwareAccelerationManager
    ): ThumbnailRepository = ThumbnailRepository(context, hardwareAccelerationManager)

    @Provides
    @Singleton
    fun provideTimelineEngine(): TimelineEngine = TimelineEngine()

    @Provides
    @Singleton
    fun provideSpeechTranscriber(
        @ApplicationContext context: Context,
        hardwareAccelerationManager: HardwareAccelerationManager
    ): SpeechTranscriber = AndroidSpeechTranscriber(context, hardwareAccelerationManager)

    @Provides
    @Singleton
    fun provideVideoToAudioConverter(
        @ApplicationContext context: Context,
        hardwareAccelerationManager: HardwareAccelerationManager
    ): VideoToAudioConverter = AndroidVideoToAudioConverter(context, hardwareAccelerationManager)
}
