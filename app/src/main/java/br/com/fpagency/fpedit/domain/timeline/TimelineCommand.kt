package br.com.fpagency.fpedit.domain.timeline

import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.Clip
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import java.util.UUID

sealed interface TimelineCommand {
    fun execute(project: Project): Project
    fun undo(project: Project): Project
}

class AddClipCommand(
    val trackId: String,
    val clip: Clip
) : TimelineCommand {
    override fun execute(project: Project): Project {
        return project.updateTrack(trackId) { track ->
            val updatedClips = (track.clips + clip).sortedBy { it.startPositionUs }
            track.copy(clips = updatedClips)
        }
    }

    override fun undo(project: Project): Project {
        return project.updateTrack(trackId) { track ->
            val updatedClips = track.clips.filterNot { it.id == clip.id }
            track.copy(clips = updatedClips)
        }
    }
}

class AddClipOrCreateTrackCommand(
    private val targetTrackId: String?,
    private val newTrackTemplate: TimelineTrack,
    val clip: Clip
) : TimelineCommand {
    private var createdTrack = false
    private var resolvedTrackId: String = targetTrackId ?: newTrackTemplate.id

    override fun execute(project: Project): Project {
        val existingTrack = if (targetTrackId != null) {
            project.tracks.find { it.id == targetTrackId }
        } else {
            project.tracks.find { it.type == newTrackTemplate.type }
        }

        return if (existingTrack != null) {
            createdTrack = false
            resolvedTrackId = existingTrack.id
            project.updateTrack(existingTrack.id) { track ->
                val updatedClips = (track.clips + clip).sortedBy { it.startPositionUs }
                track.copy(clips = updatedClips)
            }
        } else {
            createdTrack = true
            resolvedTrackId = newTrackTemplate.id
            val trackWithClip = newTrackTemplate.copy(clips = listOf(clip))
            project.copy(tracks = (project.tracks + trackWithClip).sortedBy { it.order })
        }
    }

    override fun undo(project: Project): Project {
        return if (createdTrack) {
            project.copy(tracks = project.tracks.filterNot { it.id == resolvedTrackId })
        } else {
            project.updateTrack(resolvedTrackId) { track ->
                track.copy(clips = track.clips.filterNot { it.id == clip.id })
            }
        }
    }
}

class RemoveClipCommand(
    val trackId: String,
    val clipId: String
) : TimelineCommand {
    private var previousClips: List<Clip>? = null

    override fun execute(project: Project): Project {
        return project.updateTrack(trackId) { track ->
            val targetClip = track.clips.find { it.id == clipId } ?: return@updateTrack track
            if (previousClips == null) {
                previousClips = track.clips
            }
            val removedDuration = targetClip.durationUs
            val remaining = track.clips.filterNot { it.id == clipId }
            val updatedClips = if (track.type == TrackType.VIDEO) {
                remaining.map { c ->
                    if (c.startPositionUs > targetClip.startPositionUs) {
                        c.withStartPosition((c.startPositionUs - removedDuration).coerceAtLeast(0L))
                    } else {
                        c
                    }
                }.sortedBy { it.startPositionUs }
            } else {
                remaining.sortedBy { it.startPositionUs }
            }
            track.copy(clips = updatedClips)
        }
    }

    override fun undo(project: Project): Project {
        val prev = previousClips ?: return project
        return project.updateTrack(trackId) { track ->
            track.copy(clips = prev.sortedBy { it.startPositionUs })
        }
    }
}

class UpdateClipCommand(
    val trackId: String,
    val clipId: String,
    val rippleFollowingOnVideo: Boolean = true,
    private val transform: (Clip) -> Clip
) : TimelineCommand {
    private var previousClips: List<Clip>? = null

    override fun execute(project: Project): Project {
        return project.updateTrack(trackId) { track ->
            val targetClip = track.clips.find { it.id == clipId } ?: return@updateTrack track
            if (previousClips == null) {
                previousClips = track.clips
            }
            val updatedClip = transform(targetClip)
            val deltaDurationUs = updatedClip.durationUs - targetClip.durationUs
            val updatedClips = track.clips.map { c ->
                when {
                    c.id == clipId -> updatedClip
                    rippleFollowingOnVideo &&
                        track.type == TrackType.VIDEO &&
                        deltaDurationUs != 0L &&
                        c.startPositionUs > targetClip.startPositionUs -> {
                        c.withStartPosition((c.startPositionUs + deltaDurationUs).coerceAtLeast(0L))
                    }
                    else -> c
                }
            }.sortedBy { it.startPositionUs }
            track.copy(clips = updatedClips)
        }
    }

    override fun undo(project: Project): Project {
        val prev = previousClips ?: return project
        return project.updateTrack(trackId) { track ->
            track.copy(clips = prev.sortedBy { it.startPositionUs })
        }
    }
}

