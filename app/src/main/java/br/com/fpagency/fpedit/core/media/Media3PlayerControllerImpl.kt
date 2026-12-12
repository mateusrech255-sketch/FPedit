package br.com.fpagency.fpedit.core.media

import android.content.Context
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import br.com.fpagency.fpedit.domain.model.AudioClip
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
import kotlin.math.log10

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

    private var mainLoudnessEnhancer: LoudnessEnhancer? = null
    private val audioPlayers = mutableMapOf<String, ExoPlayer>()
    private val audioSignatures = mutableMapOf<String, AudioMediaSignature>()
    private val audioLoudnessEnhancers = mutableMapOf<String, LoudnessEnhancer>()

    private var currentOverlayClipId: String? = null
    private var currentOverlaySignature: AudioMediaSignature? = null

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var tickerJob: Job? = null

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
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            attachMainLoudnessEnhancer(audioSessionId)
        }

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

    override fun initialize() {
        if (playerInstance == null) {
            playerInstance = ExoPlayer.Builder(context).build().apply {
                addListener(playerListener)
                if (audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    attachMainLoudnessEnhancer(audioSessionId)
                }
            }
        }
        if (overlayPlayerInstance == null) {
            overlayPlayerInstance = ExoPlayer.Builder(context).build()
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
            audioLoudnessEnhancers.remove(id)?.release()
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
        try {
            mainLoudnessEnhancer?.release()
        } catch (_: Exception) {}
        mainLoudnessEnhancer = null

        playerInstance?.removeListener(playerListener)
        playerInstance?.stop()
        playerInstance?.release()
        playerInstance = null

        overlayPlayerInstance?.stop()
        overlayPlayerInstance?.release()
        overlayPlayerInstance = null
        currentOverlayClipId = null
        currentOverlaySignature = null

        audioLoudnessEnhancers.values.forEach {
            try { it.release() } catch (_: Exception) {}
        }
        audioLoudnessEnhancers.clear()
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
        tickerJob = scope.launch {
            while (isActive && _isPlaying.value) {
                tick()
                delay(16L)
            }
        }
    }

    private fun stopTicker() {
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
        val effectiveVol = if (trackMuted || clip.isMuted) 0f else (clip.volume * trackVol).coerceIn(0f, 2f)

        applyGain(p, mainLoudnessEnhancer, effectiveVol)
    }

    private fun syncAudioTracks(timelinePosUs: Long, shouldPlay: Boolean) {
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

                val effectiveGain = (clip.volume * track.volume * fadeInGain * fadeOutGain).coerceIn(0f, 2f)
                applyGain(ap, audioLoudnessEnhancers[clip.id], effectiveGain)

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
                audioPlayers[clip.id]?.let { ap ->
                    if (ap.isPlaying) ap.pause()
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

        val player = existing ?: ExoPlayer.Builder(context).build().also { newPlayer ->
            audioPlayers[clip.id] = newPlayer
            newPlayer.addListener(object : Player.Listener {
                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    attachAudioLoudnessEnhancer(clip.id, audioSessionId)
                }
            })
            if (newPlayer.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                attachAudioLoudnessEnhancer(clip.id, newPlayer.audioSessionId)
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
        val effectiveVol = if (track.isMuted || clip.isMuted) 0f else (clip.volume * track.volume).coerceIn(0f, 1f)
        op.volume = effectiveVol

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

    private fun attachMainLoudnessEnhancer(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET) return
        try {
            mainLoudnessEnhancer?.release()
            mainLoudnessEnhancer = LoudnessEnhancer(sessionId).apply {
                enabled = false
            }
        } catch (_: Exception) {
            mainLoudnessEnhancer = null
        }
    }

    private fun attachAudioLoudnessEnhancer(clipId: String, sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET) return
        try {
            audioLoudnessEnhancers.remove(clipId)?.release()
            audioLoudnessEnhancers[clipId] = LoudnessEnhancer(sessionId).apply {
                enabled = false
            }
        } catch (_: Exception) {}
    }

    private fun applyGain(player: ExoPlayer, enhancer: LoudnessEnhancer?, volume: Float) {
        val clamped = volume.coerceIn(0f, 2.0f)
        if (clamped <= 1.0f) {
            player.volume = clamped
            try {
                enhancer?.enabled = false
            } catch (_: Exception) {}
        } else {
            player.volume = 1.0f
            try {
                enhancer?.let {
                    val gainMb = (2000.0 * log10(clamped.toDouble())).toInt().coerceIn(0, 1000)
                    it.setTargetGain(gainMb)
                    it.enabled = true
                }
            } catch (_: Exception) {}
        }
    }

    private fun parseUri(uriString: String): Uri {
        val uri = Uri.parse(uriString)
        return if (uri.scheme == null) Uri.fromFile(File(uriString)) else uri
    }
}
