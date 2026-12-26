package br.com.fpagency.fpedit.domain.timeline

import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.Clip
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class TimelineEngine(
    initialProject: Project = createDefaultProject(),
    val historyManager: TimelineHistoryManager = TimelineHistoryManager()
) {
    private val _project = MutableStateFlow(updateProjectDuration(initialProject))
    val projectState: StateFlow<Project> = _project.asStateFlow()

    private val _canUndoState = MutableStateFlow(false)
    val canUndoState: StateFlow<Boolean> = _canUndoState.asStateFlow()

    private val _canRedoState = MutableStateFlow(false)
    val canRedoState: StateFlow<Boolean> = _canRedoState.asStateFlow()

    val currentProject: Project
        get() = _project.value

    fun setProject(project: Project) {
        historyManager.clear()
        _project.value = updateProjectDuration(project)
        syncHistoryFlags()
    }

    fun splitClip(
        trackId: String,
        clipId: String,
        splitPositionUs: Long,
        newClipId: String = UUID.randomUUID().toString()
    ) {
        val command = SplitClipCommand(trackId, clipId, splitPositionUs, newClipId)
        executeCommand(command)
    }

    fun trimClip(trackId: String, clipId: String, newSourceStartUs: Long, newSourceEndUs: Long) {
        val command = TrimClipCommand(trackId, clipId, newSourceStartUs, newSourceEndUs)
        executeCommand(command)
    }

    fun addClip(trackId: String, clip: Clip) {
        val command = AddClipCommand(trackId, clip)
        executeCommand(command)
    }

    fun addClipOrCreateTrack(
        targetTrackId: String?,
        newTrackTemplate: TimelineTrack,
        clip: Clip
    ) {
        val command = AddClipOrCreateTrackCommand(targetTrackId, newTrackTemplate, clip)
        executeCommand(command)
    }

    fun addClipsBatch(commands: List<TimelineCommand>) {
        if (commands.isEmpty()) return
        executeCommand(BatchTimelineCommand(commands))
    }

    fun removeClip(trackId: String, clipId: String) {
        val command = RemoveClipCommand(trackId, clipId)
        executeCommand(command)
    }

    fun moveClip(trackId: String, clipId: String, newStartPositionUs: Long) {
        val command = MoveClipCommand(trackId, clipId, newStartPositionUs)
        executeCommand(command)
    }

    fun updateClip(
        trackId: String,
        clipId: String,
        rippleFollowingOnVideo: Boolean = true,
        transform: (Clip) -> Clip
    ) {
        val command = UpdateClipCommand(trackId, clipId, rippleFollowingOnVideo, transform)
        executeCommand(command)
    }

    fun updateProject(transform: (Project) -> Project) {
        val command = UpdateProjectCommand(transform)
        executeCommand(command)
    }

    fun replaceTrackClips(
        trackId: String,
        newClips: List<Clip>,
        newTrackTemplate: TimelineTrack? = null
    ) {
        executeCommand(ReplaceTrackClipsCommand(trackId, newClips, newTrackTemplate))
    }

    fun undo() {
        if (historyManager.canUndo()) {
            val updated = historyManager.undo(_project.value)
            _project.value = updateProjectDuration(updated)
            syncHistoryFlags()
        }
    }

    fun redo() {
        if (historyManager.canRedo()) {
            val updated = historyManager.redo(_project.value)
            _project.value = updateProjectDuration(updated)
            syncHistoryFlags()
        }
    }

    fun canUndo(): Boolean = historyManager.canUndo()

    fun canRedo(): Boolean = historyManager.canRedo()

    fun snapPosition(positionUs: Long, thresholdUs: Long = 100_000L): Long {
        val tracks = _project.value.tracks
        val snapPoints = mutableListOf<Long>()
        snapPoints.add(0L)
        for (track in tracks) {
            for (clip in track.clips) {
                snapPoints.add(clip.startPositionUs)
                snapPoints.add(clip.endPositionUs)
                when (clip) {
                    is VideoClip -> clip.beatMarkers.forEach { beat ->
                        snapPoints.add(clip.startPositionUs + beat.timeOffsetUs)
                    }
                    is AudioClip -> clip.beatMarkers.forEach { beat ->
                        snapPoints.add(clip.startPositionUs + beat.timeOffsetUs)
                    }
                    else -> Unit
                }
            }
        }

        var closestSnap: Long = positionUs
        var minDistance: Long = Long.MAX_VALUE

        for (snapPoint in snapPoints) {
            val distance = Math.abs(positionUs - snapPoint)
            if (distance <= thresholdUs && distance < minDistance) {
                minDistance = distance
                closestSnap = snapPoint
            }
        }

        return closestSnap
    }

    fun recalculateDuration(tracks: List<TimelineTrack>): Long {
        var maxEndUs = 0L
        for (track in tracks) {
            for (clip in track.clips) {
                val endUs = clip.endPositionUs
                if (endUs > maxEndUs) {
                    maxEndUs = endUs
                }
            }
        }
        return maxEndUs
    }

    private fun executeCommand(command: TimelineCommand) {
        val updatedProject = historyManager.pushAndExecute(command, _project.value)
        _project.value = updateProjectDuration(updatedProject)
        syncHistoryFlags()
    }

    private fun syncHistoryFlags() {
        _canUndoState.value = historyManager.canUndo()
        _canRedoState.value = historyManager.canRedo()
    }

    private fun syncPersistentTextOverlays(project: Project): Project {
        val videoDurationUs = project.tracks
            .filter { it.type == TrackType.VIDEO }
            .flatMap { it.clips }
            .maxOfOrNull { it.endPositionUs } ?: 0L
        if (videoDurationUs <= 0L) return project

        var anyTrackChanged = false
        val updatedTracks = project.tracks.map { track ->
            if (track.type != TrackType.TEXT) return@map track
            var trackChanged = false
            val updatedClips = track.clips.map { clip ->
                if (clip is TextOverlay && clip.isPersistent &&
                    (clip.startPositionUs != 0L || clip.durationUs != videoDurationUs)
                ) {
                    trackChanged = true
                    anyTrackChanged = true
                    clip.copy(startPositionUs = 0L, durationUs = videoDurationUs)
                } else {
                    clip
                }
            }
            if (trackChanged) track.copy(clips = updatedClips.sortedBy { it.startPositionUs }) else track
        }
        return if (anyTrackChanged) project.copy(tracks = updatedTracks) else project
    }

    private fun updateProjectDuration(project: Project): Project {
        val syncedProject = syncPersistentTextOverlays(project)
        val newDuration = recalculateDuration(syncedProject.tracks)
        return if (syncedProject.durationUs != newDuration) {
            syncedProject.copy(durationUs = newDuration, updatedAt = System.currentTimeMillis())
        } else {
            syncedProject.copy(updatedAt = System.currentTimeMillis())
        }
    }

    companion object {
        fun createDefaultProject(
            id: String = UUID.randomUUID().toString(),
            name: String = "Untitled Project"
        ): Project {
            return Project(
                id = id,
                name = name,
                thumbnail = null,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                durationUs = 0L,
                width = 1920,
                height = 1080,
                frameRate = 30,
                aspectRatio = 16f / 9f,
                tracks = emptyList(),
                exportSettings = ExportSettings(
                    format = "mp4",
                    resolution = "1080p",
                    frameRate = 30,
                    bitrate = 10_000_000,
                    codec = "h264",
                    watermarkEnabled = false,
                    aiUpscalingEnabled = false,
                    opticalFlowEnabled = false
                )
            )
        }
    }
}