class MoveClipCommand(
    val trackId: String,
    val clipId: String,
    val newStartPositionUs: Long
) : TimelineCommand {
    private var oldStartPositionUs: Long? = null

    override fun execute(project: Project): Project {
        return project.updateTrack(trackId) { track ->
            val clipToMove = track.clips.find { it.id == clipId } ?: return@updateTrack track
            if (oldStartPositionUs == null) {
                oldStartPositionUs = clipToMove.startPositionUs
            }
            val movedClip = clipToMove.withStartPosition(newStartPositionUs.coerceAtLeast(0L))
            val updatedClips = track.clips.map { if (it.id == clipId) movedClip else it }
                .sortedBy { it.startPositionUs }
            track.copy(clips = updatedClips)
        }
    }

    override fun undo(project: Project): Project {
        val prevStartUs = oldStartPositionUs ?: return project
        return project.updateTrack(trackId) { track ->
            val clipToMove = track.clips.find { it.id == clipId } ?: return@updateTrack track
            val restoredClip = clipToMove.withStartPosition(prevStartUs)
            val updatedClips = track.clips.map { if (it.id == clipId) restoredClip else it }
                .sortedBy { it.startPositionUs }
            track.copy(clips = updatedClips)
        }
    }
}

class TrimClipCommand(
    val trackId: String,
    val clipId: String,
    val newSourceStartUs: Long,
    val newSourceEndUs: Long
) : TimelineCommand {
    private var previousClips: List<Clip>? = null

    override fun execute(project: Project): Project {
        return project.updateTrack(trackId) { track ->
            val targetClip = track.clips.find { it.id == clipId } ?: return@updateTrack track
            if (previousClips == null) {
                previousClips = track.clips
            }
            val safeEndUs = newSourceEndUs.coerceAtLeast(newSourceStartUs + 100_000L)
            val trimmedClip = when (targetClip) {
                is VideoClip -> {
                    val speed = if (targetClip.playbackSpeed > 0f) targetClip.playbackSpeed else 1.0f
                    val newDurationUs = ((safeEndUs - newSourceStartUs) / speed).toLong().coerceAtLeast(100_000L)
                    targetClip.copy(
                        sourceStartUs = newSourceStartUs,
                        sourceEndUs = safeEndUs,
                        durationUs = newDurationUs
                    )
                }
                is AudioClip -> {
                    targetClip.copy(
                        sourceStartUs = newSourceStartUs,
                        sourceEndUs = safeEndUs
                    )
                }
                is TextOverlay -> {
                    val newDurationUs = (safeEndUs - newSourceStartUs).coerceAtLeast(100_000L)
                    targetClip.copy(durationUs = newDurationUs)
                }
                is OverlayClip -> {
                    val speed = if (targetClip.playbackSpeed > 0f) targetClip.playbackSpeed else 1.0f
                    val newDurationUs = ((safeEndUs - newSourceStartUs) / speed).toLong().coerceAtLeast(100_000L)
                    targetClip.copy(
                        sourceStartUs = newSourceStartUs,
                        sourceEndUs = safeEndUs,
                        durationUs = newDurationUs
                    )
                }
                is SubtitleClip -> {
                    val newDurationUs = (safeEndUs - newSourceStartUs).coerceAtLeast(100_000L)
                    targetClip.copy(durationUs = newDurationUs)
                }
            }
            val deltaDurationUs = trimmedClip.durationUs - targetClip.durationUs
            val updatedClips = track.clips.map { c ->
                when {
                    c.id == clipId -> trimmedClip
                    track.type == TrackType.VIDEO &&
                        deltaDurationUs != 0L &&
                        c.startPositionUs > targetClip.startPositionUs -> {
                        c.withStartPosition((c.startPositionUs + deltaDurationUs).coerceAtLeast(0L))
                    }
                    else -> c
                }
            }.sortedBy { it.startPositionUs }
            track.copy(clips = updatedClips)
        }
    }

    override fun undo(project: Project): Project {
        val prev = previousClips ?: return project
        return project.updateTrack(trackId) { track ->
            track.copy(clips = prev.sortedBy { it.startPositionUs })
        }
    }
}

