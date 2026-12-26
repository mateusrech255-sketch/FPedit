package br.com.fpagency.fpedit.domain.timeline

import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.Clip
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.VideoClip

val Clip.durationUs: Long
    get() = when (this) {
        is VideoClip -> this.durationUs
        is AudioClip -> {
            val speed = if (playbackSpeed > 0f) playbackSpeed else 1.0f
            ((this.sourceEndUs - this.sourceStartUs) / speed).toLong().coerceAtLeast(0L)
        }
        is TextOverlay -> this.durationUs
        is OverlayClip -> this.durationUs
        is SubtitleClip -> this.durationUs
    }

val Clip.endPositionUs: Long
    get() = startPositionUs + durationUs

fun Clip.withStartPosition(newStartUs: Long): Clip = when (this) {
    is VideoClip -> copy(startPositionUs = newStartUs)
    is AudioClip -> copy(startPositionUs = newStartUs)
    is TextOverlay -> copy(startPositionUs = newStartUs)
    is OverlayClip -> copy(startPositionUs = newStartUs)
    is SubtitleClip -> copy(startPositionUs = newStartUs)
}

fun Clip.withLinkGroupId(groupId: String?): Clip = when (this) {
    is VideoClip -> copy(linkGroupId = groupId)
    is AudioClip -> copy(linkGroupId = groupId)
    is TextOverlay -> copy(linkGroupId = groupId)
    is OverlayClip -> copy(linkGroupId = groupId)
    is SubtitleClip -> copy(linkGroupId = groupId)
}
