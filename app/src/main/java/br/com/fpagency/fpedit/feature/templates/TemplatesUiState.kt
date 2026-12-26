package br.com.fpagency.fpedit.feature.templates

import br.com.fpagency.fpedit.data.templates.VideoTemplate

object TemplateCategories {
    const val ALL = "Todos"
    val items = listOf(
        ALL,
        "Kwai Cut",
        "Narrastars",
        "Reels & TikTok",
        "Beat & Transições",
        "Legendas Dinâmicas",
        "Ganchos de Retenção"
    )
}

data class TemplatesUiState(
    val isLoading: Boolean = true,
    val isCreatingProject: Boolean = false,
    val templates: List<VideoTemplate> = emptyList(),
    val filteredTemplates: List<VideoTemplate> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: String = TemplateCategories.ALL,
    val selectedTemplateForPreview: VideoTemplate? = null,
    val pendingTemplateAfterAd: VideoTemplate? = null,
    val errorMessage: String? = null,
    val currentUserId: String? = null
)