class SplitClipCommand(
    val trackId: String,
    val clipId: String,
    val splitPositionUs: Long,
    val newClipId: String = UUID.randomUUID().toString()
) : TimelineCommand {
    private var oldClip: Clip? = null
    private var createdLeftClip: Clip? = null
    private var createdRightClip: Clip? = null

    override fun execute(project: Project): Project {
        return project.updateTrack(trackId) { track ->
            val targetClip = track.clips.find { it.id == clipId } ?: return@updateTrack track

            // Ensure splitPositionUs is strictly inside targetClip bounds
            if (splitPositionUs <= targetClip.startPositionUs || splitPositionUs >= targetClip.endPositionUs) {
                return@updateTrack track
            }

            if (oldClip == null) {
                oldClip = targetClip
            }

            val splitOffsetUs = splitPositionUs - targetClip.startPositionUs

            val (leftClip, rightClip) = when (targetClip) {
                is VideoClip -> {
                    val speed = if (targetClip.playbackSpeed > 0f) targetClip.playbackSpeed else 1.0f
                    val leftSourceEndUs = targetClip.sourceStartUs + (splitOffsetUs * speed).toLong()
                    val leftDurationUs = ((leftSourceEndUs - targetClip.sourceStartUs) / speed).toLong()

                    val left = targetClip.copy(
                        sourceEndUs = leftSourceEndUs,
                        durationUs = leftDurationUs
                    )

                    val rightSourceStartUs = leftSourceEndUs
                    val rightDurationUs = ((targetClip.sourceEndUs - rightSourceStartUs) / speed).toLong()

                    val right = targetClip.copy(
                        id = newClipId,
                        startPositionUs = splitPositionUs,
                        sourceStartUs = rightSourceStartUs,
                        durationUs = rightDurationUs
                    )
                    left to right
                }
                is AudioClip -> {
                    val speed = if (targetClip.playbackSpeed > 0f) targetClip.playbackSpeed else 1.0f
                    val leftSourceEndUs = targetClip.sourceStartUs + (splitOffsetUs * speed).toLong()
                    val left = targetClip.copy(sourceEndUs = leftSourceEndUs)

                    val rightSourceStartUs = leftSourceEndUs
                    val right = targetClip.copy(
                        id = newClipId,
                        startPositionUs = splitPositionUs,
                        sourceStartUs = rightSourceStartUs
                    )
                    left to right
                }
                is TextOverlay -> {
                    val left = targetClip.copy(durationUs = splitOffsetUs)
                    val rightDurationUs = targetClip.durationUs - splitOffsetUs
                    val right = targetClip.copy(
                        id = newClipId,
                        startPositionUs = splitPositionUs,
                        durationUs = rightDurationUs
                    )
                    left to right
                }
                is OverlayClip -> {
                    val speed = if (targetClip.playbackSpeed > 0f) targetClip.playbackSpeed else 1.0f
                    val leftSourceEndUs = targetClip.sourceStartUs + (splitOffsetUs * speed).toLong()
                    val leftDurationUs = ((leftSourceEndUs - targetClip.sourceStartUs) / speed).toLong()
                    val left = targetClip.copy(
                        sourceEndUs = leftSourceEndUs,
                        durationUs = leftDurationUs
                    )
                    val rightDurationUs = ((targetClip.sourceEndUs - leftSourceEndUs) / speed).toLong()
                    val right = targetClip.copy(
                        id = newClipId,
                        startPositionUs = splitPositionUs,
                        sourceStartUs = leftSourceEndUs,
                        durationUs = rightDurationUs
                    )
                    left to right
                }
                is SubtitleClip -> {
                    val leftWords = targetClip.words.filter { it.startOffsetUs < splitOffsetUs }
                        .map { it.copy(endOffsetUs = it.endOffsetUs.coerceAtMost(splitOffsetUs)) }
                    val rightWords = targetClip.words.filter { it.endOffsetUs > splitOffsetUs }
                        .map {
                            it.copy(
                                startOffsetUs = (it.startOffsetUs - splitOffsetUs).coerceAtLeast(0L),
                                endOffsetUs = (it.endOffsetUs - splitOffsetUs).coerceAtLeast(10_000L)
                            )
                        }
                    val leftText = if (leftWords.isNotEmpty()) leftWords.joinToString(" ") { it.text } else targetClip.text
                    val rightText = if (rightWords.isNotEmpty()) rightWords.joinToString(" ") { it.text } else targetClip.text
                    val left = targetClip.copy(
                        text = leftText,
                        durationUs = splitOffsetUs,
                        words = leftWords
                    )
                    val rightDurationUs = targetClip.durationUs - splitOffsetUs
                    val right = targetClip.copy(
                        id = newClipId,
                        text = rightText,
                        startPositionUs = splitPositionUs,
                        durationUs = rightDurationUs,
                        words = rightWords
                    )
                    left to right
                }
            }

            createdLeftClip = leftClip
            createdRightClip = rightClip

            val updatedClips = track.clips
                .filterNot { it.id == clipId }
                .plus(listOf(leftClip, rightClip))
                .sortedBy { it.startPositionUs }

            track.copy(clips = updatedClips)
        }
    }

    override fun undo(project: Project): Project {
        val original = oldClip ?: return project
        val rightId = createdRightClip?.id ?: newClipId
        return project.updateTrack(trackId) { track ->
            val updatedClips = track.clips
                .filterNot { it.id == clipId || it.id == rightId }
                .plus(original)
                .sortedBy { it.startPositionUs }
            track.copy(clips = updatedClips)
        }
    }
}

