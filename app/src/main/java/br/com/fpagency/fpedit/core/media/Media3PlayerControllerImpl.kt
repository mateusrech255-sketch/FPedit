package br.com.fpagency.fpedit.core.media

import android.content.Context
import android.net.Uri
import android.os.Looper
import android.os.SystemClock
import android.view.Choreographer
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import br.com.fpagency.fpedit.data.media.CapCutAudioDspProcessor
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.AudioEnhancementSettings
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import br.com.fpagency.fpedit.domain.timeline.endPositionUs
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@OptIn(UnstableApi::class)
@Singleton
class Media3PlayerControllerImpl @Inject constructor(
    @param:ApplicationContext private val context: Context
) : MediaPlayerController {

    private data class VideoMediaSignature(
        val id: String,
        val uri: String,
        val sourceStartUs: Long,
        val sourceEndUs: Long
    )

    private data class AudioMediaSignature(
        val uri: String,
        val sourceStartUs: Long,
        val sourceEndUs: Long
    )

    private var playerInstance: ExoPlayer? = null
    override val player: Player?
        get() = playerInstance

    private var overlayPlayerInstance: ExoPlayer? = null
    override val overlayPlayer: Player?
        get() = overlayPlayerInstance

    private val mainDspProcessor = CapCutAudioDspProcessor()
    private val overlayDspProcessor = CapCutAudioDspProcessor()
    private var lastMainAppliedGain: Float = Float.NaN
    private var lastMainEnhancement: AudioEnhancementSettings? = null
    private val audioPlayers = mutableMapOf<String, ExoPlayer>()
    private val audioSignatures = mutableMapOf<String, AudioMediaSignature>()
    private val audioDspProcessors = mutableMapOf<String, CapCutAudioDspProcessor>()
    private val lastAudioAppliedGains = mutableMapOf<String, Float>()
    private val lastAudioEnhancements = mutableMapOf<String, AudioEnhancementSettings>()

    private var currentOverlayClipId: String? = null
    private var currentOverlaySignature: AudioMediaSignature? = null
    private var lastOverlayAppliedGain: Float = Float.NaN
    private var lastOverlayEnhancement: AudioEnhancementSettings? = null

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var tickerJob: Job? = null
    private var choreographer: Choreographer? = null
    private var choreographerCallback: Choreographer.FrameCallback? = null

    private val _currentPositionUs = MutableStateFlow(0L)
    override val currentPositionUs: StateFlow<Long> = _currentPositionUs.asStateFlow()

    private val _durationUs = MutableStateFlow(0L)
    override val durationUs: StateFlow<Long> = _durationUs.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    override val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private var currentProject: Project? = null
    private var allVideoClips: List<VideoClip> = emptyList()
    private var playableVideoClips: List<VideoClip> = emptyList()
    private var mainVideoTrack: TimelineTrack? = null
    private var loadedVideoSignatures: List<VideoMediaSignature> = emptyList()

    private var audioEntries: List<Pair<TimelineTrack, AudioClip>> = emptyList()
    private var overlayEntries: List<Pair<TimelineTrack, OverlayClip>> = emptyList()

    private var lastTickRealtimeNanos: Long = 0L

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val clipId = mediaItem?.mediaId ?: return
            val clip = playableVideoClips.find { it.id == clipId } ?: return
            applyVideoClipAudioAndSpeed(clip)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED && _isPlaying.value) {
                val activeClip = findVideoClipAt(_currentPositionUs.value)
                val totalDur = _durationUs.value
                if (activeClip != null && activeClip.endPositionUs >= totalDur - 50_000L) {
                    _currentPositionUs.value = totalDur
                    pause()
                }
            }
        }
    }

    private fun buildExoPlayer(dspProcessor: CapCutAudioDspProcessor): ExoPlayer {
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioOutputPlaybackParameters(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(dspProcessor))
                    .build()
            }
        }.setEnableDecoderFallback(true)
        return ExoPlayer.Builder(context, renderersFactory).build()
    }

    override fun initialize() {
        if (playerInstance == null) {
            playerInstance = buildExoPlayer(mainDspProcessor).apply {
                addListener(playerListener)
            }
        }
        if (overlayPlayerInstance == null) {
            overlayPlayerInstance = buildExoPlayer(overlayDspProcessor)
        }
    }

    override fun play() {
        if (playerInstance == null) {
            initialize()
        }
        val totalDur = _durationUs.value
        if (totalDur <= 0L) return

        if (_currentPositionUs.value >= totalDur - 20_000L) {
            seekTo(0L)
        }

        _isPlaying.value = true
        lastTickRealtimeNanos = SystemClock.elapsedRealtimeNanos()

        val posUs = _currentPositionUs.value
        val activeClip = findVideoClipAt(posUs)
        if (activeClip != null && !activeClip.isImage) {
            syncMainPlayerToClip(activeClip, posUs, shouldPlay = true)
        } else {
            playerInstance?.pause()
        }
        syncAudioTracks(posUs, shouldPlay = true)
        syncOverlayTrack(posUs, shouldPlay = true)
        startTicker()
    }

    override fun pause() {
        _isPlaying.value = false
        stopTicker()
        playerInstance?.pause()
        audioPlayers.values.forEach { it.pause() }
        overlayPlayerInstance?.pause()
    }

    override fun seekTo(positionUs: Long) {
        val totalDur = _durationUs.value.coerceAtLeast(0L)
        val clampedUs = positionUs.coerceIn(0L, totalDur)
        _currentPositionUs.value = clampedUs
        lastTickRealtimeNanos = SystemClock.elapsedRealtimeNanos()

        val activeClip = findVideoClipAt(clampedUs)
        if (activeClip != null && !activeClip.isImage) {
            syncMainPlayerToClip(activeClip, clampedUs, shouldPlay = _isPlaying.value)
        } else {
            playerInstance?.pause()
        }
        syncAudioTracks(clampedUs, shouldPlay = _isPlaying.value)
        syncOverlayTrack(clampedUs, shouldPlay = _isPlaying.value)
    }

    override fun setScrubbing(isScrubbing: Boolean) {
        val params = if (isScrubbing) SeekParameters.CLOSEST_SYNC else SeekParameters.EXACT
        playerInstance?.setSeekParameters(params)
        overlayPlayerInstance?.setSeekParameters(params)
    }

    override fun setMediaItems(uris: List<String>) {
        if (playerInstance == null) {
            initialize()
        }
        val mediaItems = uris.map { MediaItem.fromUri(parseUri(it)) }
        loadedVideoSignatures = emptyList()
        playerInstance?.apply {
            setMediaItems(mediaItems)
            prepare()
        }
    }

    override fun syncWithProject(project: Project) {
        if (playerInstance == null) {
            initialize()
        }
        currentProject = project

        mainVideoTrack = project.tracks.firstOrNull { it.type == TrackType.VIDEO }
        allVideoClips = mainVideoTrack?.clips?.filterIsInstance<VideoClip>()
            ?.sortedBy { it.startPositionUs }
            .orEmpty()
        playableVideoClips = allVideoClips.filter { !it.isImage }

        audioEntries = project.tracks
            .filter { it.type == TrackType.AUDIO }
            .flatMap { track ->
                track.clips.filterIsInstance<AudioClip>().map { track to it }
            }

        overlayEntries = project.tracks
            .filter { it.type == TrackType.OVERLAY }
            .flatMap { track ->
                track.clips.filterIsInstance<OverlayClip>().map { track to it }
            }

        _durationUs.value = project.durationUs.coerceAtLeast(0L)
        if (_currentPositionUs.value > _durationUs.value) {
            _currentPositionUs.value = _durationUs.value
        }

        // Clean up audio players for removed clips
        val activeAudioIds = audioEntries.map { it.second.id }.toSet()
        val removedAudioIds = audioPlayers.keys.filter { it !in activeAudioIds }
        removedAudioIds.forEach { id ->
            audioDspProcessors.remove(id)
            lastAudioEnhancements.remove(id)
            lastAudioAppliedGains.remove(id)
            audioPlayers.remove(id)?.release()
            audioSignatures.remove(id)
        }

        val newSignatures = playableVideoClips.map {
            VideoMediaSignature(
                id = it.id,
                uri = it.sourceUri,
                sourceStartUs = it.sourceStartUs,
                sourceEndUs = it.sourceEndUs
            )
        }

        val posUs = _currentPositionUs.value
        if (newSignatures != loadedVideoSignatures) {
            loadedVideoSignatures = newSignatures
            val p = playerInstance
            if (p != null) {
                if (playableVideoClips.isEmpty()) {
                    p.stop()
                    p.clearMediaItems()
                } else {
                    val items = playableVideoClips.map { clip ->
                        MediaItem.Builder()
                            .setMediaId(clip.id)
                            .setUri(parseUri(clip.sourceUri))
                            .setClippingConfiguration(
                                MediaItem.ClippingConfiguration.Builder()
                                    .setStartPositionUs(clip.sourceStartUs.coerceAtLeast(0L))
                                    .setEndPositionUs(clip.sourceEndUs.coerceAtLeast(clip.sourceStartUs + 1_000L))
                                    .build()
                            )
                            .build()
                    }
                    p.setMediaItems(items, false)
                    p.prepare()
                    val activeClip = findVideoClipAt(posUs)
                    if (activeClip != null && !activeClip.isImage) {
                        syncMainPlayerToClip(activeClip, posUs, shouldPlay = _isPlaying.value)
                    } else {
                        p.pause()
                    }
                }
            }
        } else {
            val activeClip = findVideoClipAt(posUs)
            if (activeClip != null && !activeClip.isImage) {
                applyVideoClipAudioAndSpeed(activeClip)
            }
        }

        syncAudioTracks(posUs, shouldPlay = _isPlaying.value)
        syncOverlayTrack(posUs, shouldPlay = _isPlaying.value)
    }

    override fun release() {
        stopTicker()

        playerInstance?.removeListener(playerListener)
        playerInstance?.stop()
        playerInstance?.release()
        playerInstance = null

        overlayPlayerInstance?.stop()
        overlayPlayerInstance?.release()
        overlayPlayerInstance = null
        currentOverlayClipId = null
        currentOverlaySignature = null

        audioDspProcessors.clear()
        lastAudioEnhancements.clear()
        lastAudioAppliedGains.clear()
        lastMainAppliedGain = Float.NaN
        lastMainEnhancement = null
        lastOverlayAppliedGain = Float.NaN
        lastOverlayEnhancement = null
        audioPlayers.values.forEach {
            it.stop()
            it.release()
        }
        audioPlayers.clear()
        audioSignatures.clear()

        loadedVideoSignatures = emptyList()
        _isPlaying.value = false
        _currentPositionUs.value = 0L
        _durationUs.value = 0L
    }

    private fun startTicker() {
        stopTicker()
        lastTickRealtimeNanos = SystemClock.elapsedRealtimeNanos()

        val activeChoreographer = runCatching {
            if (Looper.myLooper() == Looper.getMainLooper()) Choreographer.getInstance() else null
        }.getOrNull()

        if (activeChoreographer != null) {
            choreographer = activeChoreographer
            val callback = object : Choreographer.FrameCallback {
                override fun doFrame(frameTimeNanos: Long) {
                    if (!_isPlaying.value || choreographerCallback !== this) return
                    tick()
                    if (_isPlaying.value && choreographerCallback === this) {
                        activeChoreographer.postFrameCallback(this)
                    }
                }
            }
            choreographerCallback = callback
            activeChoreographer.postFrameCallback(callback)
            return
        }

        tickerJob = scope.launch {
            while (isActive && _isPlaying.value) {
                tick()
                delay(8L)
            }
        }
    }

    private fun stopTicker() {
        choreographerCallback?.let { cb ->
            choreographer?.removeFrameCallback(cb)
        }
        choreographerCallback = null
        choreographer = null
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun tick() {
        val nowNanos = SystemClock.elapsedRealtimeNanos()
        val deltaUs = ((nowNanos - lastTickRealtimeNanos) / 1000L).coerceIn(0L, 100_000L)
        lastTickRealtimeNanos = nowNanos

        val totalDur = _durationUs.value
        if (totalDur <= 0L) {
            pause()
            return
        }

        var posUs = _currentPositionUs.value
        val activeClip = findVideoClipAt(posUs)
        val p = playerInstance

        if (activeClip != null && !activeClip.isImage && p != null) {
            val currentItemId = p.currentMediaItem?.mediaId
            if (currentItemId == activeClip.id && p.isPlaying) {
                val speed = activeClip.playbackSpeed.coerceAtLeast(0.1f)
                val mediaPosUs = p.currentPosition.coerceAtLeast(0L) * 1000L
                posUs = (activeClip.startPositionUs + (mediaPosUs / speed).toLong())
                    .coerceIn(activeClip.startPositionUs, activeClip.endPositionUs)
                applyVideoClipAudioAndSpeed(activeClip)
            } else if (currentItemId != null && currentItemId != activeClip.id && p.isPlaying) {
                // ExoPlayer auto-transitioned to next item; check if contiguous
                val nextClip = playableVideoClips.find { it.id == currentItemId }
                if (nextClip != null && abs(nextClip.startPositionUs - activeClip.endPositionUs) <= 50_000L) {
                    applyVideoClipAudioAndSpeed(nextClip)
                    val speed = nextClip.playbackSpeed.coerceAtLeast(0.1f)
                    val mediaPosUs = p.currentPosition.coerceAtLeast(0L) * 1000L
                    posUs = (nextClip.startPositionUs + (mediaPosUs / speed).toLong())
                        .coerceIn(nextClip.startPositionUs, nextClip.endPositionUs)
                } else {
                    // There is a gap or image clip in between -> pause ExoPlayer and advance clock
                    p.pause()
                    posUs += deltaUs
                }
            } else if (p.playbackState == Player.STATE_ENDED) {
                posUs = activeClip.endPositionUs
            } else if (!p.isPlaying && p.playbackState == Player.STATE_READY) {
                syncMainPlayerToClip(activeClip, posUs, shouldPlay = true)
            }
        } else {
            // Image clip or gap: advance master clock
            if (p?.isPlaying == true) {
                p.pause()
            }
            posUs += deltaUs
            val enteredClip = findVideoClipAt(posUs)
            if (enteredClip != null && !enteredClip.isImage) {
                syncMainPlayerToClip(enteredClip, posUs, shouldPlay = true)
            }
        }

        if (posUs >= totalDur) {
            _currentPositionUs.value = totalDur
            pause()
            return
        }

        _currentPositionUs.value = posUs
        syncAudioTracks(posUs, shouldPlay = true)
        syncOverlayTrack(posUs, shouldPlay = true)
    }

    private fun findVideoClipAt(positionUs: Long): VideoClip? {
        if (allVideoClips.isEmpty()) return null
        return allVideoClips.firstOrNull { positionUs >= it.startPositionUs && positionUs < it.endPositionUs }
            ?: if (positionUs >= _durationUs.value) {
                allVideoClips.lastOrNull { abs(positionUs - it.endPositionUs) <= 50_000L }
            } else null
    }

    private fun syncMainPlayerToClip(clip: VideoClip, timelinePosUs: Long, shouldPlay: Boolean) {
        val p = playerInstance ?: return
        val idx = playableVideoClips.indexOfFirst { it.id == clip.id }
        if (idx < 0) return

        val speed = clip.playbackSpeed.coerceAtLeast(0.1f)
        val offsetTimelineUs = (timelinePosUs - clip.startPositionUs).coerceAtLeast(0L)
        val targetMediaMs = (((offsetTimelineUs * speed).toLong()) / 1000L).coerceAtLeast(0L)

        applyVideoClipAudioAndSpeed(clip)

        val needsSeek = p.currentMediaItemIndex != idx || abs(p.currentPosition - targetMediaMs) > 60L
        if (needsSeek) {
            p.seekTo(idx, targetMediaMs)
        }
        if (shouldPlay && !p.isPlaying) {
            p.play()
        } else if (!shouldPlay && p.isPlaying) {
            p.pause()
        }
    }

    private fun applyVideoClipAudioAndSpeed(clip: VideoClip) {
        val p = playerInstance ?: return
        val speed = clip.playbackSpeed.coerceIn(0.25f, 4.0f)
        if (abs(p.playbackParameters.speed - speed) > 0.01f) {
            p.playbackParameters = PlaybackParameters(speed)
        }

        val trackMuted = mainVideoTrack?.isMuted == true
        val trackVol = mainVideoTrack?.volume ?: 1.0f
        val effectiveVol = if (trackMuted || clip.isMuted) 0f else (clip.volume * trackVol).coerceIn(0f, 10.0f)

        if (lastMainAppliedGain.isNaN() ||
            abs(lastMainAppliedGain - effectiveVol) > 0.005f ||
            lastMainEnhancement != clip.audioEnhancement
        ) {
            lastMainAppliedGain = effectiveVol
            lastMainEnhancement = clip.audioEnhancement
            applyAudioDsp(p, mainDspProcessor, effectiveVol, clip.audioEnhancement)
        }
    }

    private fun syncAudioTracks(timelinePosUs: Long, shouldPlay: Boolean) {
        val releaseFarPlayers = audioEntries.size > MAX_CONCURRENT_AUDIO_PLAYERS
        for ((track, clip) in audioEntries) {
            val isActive = timelinePosUs >= clip.startPositionUs && timelinePosUs < clip.endPositionUs
            val muted = track.isMuted || clip.isMuted
            if (isActive && !muted) {
                val ap = getOrCreateAudioPlayer(clip)
                val speed = clip.playbackSpeed.coerceIn(0.25f, 4.0f)
                if (abs(ap.playbackParameters.speed - speed) > 0.01f) {
                    ap.playbackParameters = PlaybackParameters(speed)
                }

                val elapsedUs = (timelinePosUs - clip.startPositionUs).coerceAtLeast(0L)
                val remainingUs = (clip.endPositionUs - timelinePosUs).coerceAtLeast(0L)
                val fadeInGain = if (clip.fadeInUs > 0L && elapsedUs < clip.fadeInUs) {
                    (elapsedUs.toFloat() / clip.fadeInUs.toFloat()).coerceIn(0f, 1f)
                } else 1f
                val fadeOutGain = if (clip.fadeOutUs > 0L && remainingUs < clip.fadeOutUs) {
                    (remainingUs.toFloat() / clip.fadeOutUs.toFloat()).coerceIn(0f, 1f)
                } else 1f

                val effectiveGain = (clip.volume * track.volume * fadeInGain * fadeOutGain).coerceIn(0f, 10.0f)
                val prevGain = lastAudioAppliedGains[clip.id]
                val prevEnh = lastAudioEnhancements[clip.id]
                if (prevGain == null || abs(prevGain - effectiveGain) > 0.005f || prevEnh != clip.audioEnhancement) {
                    lastAudioAppliedGains[clip.id] = effectiveGain
                    lastAudioEnhancements[clip.id] = clip.audioEnhancement
                    audioDspProcessors[clip.id]?.let { proc ->
                        applyAudioDsp(ap, proc, effectiveGain, clip.audioEnhancement)
                    }
                }

                val expectedMs = (((elapsedUs * speed).toLong()) / 1000L).coerceAtLeast(0L)
                if (abs(ap.currentPosition - expectedMs) > 100L) {
                    ap.seekTo(expectedMs)
                }
                if (shouldPlay) {
                    if (!ap.isPlaying) ap.play()
                } else {
                    if (ap.isPlaying) ap.pause()
                }
            } else {
                val distanceUs = when {
                    timelinePosUs < clip.startPositionUs -> clip.startPositionUs - timelinePosUs
                    timelinePosUs >= clip.endPositionUs -> timelinePosUs - clip.endPositionUs
                    else -> 0L
                }
                if (releaseFarPlayers && distanceUs > AUDIO_PLAYER_RELEASE_WINDOW_US) {
                    audioDspProcessors.remove(clip.id)
                    lastAudioEnhancements.remove(clip.id)
                    lastAudioAppliedGains.remove(clip.id)
                    audioPlayers.remove(clip.id)?.let { farPlayer ->
                        farPlayer.stop()
                        farPlayer.release()
                    }
                    audioSignatures.remove(clip.id)
                } else {
                    audioPlayers[clip.id]?.let { ap ->
                        if (ap.isPlaying) ap.pause()
                    }
                }
            }
        }
    }

    private fun getOrCreateAudioPlayer(clip: AudioClip): ExoPlayer {
        val existing = audioPlayers[clip.id]
        val sig = AudioMediaSignature(clip.sourceUri, clip.sourceStartUs, clip.sourceEndUs)
        if (existing != null && audioSignatures[clip.id] == sig) {
            return existing
        }

        val player = existing ?: run {
            val proc = CapCutAudioDspProcessor(clip.volume, clip.audioEnhancement)
            audioDspProcessors[clip.id] = proc
            buildExoPlayer(proc).also { newPlayer ->
                audioPlayers[clip.id] = newPlayer
            }
        }

        audioSignatures[clip.id] = sig
        val item = MediaItem.Builder()
            .setMediaId(clip.id)
            .setUri(parseUri(clip.sourceUri))
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionUs(clip.sourceStartUs.coerceAtLeast(0L))
                    .setEndPositionUs(clip.sourceEndUs.coerceAtLeast(clip.sourceStartUs + 1_000L))
                    .build()
            )
            .build()
        player.setMediaItem(item)
        player.prepare()
        return player
    }

    private fun syncOverlayTrack(timelinePosUs: Long, shouldPlay: Boolean) {
        val op = overlayPlayerInstance ?: return
        val activeOverlay = overlayEntries.firstOrNull { (_, clip) ->
            !clip.isImage && timelinePosUs >= clip.startPositionUs && timelinePosUs < clip.endPositionUs
        }

        if (activeOverlay == null) {
            if (op.isPlaying) op.pause()
            return
        }

        val (track, clip) = activeOverlay
        val sig = AudioMediaSignature(clip.sourceUri, clip.sourceStartUs, clip.sourceEndUs)
        if (currentOverlayClipId != clip.id || currentOverlaySignature != sig) {
            currentOverlayClipId = clip.id
            currentOverlaySignature = sig
            val item = MediaItem.Builder()
                .setMediaId(clip.id)
                .setUri(parseUri(clip.sourceUri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionUs(clip.sourceStartUs.coerceAtLeast(0L))
                        .setEndPositionUs(clip.sourceEndUs.coerceAtLeast(clip.sourceStartUs + 1_000L))
                        .build()
                )
                .build()
            op.setMediaItem(item)
            op.prepare()
        }

        val speed = clip.playbackSpeed.coerceIn(0.25f, 4.0f)
        if (abs(op.playbackParameters.speed - speed) > 0.01f) {
            op.playbackParameters = PlaybackParameters(speed)
        }
        val effectiveVol = if (track.isMuted || clip.isMuted) 0f else (clip.volume * track.volume).coerceIn(0f, 10.0f)
        if (lastOverlayAppliedGain.isNaN() ||
            abs(lastOverlayAppliedGain - effectiveVol) > 0.005f ||
            lastOverlayEnhancement != clip.audioEnhancement
        ) {
            lastOverlayAppliedGain = effectiveVol
            lastOverlayEnhancement = clip.audioEnhancement
            applyAudioDsp(op, overlayDspProcessor, effectiveVol, clip.audioEnhancement)
        }

        val elapsedUs = (timelinePosUs - clip.startPositionUs).coerceAtLeast(0L)
        val expectedMs = (((elapsedUs * speed).toLong()) / 1000L).coerceAtLeast(0L)
        if (abs(op.currentPosition - expectedMs) > 100L) {
            op.seekTo(expectedMs)
        }
        if (shouldPlay) {
            if (!op.isPlaying) op.play()
        } else {
            if (op.isPlaying) op.pause()
        }
    }

    private fun applyAudioDsp(
        player: ExoPlayer,
        dspProcessor: CapCutAudioDspProcessor,
        volume: Float,
        enhancement: AudioEnhancementSettings
    ) {
        val clamped = volume.coerceIn(0f, 10.0f)
        player.volume = if (clamped <= 0.001f) 0f else 1.0f
        dspProcessor.updateSettings(
            volumeGain = clamped,
            enhancement = enhancement
        )
    }

    private fun parseUri(uriString: String): Uri {
        val uri = Uri.parse(uriString)
        return if (uri.scheme == null) Uri.fromFile(File(uriString)) else uri
    }

    private companion object {
        private const val MAX_CONCURRENT_AUDIO_PLAYERS = 6
        private const val AUDIO_PLAYER_RELEASE_WINDOW_US = 5_000_000L
    }
}
