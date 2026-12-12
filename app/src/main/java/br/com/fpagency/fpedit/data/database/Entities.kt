package br.com.fpagency.fpedit.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.Project

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val thumbnail: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val durationUs: Long,
    val width: Int,
    val height: Int,
    val frameRate: Int,
    val aspectRatio: Float,
    val tracks: List<TimelineTrack>,
    val exportSettings: ExportSettings
) {
    fun toDomain(): Project {
        return Project(
            id = id,
            name = name,
            thumbnail = thumbnail,
            createdAt = createdAt,
            updatedAt = updatedAt,
            durationUs = durationUs,
            width = width,
            height = height,
            frameRate = frameRate,
            aspectRatio = aspectRatio,
            tracks = tracks,
            exportSettings = exportSettings
        )
    }

    companion object {
        fun fromDomain(project: Project): ProjectEntity {
            return ProjectEntity(
                id = project.id,
                name = project.name,
                thumbnail = project.thumbnail,
                createdAt = project.createdAt,
                updatedAt = project.updatedAt,
                durationUs = project.durationUs,
                width = project.width,
                height = project.height,
                frameRate = project.frameRate,
                aspectRatio = project.aspectRatio,
                tracks = project.tracks,
                exportSettings = project.exportSettings
            )
        }
    }
}