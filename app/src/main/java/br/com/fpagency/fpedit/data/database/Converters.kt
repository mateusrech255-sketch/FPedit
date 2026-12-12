package br.com.fpagency.fpedit.data.database

import androidx.room.TypeConverter
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.Clip
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.VideoClip
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

class Converters {

    private val format = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        serializersModule = SerializersModule {
            polymorphic(Clip::class) {
                subclass(VideoClip::class)
                subclass(AudioClip::class)
                subclass(TextOverlay::class)
                subclass(OverlayClip::class)
                subclass(SubtitleClip::class)
            }
        }
    }

    @TypeConverter
    fun fromTracksList(tracks: List<TimelineTrack>): String {
        return format.encodeToString(tracks)
    }

    @TypeConverter
    fun toTracksList(data: String): List<TimelineTrack> {
        return format.decodeFromString(data)
    }

    @TypeConverter
    fun fromExportSettings(exportSettings: ExportSettings): String {
        return format.encodeToString(exportSettings)
    }

    @TypeConverter
    fun toExportSettings(data: String): ExportSettings {
        return format.decodeFromString(data)
    }
}
