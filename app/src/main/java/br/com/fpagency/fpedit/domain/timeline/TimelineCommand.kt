package br.com.fpagency.fpedit.domain.timeline

import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.BeatMarkerHelper
import br.com.fpagency.fpedit.domain.model.Clip
import br.com.fpagency.fpedit.domain.model.KeyframeInterpolator
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.StabilizationInterpolator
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
    private var previousTracks: List<TimelineTrack>? = null

    override fun execute(project: Project): Project {
        val targetTrack = project.tracks.find { it.id == trackId } ?: return project
        val targetClip = targetTrack.clips.find { it.id == clipId } ?: return project
        if (previousTracks == null) {
            previousTracks = project.tracks
        }

        val removedDuration = targetClip.durationUs
        val shiftedLinkGroups = if (targetTrack.type == TrackType.VIDEO) {
            targetTrack.clips
                .filter { it.id != clipId && it.startPositionUs > targetClip.startPositionUs }
                .mapNotNull { it.linkGroupId }
                .toSet()
        } else {
            emptySet()
        }

        val afterRemove = project.tracks.map { track ->
            when {
                track.id == trackId -> {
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
                shiftedLinkGroups.isNotEmpty() && track.type != TrackType.VIDEO -> {
                    track.copy(
                        clips = track.clips.map { c ->
                            if (c.linkGroupId != null && c.linkGroupId in shiftedLinkGroups) {
                                c.withStartPosition((c.startPositionUs - removedDuration).coerceAtLeast(0L))
                            } else {
                                c
                            }
                        }.sortedBy { it.startPositionUs }
                    )
                }
                else -> track
            }
        }
        return project.copy(tracks = cleanupSingletonLinkGroups(afterRemove))
    }

    override fun undo(project: Project): Project {
        val prev = previousTracks ?: return project
        return project.copy(tracks = prev)
    }
}

class UpdateClipCommand(
    val trackId: String,
    val clipId: String,
    val rippleFollowingOnVideo: Boolean = true,
    private val transform: (Clip) -> Clip
) : TimelineCommand {
    private var previousTracks: List<TimelineTrack>? = null

    override fun execute(project: Project): Project {
        val targetTrack = project.tracks.find { it.id == trackId } ?: return project
        val targetClip = targetTrack.clips.find { it.id == clipId } ?: return project
        if (previousTracks == null) {
            previousTracks = project.tracks
        }

        val updatedClip = transform(targetClip)
        val deltaDurationUs = updatedClip.durationUs - targetClip.durationUs
        val shouldRipple = rippleFollowingOnVideo &&
            targetTrack.type == TrackType.VIDEO &&
            deltaDurationUs != 0L

        val shiftedLinkGroups = if (shouldRipple) {
            targetTrack.clips
                .filter { it.id != clipId && it.startPositionUs > targetClip.startPositionUs }
                .mapNotNull { it.linkGroupId }
                .toSet()
        } else {
            emptySet()
        }

        val updatedTracks = project.tracks.map { track ->
            when {
                track.id == trackId -> {
                    val updatedClips = track.clips.map { c ->
                        when {
                            c.id == clipId -> updatedClip
                            shouldRipple && c.startPositionUs > targetClip.startPositionUs -> {
                                c.withStartPosition((c.startPositionUs + deltaDurationUs).coerceAtLeast(0L))
                            }
                            else -> c
                        }
                    }.sortedBy { it.startPositionUs }
                    track.copy(clips = updatedClips)
                }
                shiftedLinkGroups.isNotEmpty() && track.type != TrackType.VIDEO -> {
                    track.copy(
                        clips = track.clips.map { c ->
                            if (c.linkGroupId != null && c.linkGroupId in shiftedLinkGroups) {
                                c.withStartPosition((c.startPositionUs + deltaDurationUs).coerceAtLeast(0L))
                            } else {
                                c
                            }
                        }.sortedBy { it.startPositionUs }
                    )
                }
                else -> track
            }
        }
        return project.copy(tracks = updatedTracks)
    }

    override fun undo(project: Project): Project {
        val prev = previousTracks ?: return project
        return project.copy(tracks = prev)
    }
}

