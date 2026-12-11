package com.apex.stream

data class CatalogItem(
    val id: String,
    val type: String,
    val name: String,
    val poster: String?,
    val background: String?,
    val description: String?,
    val year: String?
)

data class StreamChoice(
    val name: String,
    val title: String,
    val url: String,
    val subtitles: List<SubtitleChoice>,
    val infoHash: String? = null,
    val fileIdx: Int? = null,
    val requestHeaders: Map<String, String> = emptyMap(),
    val mimeType: String? = null
) {
    val canPlayDirectly: Boolean get() = url.startsWith("https://") || url.startsWith("http://")
}

data class SubtitleChoice(
    val id: String,
    val url: String,
    val language: String,
    val label: String
)

data class ResolvedTitle(val summary: String, val streams: List<StreamChoice>)
