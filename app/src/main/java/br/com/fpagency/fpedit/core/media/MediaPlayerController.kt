package br.com.fpagency.fpedit.core.media

import androidx.media3.common.Player
import br.com.fpagency.fpedit.domain.model.Project
import kotlinx.coroutines.flow.StateFlow

interface MediaPlayerController {
    val currentPositionUs: StateFlow<Long>
    val durationUs: StateFlow<Long>
    val isPlaying: StateFlow<Boolean>
    val player: Player? get() = null
    val overlayPlayer: Player? get() = null

    fun initialize()
    fun play()
    fun pause()
    fun seekTo(positionUs: Long)
    fun setScrubbing(isScrubbing: Boolean) {}
    fun setMediaItems(uris: List<String>)
    fun syncWithProject(project: Project) {}
    fun release()
}