class UpdateProjectCommand(
    private val transform: (Project) -> Project
) : TimelineCommand {
    private var previousProject: Project? = null

    override fun execute(project: Project): Project {
        if (previousProject == null) {
            previousProject = project
        }
        return transform(project)
    }

    override fun undo(project: Project): Project {
        return previousProject ?: project
    }
}

class BatchTimelineCommand(
    private val commands: List<TimelineCommand>
) : TimelineCommand {
    override fun execute(project: Project): Project {
        return commands.fold(project) { acc, cmd -> cmd.execute(acc) }
    }

    override fun undo(project: Project): Project {
        return commands.asReversed().fold(project) { acc, cmd -> cmd.undo(acc) }
    }
}

class ReplaceTrackClipsCommand(
    private val trackId: String,
    private val newClips: List<Clip>,
    private val newTrackTemplate: TimelineTrack? = null
) : TimelineCommand {
    private var previousClips: List<Clip>? = null
    private var createdTrack = false

    override fun execute(project: Project): Project {
        val existing = project.tracks.find { it.id == trackId }
        if (existing != null) {
            if (previousClips == null) {
                previousClips = existing.clips
            }
            return project.updateTrack(trackId) { track ->
                track.copy(clips = newClips.sortedBy { it.startPositionUs })
            }
        }
        val template = newTrackTemplate ?: return project
        createdTrack = true
        val newTrack = template.copy(clips = newClips.sortedBy { it.startPositionUs })
        return project.copy(tracks = (project.tracks + newTrack).sortedBy { it.order })
    }

    override fun undo(project: Project): Project {
        if (createdTrack) {
            return project.copy(tracks = project.tracks.filterNot { it.id == (newTrackTemplate?.id ?: trackId) })
        }
        val prev = previousClips ?: return project
        return project.updateTrack(trackId) { track ->
            track.copy(clips = prev.sortedBy { it.startPositionUs })
        }
    }
}

internal inline fun Project.updateTrack(
    trackId: String,
    transform: (TimelineTrack) -> TimelineTrack
): Project {
    val updatedTracks = tracks.map { track ->
        if (track.id == trackId) {
            transform(track)
        } else {
            track
        }
    }
    return copy(tracks = updatedTracks)
}
