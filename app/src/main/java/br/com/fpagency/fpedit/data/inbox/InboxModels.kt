package br.com.fpagency.fpedit.data.inbox

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import java.util.Locale

@JsonClass(generateAdapter = true)
data class WorkerAvisosRequest(
    @param:Json(name = "action") val action: String = "getAvisosData",
    @param:Json(name = "idToken") val idToken: String
)

@JsonClass(generateAdapter = true)
data class WorkerAvisosResponse(
    @param:Json(name = "success") val success: Boolean = false,
    @param:Json(name = "data") val data: List<AvisoDto>? = null,
    @param:Json(name = "message") val message: String? = null
)

@JsonClass(generateAdapter = true)
data class AvisoDto(
    @param:Json(name = "id") val id: String? = null,
    @param:Json(name = "title") val title: String? = null,
    @param:Json(name = "date") val date: String? = null,
    @param:Json(name = "body") val body: String? = null,
    @param:Json(name = "type") val type: String? = null,
    @param:Json(name = "categoria") val categoria: String? = null,
    @param:Json(name = "category") val category: String? = null,
    @param:Json(name = "destino") val destino: String? = null
)

enum class AvisoType(val rawValue: String) {
    INFO("info"),
    NORMAL("normal"),
    ALTA("alta"),
    ATENCAO("atenção");

    companion object {
        fun fromRaw(type: String?): AvisoType {
            return when (type?.trim()?.lowercase(Locale.ROOT)) {
                "info", "informacao", "informação" -> INFO
                "normal", "baixa", "sucesso" -> NORMAL
                "alta", "urgente", "critica", "crítica", "danger", "erro" -> ALTA
                "atenção", "atencao", "warning", "alerta", "media", "média" -> ATENCAO
                else -> NORMAL
            }
        }
    }
}

data class Aviso(
    val id: String,
    val title: String,
    val date: String,
    val body: String,
    val type: AvisoType,
    val category: String,
    val isRead: Boolean = false
) {
    companion object {
        private val ALLOWED_CATEGORIES = setOf("fpedit", "todos", "all", "ambos")

        fun isCategoryAllowed(rawCategory: String?): Boolean {
            if (rawCategory.isNullOrBlank()) return false
            val normalized = rawCategory.trim().lowercase(Locale.ROOT)
            return ALLOWED_CATEGORIES.contains(normalized)
        }

        fun extractCategory(dto: AvisoDto): String? {
            return dto.categoria?.trim()?.takeIf { it.isNotBlank() }
                ?: dto.category?.trim()?.takeIf { it.isNotBlank() }
                ?: dto.destino?.trim()?.takeIf { it.isNotBlank() }
        }

        fun resolveId(dto: AvisoDto): String {
            val explicitId = dto.id?.trim()?.takeIf { it.isNotBlank() }
            if (explicitId != null) return explicitId
            val rawTitle = dto.title?.trim().orEmpty()
            val rawDate = dto.date?.trim().orEmpty()
            val rawBody = dto.body?.trim().orEmpty()
            return "${rawTitle.hashCode()}_${rawDate.hashCode()}_${rawBody.hashCode()}"
        }

        fun fromDtoOrNull(dto: AvisoDto, readIds: Set<String> = emptySet()): Aviso? {
            val rawCategory = extractCategory(dto)
            if (!isCategoryAllowed(rawCategory)) return null
            val cleanTitle = dto.title?.trim()?.takeIf { it.isNotBlank() } ?: return null
            val cleanDate = dto.date?.trim().orEmpty()
            val rawBody = dto.body.orEmpty()
            val resolvedId = resolveId(dto)

            return Aviso(
                id = resolvedId,
                title = cleanTitle,
                date = cleanDate,
                body = rawBody,
                type = AvisoType.fromRaw(dto.type),
                category = rawCategory!!.trim().lowercase(Locale.ROOT),
                isRead = readIds.contains(resolvedId)
            )
        }
    }
}