class MoveClipCommand(
    val trackId: String,
    val clipId: String,
    val newStartPositionUs: Long
) : TimelineCommand {
    private var previousTracks: List<TimelineTrack>? = null

    override fun execute(project: Project): Project {
        val sourceTrack = project.tracks.find { it.id == trackId } ?: return project
        val clipToMove = sourceTrack.clips.find { it.id == clipId } ?: return project
        if (previousTracks == null) {
            previousTracks = project.tracks
        }

        val groupId = clipToMove.linkGroupId
        val safeStart = newStartPositionUs.coerceAtLeast(0L)
        val rawDeltaUs = safeStart - clipToMove.startPositionUs

        if (groupId == null) {
            return project.updateTrack(trackId) { track ->
                val movedClip = when (clipToMove) {
                    is TextOverlay -> clipToMove.copy(startPositionUs = safeStart, isPersistent = false)
                    else -> clipToMove.withStartPosition(safeStart)
                }
                val updatedClips = track.clips.map { if (it.id == clipId) movedClip else it }
                    .sortedBy { it.startPositionUs }
                track.copy(clips = updatedClips)
            }
        }

        val linkedClips = project.tracks.flatMap { it.clips }.filter { it.linkGroupId == groupId }
        val minAllowedDelta = linkedClips.maxOfOrNull { -it.startPositionUs } ?: rawDeltaUs
        val deltaUs = rawDeltaUs.coerceAtLeast(minAllowedDelta)

        val updatedTracks = project.tracks.map { track ->
            var changed = false
            val newClips = track.clips.map { c ->
                if (c.linkGroupId == groupId) {
                    changed = true
                    val shiftedStart = (c.startPositionUs + deltaUs).coerceAtLeast(0L)
                    when (c) {
                        is TextOverlay -> c.copy(startPositionUs = shiftedStart, isPersistent = false)
                        else -> c.withStartPosition(shiftedStart)
                    }
                } else {
                    c
                }
            }
            if (changed) track.copy(clips = newClips.sortedBy { it.startPositionUs }) else track
        }
        return project.copy(tracks = updatedTracks)
    }

    override fun undo(project: Project): Project {
        val prev = previousTracks ?: return project
        return project.copy(tracks = prev)
    }
}

