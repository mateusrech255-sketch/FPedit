package br.com.fpagency.fpedit.data.assets

import androidx.annotation.Keep
import br.com.fpagency.fpedit.domain.assets.CloudCreativeAsset
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@Keep
@JsonClass(generateAdapter = true)
data class CloudAssetCatalogDto(
    @Json(name = "id") val id: String,
    @Json(name = "type") val type: String,
    @Json(name = "name") val name: String,
    @Json(name = "category") val category: String = "geral",
    @Json(name = "badge") val badge: String? = null,
    @Json(name = "accentHex") val accentHex: String = "#00D8F5",
    @Json(name = "previewColors") val previewColors: List<String> = emptyList(),
    @Json(name = "previewText") val previewText: String? = null,
    @Json(name = "isPro") val isPro: Boolean = false,
    @Json(name = "version") val version: Int = 1,
    @Json(name = "sizeBytes") val sizeBytes: Long = 0L,
    @Json(name = "sha256") val sha256: String? = null,
    @Json(name = "bundleUrl") val bundleUrl: String? = null,
    @Json(name = "extraFileUrl") val extraFileUrl: String? = null,
    @Json(name = "extraFileName") val extraFileName: String? = null
) {
    fun toDomain(): CloudCreativeAsset = CloudCreativeAsset(
        id = id,
        type = type,
        name = name,
        category = category,
        badge = badge,
        accentHex = accentHex,
        previewColors = previewColors,
        previewText = previewText,
        isPro = isPro,
        version = version,
        sizeBytes = sizeBytes,
        sha256 = sha256,
        bundleUrl = bundleUrl,
        extraFileUrl = extraFileUrl,
        extraFileName = extraFileName
    )
}

@Keep
@JsonClass(generateAdapter = true)
data class CloudAssetsCatalogResponse(
    @Json(name = "version") val version: Long = 0L,
    @Json(name = "assets") val assets: List<CloudAssetCatalogDto> = emptyList()
)