class TrimClipCommand(
    val trackId: String,
    val clipId: String,
    val newSourceStartUs: Long,
    val newSourceEndUs: Long
) : TimelineCommand {
    private var previousTracks: List<TimelineTrack>? = null

    override fun execute(project: Project): Project {
        val targetTrack = project.tracks.find { it.id == trackId } ?: return project
        val targetClip = targetTrack.clips.find { it.id == clipId } ?: return project
        if (previousTracks == null) {
            previousTracks = project.tracks
        }

        val safeEndUs = newSourceEndUs.coerceAtLeast(newSourceStartUs + 100_000L)
        val trimmedClip = when (targetClip) {
            is VideoClip -> {
                val speed = if (targetClip.playbackSpeed > 0f) targetClip.playbackSpeed else 1.0f
                val newDurationUs = ((safeEndUs - newSourceStartUs) / speed).toLong().coerceAtLeast(100_000L)
                val deltaStartUs = ((newSourceStartUs - targetClip.sourceStartUs) / speed).toLong()
                targetClip.copy(
                    sourceStartUs = newSourceStartUs,
                    sourceEndUs = safeEndUs,
                    durationUs = newDurationUs,
                    keyframes = KeyframeInterpolator.trimKeyframes(targetClip.keyframes, deltaStartUs, newDurationUs),
                    beatMarkers = BeatMarkerHelper.trimBeats(targetClip.beatMarkers, deltaStartUs, newDurationUs),
                    stabilization = StabilizationInterpolator.trimSamples(targetClip.stabilization, deltaStartUs, newDurationUs)
                )
            }
            is AudioClip -> {
                val speed = if (targetClip.playbackSpeed > 0f) targetClip.playbackSpeed else 1.0f
                val newDurationUs = ((safeEndUs - newSourceStartUs) / speed).toLong().coerceAtLeast(100_000L)
                val deltaStartUs = ((newSourceStartUs - targetClip.sourceStartUs) / speed).toLong()
                targetClip.copy(
                    sourceStartUs = newSourceStartUs,
                    sourceEndUs = safeEndUs,
                    beatMarkers = BeatMarkerHelper.trimBeats(targetClip.beatMarkers, deltaStartUs, newDurationUs)
                )
            }
            is TextOverlay -> {
                val newDurationUs = (safeEndUs - newSourceStartUs).coerceAtLeast(100_000L)
                targetClip.copy(
                    durationUs = newDurationUs,
                    isPersistent = false,
                    keyframes = KeyframeInterpolator.trimKeyframes(targetClip.keyframes, 0L, newDurationUs)
                )
            }
            is OverlayClip -> {
                val speed = if (targetClip.playbackSpeed > 0f) targetClip.playbackSpeed else 1.0f
                val newDurationUs = ((safeEndUs - newSourceStartUs) / speed).toLong().coerceAtLeast(100_000L)
                val deltaStartUs = ((newSourceStartUs - targetClip.sourceStartUs) / speed).toLong()
                targetClip.copy(
                    sourceStartUs = newSourceStartUs,
                    sourceEndUs = safeEndUs,
                    durationUs = newDurationUs,
                    keyframes = KeyframeInterpolator.trimKeyframes(targetClip.keyframes, deltaStartUs, newDurationUs)
                )
            }
            is SubtitleClip -> {
                val newDurationUs = (safeEndUs - newSourceStartUs).coerceAtLeast(100_000L)
                targetClip.copy(durationUs = newDurationUs)
            }
        }

        val deltaDurationUs = trimmedClip.durationUs - targetClip.durationUs
        val shouldRipple = targetTrack.type == TrackType.VIDEO && deltaDurationUs != 0L
        val shiftedLinkGroups = if (shouldRipple) {
            targetTrack.clips
                .filter { it.id != clipId && it.startPositionUs > targetClip.startPositionUs }
                .mapNotNull { it.linkGroupId }
                .toSet()
        } else {
            emptySet()
        }

        val updatedTracks = project.tracks.map { track ->
            when {
                track.id == trackId -> {
                    val updatedClips = track.clips.map { c ->
                        when {
                            c.id == clipId -> trimmedClip
                            shouldRipple && c.startPositionUs > targetClip.startPositionUs -> {
                                c.withStartPosition((c.startPositionUs + deltaDurationUs).coerceAtLeast(0L))
                            }
                            else -> c
                        }
                    }.sortedBy { it.startPositionUs }
                    track.copy(clips = updatedClips)
                }
                shiftedLinkGroups.isNotEmpty() && track.type != TrackType.VIDEO -> {
                    track.copy(
                        clips = track.clips.map { c ->
                            if (c.linkGroupId != null && c.linkGroupId in shiftedLinkGroups) {
                                c.withStartPosition((c.startPositionUs + deltaDurationUs).coerceAtLeast(0L))
                            } else {
                                c
                            }
                        }.sortedBy { it.startPositionUs }
                    )
                }
                else -> track
            }
        }
        return project.copy(tracks = updatedTracks)
    }

    override fun undo(project: Project): Project {
        val prev = previousTracks ?: return project
        return project.copy(tracks = prev)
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
                    val (leftKfs, rightKfs) = KeyframeInterpolator.splitKeyframes(
                        keyframes = targetClip.keyframes,
                        splitOffsetUs = splitOffsetUs,
                        fallback = KeyframeInterpolator.baseTransformOf(targetClip)!!
                    )
                    val (leftBeats, rightBeats) = BeatMarkerHelper.splitBeats(targetClip.beatMarkers, splitOffsetUs)
                    val (leftStab, rightStab) = StabilizationInterpolator.splitSamples(targetClip.stabilization, splitOffsetUs)

                    val left = targetClip.copy(
                        sourceEndUs = leftSourceEndUs,
                        durationUs = leftDurationUs,
                        keyframes = leftKfs,
                        beatMarkers = leftBeats,
                        stabilization = leftStab,
                        animation = targetClip.animation.copy(outPresetId = "none")
                    )

                    val rightSourceStartUs = leftSourceEndUs
                    val rightDurationUs = ((targetClip.sourceEndUs - rightSourceStartUs) / speed).toLong()

                    val right = targetClip.copy(
                        id = newClipId,
                        startPositionUs = splitPositionUs,
                        sourceStartUs = rightSourceStartUs,
                        durationUs = rightDurationUs,
                        keyframes = rightKfs,
                        beatMarkers = rightBeats,
                        stabilization = rightStab,
                        transitionIn = null,
                        animation = targetClip.animation.copy(inPresetId = "none"),
                        linkGroupId = null
                    )
                    left to right
                }
                is AudioClip -> {
                    val speed = if (targetClip.playbackSpeed > 0f) targetClip.playbackSpeed else 1.0f
                    val leftSourceEndUs = targetClip.sourceStartUs + (splitOffsetUs * speed).toLong()
                    val (leftBeats, rightBeats) = BeatMarkerHelper.splitBeats(targetClip.beatMarkers, splitOffsetUs)
                    val left = targetClip.copy(
                        sourceEndUs = leftSourceEndUs,
                        beatMarkers = leftBeats
                    )

                    val rightSourceStartUs = leftSourceEndUs
                    val right = targetClip.copy(
                        id = newClipId,
                        startPositionUs = splitPositionUs,
                        sourceStartUs = rightSourceStartUs,
                        beatMarkers = rightBeats,
                        linkGroupId = null
                    )
                    left to right
                }
                is TextOverlay -> {
                    val (leftKfs, rightKfs) = KeyframeInterpolator.splitKeyframes(
                        keyframes = targetClip.keyframes,
                        splitOffsetUs = splitOffsetUs,
                        fallback = KeyframeInterpolator.baseTransformOf(targetClip)!!
                    )
                    val left = targetClip.copy(
                        durationUs = splitOffsetUs,
                        isPersistent = false,
                        keyframes = leftKfs
                    )
                    val rightDurationUs = targetClip.durationUs - splitOffsetUs
                    val right = targetClip.copy(
                        id = newClipId,
                        startPositionUs = splitPositionUs,
                        durationUs = rightDurationUs,
                        isPersistent = false,
                        keyframes = rightKfs,
                        linkGroupId = null
                    )
                    left to right
                }
                is OverlayClip -> {
                    val speed = if (targetClip.playbackSpeed > 0f) targetClip.playbackSpeed else 1.0f
                    val leftSourceEndUs = targetClip.sourceStartUs + (splitOffsetUs * speed).toLong()
                    val leftDurationUs = ((leftSourceEndUs - targetClip.sourceStartUs) / speed).toLong()
                    val (leftKfs, rightKfs) = KeyframeInterpolator.splitKeyframes(
                        keyframes = targetClip.keyframes,
                        splitOffsetUs = splitOffsetUs,
                        fallback = KeyframeInterpolator.baseTransformOf(targetClip)!!
                    )
                    val left = targetClip.copy(
                        sourceEndUs = leftSourceEndUs,
                        durationUs = leftDurationUs,
                        keyframes = leftKfs,
                        animation = targetClip.animation.copy(outPresetId = "none")
                    )
                    val rightDurationUs = ((targetClip.sourceEndUs - leftSourceEndUs) / speed).toLong()
                    val right = targetClip.copy(
                        id = newClipId,
                        startPositionUs = splitPositionUs,
                        sourceStartUs = leftSourceEndUs,
                        durationUs = rightDurationUs,
                        keyframes = rightKfs,
                        animation = targetClip.animation.copy(inPresetId = "none"),
                        linkGroupId = null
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
                        words = rightWords,
                        linkGroupId = null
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

private fun cleanupSingletonLinkGroups(tracks: List<TimelineTrack>): List<TimelineTrack> {
    val counts = mutableMapOf<String, Int>()
    for (track in tracks) {
        for (clip in track.clips) {
            val gid = clip.linkGroupId ?: continue
            counts[gid] = (counts[gid] ?: 0) + 1
        }
    }
    val orphans = counts.filterValues { it < 2 }.keys
    if (orphans.isEmpty()) return tracks
    return tracks.map { track ->
        if (track.clips.none { it.linkGroupId in orphans }) track
        else track.copy(
            clips = track.clips.map { clip ->
                if (clip.linkGroupId in orphans) clip.withLinkGroupId(null) else clip
            }
        )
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
