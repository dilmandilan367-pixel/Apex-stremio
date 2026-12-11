package com.apex.stream

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
fun CatalogBrowser(
    mediaType: String,
    addonUrls: List<String>,
    onPlay: (StreamChoice) -> Unit
) {
    val catalogItems = remember(mediaType, addonUrls) { mutableStateListOf<CatalogItem>() }
    val availableStreams = remember(mediaType, addonUrls) { mutableStateListOf<StreamChoice>() }
    var loading by remember(mediaType, addonUrls) { mutableStateOf(true) }
    var resolving by remember(mediaType, addonUrls) { mutableStateOf(false) }
    var status by remember(mediaType, addonUrls) { mutableStateOf("Loading catalogs from your add-ons…") }
    var selectedItem by remember(mediaType, addonUrls) { mutableStateOf<CatalogItem?>(null) }
    var searchQuery by remember(mediaType, addonUrls) { mutableStateOf("") }

    LaunchedEffect(mediaType, addonUrls) {
        loading = true
        catalogItems.clear()
        val result = withContext(Dispatchers.IO) { loadCatalogItems(mediaType, addonUrls) }
        result.onSuccess { found ->
            catalogItems.addAll(found)
            status = if (found.isEmpty()) "No catalogs were returned for this category." else ""
        }.onFailure { error ->
            status = error.message ?: "Catalog request failed."
        }
        loading = false
    }

    LaunchedEffect(selectedItem) {
        val item = selectedItem ?: return@LaunchedEffect
        resolving = true
        availableStreams.clear()
        status = "Loading full metadata and resolving sources for ${item.name}…"
        val result = withContext(Dispatchers.IO) { loadMetadataAndStreams(item, addonUrls) }
        result.onSuccess { resolved ->
            availableStreams.addAll(resolved.streams)
            status = resolved.summary
            if (resolved.streams.isEmpty()) {
                status += "  No direct HTTP(S) streams were returned."
            }
        }.onFailure { error ->
            status = error.message ?: "Could not resolve this title."
        }
        resolving = false
    }

    Column {
        Text(if (mediaType == "movie") "MOVIES" else "SERIES", color = Color.White, fontSize = 27.sp)
        Spacer(Modifier.height(5.dp))
        Text("Catalogs provided by your installed community add-ons.", color = Color(0xFF9AA8CB), fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        if (!loading && availableStreams.isEmpty()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search movies and series") }
            )
            Spacer(Modifier.height(10.dp))
        }
        if (loading || resolving) {
            CircularProgressIndicator(color = Color(0xFFAFC0FF))
            Spacer(Modifier.height(8.dp))
            Text(status, color = Color(0xFF9AA8CB), fontSize = 12.sp)
        } else if (availableStreams.isNotEmpty()) {
            Text(status, color = Color.White, fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            Text("CHOOSE A SOURCE", color = Color(0xFFB7C5F5), fontSize = 11.sp)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(availableStreams) { stream ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onPlay(stream) },
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF171F35)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(stream.name.ifBlank { "Stream" }, color = Color.White, fontSize = 15.sp)
                            Text(stream.title, color = Color(0xFF9AA8CB), fontSize = 12.sp)
                            Text(
                                if (stream.subtitles.isEmpty()) "No external subtitles" else "${stream.subtitles.size} subtitle track(s)",
                                color = Color(0xFFB7C5F5),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
            Button(onClick = { selectedItem = null; availableStreams.clear(); status = "" }) {
                Text("Back to catalog")
            }
        } else if (catalogItems.isEmpty()) {
            Text(status, color = Color(0xFF9AA8CB), fontSize = 13.sp)
        } else {
            if (status.isNotBlank()) {
                Text(status, color = Color(0xFFB7C5F5), fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
            }
            val filteredItems = catalogItems.filter {
                searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true)
            }
            if (filteredItems.isEmpty()) {
                Text("No titles match your search.", color = Color(0xFF9AA8CB), fontSize = 13.sp)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(filteredItems, key = { "${it.type}:${it.id}" }) { item ->
                        CatalogCard(item = item, onClick = { selectedItem = item })
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogCard(item: CatalogItem, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF171F35))
    ) {
        Row(Modifier.padding(10.dp)) {
            AsyncImage(
                model = item.poster,
                contentDescription = item.name,
                modifier = Modifier.width(82.dp).height(118.dp),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.name, color = Color.White, fontSize = 16.sp)
                item.year?.let { Text(it, color = Color(0xFFB7C5F5), fontSize = 11.sp) }
                Spacer(Modifier.height(6.dp))
                Text(
                    item.description ?: "Tap to load full metadata and available streams.",
                    color = Color(0xFF9AA8CB),
                    fontSize = 12.sp,
                    maxLines = 5
                )
            }
        }
    }
}

private fun loadCatalogItems(mediaType: String, addonUrls: List<String>): Result<List<CatalogItem>> = runCatching {
    val output = mutableListOf<CatalogItem>()
    addonUrls.forEach { addonUrl ->
        runCatching {
            val manifestUrl = normalizeManifestUrl(addonUrl)
            val manifestText = ApexNative.fetchManifestJson(manifestUrl)
            val parsed = ApexNative.validate(manifestText)
            require(parsed.optBoolean("ok")) { parsed.optString("error", "Invalid add-on manifest") }
            val catalogs = JSONObject(manifestText).optJSONArray("catalogs") ?: return@runCatching
            for (index in 0 until catalogs.length()) {
                val catalog = catalogs.optJSONObject(index) ?: continue
                if (catalog.optString("type") != mediaType) continue
                val catalogId = catalog.optString("id")
                if (catalogId.isBlank()) continue
                val metas = ApexNative.fetchResourceJson(manifestUrl, "catalog", mediaType, catalogId)
                    .optJSONArray("metas") ?: continue
                for (metaIndex in 0 until metas.length()) {
                    val meta = metas.optJSONObject(metaIndex) ?: continue
                    val id = meta.optString("id")
                    if (id.isBlank()) continue
                    output.add(
                        CatalogItem(
                            id = id,
                            type = meta.optString("type", mediaType),
                            name = meta.optString("name", "Untitled"),
                            poster = meta.optString("poster").takeIf { it.startsWith("https://") },
                            background = meta.optString("background").takeIf { it.startsWith("https://") },
                            description = meta.optString("description").takeIf { it.isNotBlank() },
                            year = meta.optString("releaseInfo").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        }
    }
    output.distinctBy { it.id }
}

private fun loadMetadataAndStreams(item: CatalogItem, addonUrls: List<String>): Result<ResolvedTitle> = runCatching {
    for (addonUrl in addonUrls) {
        val attempt = runCatching {
            val manifestUrl = normalizeManifestUrl(addonUrl)
            val manifest = JSONObject(ApexNative.fetchManifestJson(manifestUrl))
            require(manifest.optString("id").isNotBlank()) { "Invalid add-on manifest" }
            val metadata = runCatching {
                ApexNative.fetchResourceJson(manifestUrl, "meta", item.type, item.id).optJSONObject("meta")
            }.getOrNull()
            val resolvedId = metadata?.optString("id")?.takeIf { it.isNotBlank() } ?: item.id
            val resolvedType = metadata?.optString("type")?.takeIf { it.isNotBlank() } ?: item.type
            val streams = ApexNative.fetchResourceJson(manifestUrl, "stream", resolvedType, resolvedId)
                .optJSONArray("streams")
                ?: throw IllegalStateException("No streams in add-on response")
            val externalSubtitles = runCatching {
                parseSubtitles(
                    ApexNative.fetchResourceJson(manifestUrl, "subtitles", resolvedType, resolvedId)
                        .optJSONArray("subtitles")
                )
            }.getOrDefault(emptyList())
            val found = mutableListOf<StreamChoice>()
            for (index in 0 until streams.length()) {
                val stream = streams.optJSONObject(index) ?: continue
                val url = stream.optString("url")
                if (!url.startsWith("https://")) continue
                val subtitles = mutableListOf<SubtitleChoice>()
                val subtitleArray = stream.optJSONArray("subtitles") ?: org.json.JSONArray()
                for (subtitleIndex in 0 until subtitleArray.length()) {
                    val subtitle = subtitleArray.optJSONObject(subtitleIndex) ?: continue
                    val subtitleUrl = subtitle.optString("url")
                    if (subtitleUrl.startsWith("https://")) {
                        subtitles.add(
                            SubtitleChoice(
                                id = subtitle.optString("id"),
                                url = subtitleUrl,
                                language = subtitle.optString("lang"),
                                label = subtitle.optString("label").ifBlank { subtitle.optString("lang") }
                            )
                        )
                    }
                }
                found.add(
                    StreamChoice(
                        name = stream.optString("name", "Stream"),
                        title = stream.optString("title", "Available stream"),
                        url = url,
                        subtitles = (subtitles + externalSubtitles).distinctBy { it.id.ifBlank { it.url } }
                    )
                )
            }
            val summary = metadata?.let { meta ->
                listOfNotNull(
                    meta.optString("name").takeIf { it.isNotBlank() },
                    meta.optString("releaseInfo").takeIf { it.isNotBlank() },
                    meta.optString("runtime").takeIf { it.isNotBlank() },
                    meta.optString("imdbRating").takeIf { it.isNotBlank() }?.let { "IMDb $it" },
                    meta.optJSONArray("genres")?.let { genres ->
                        (0 until genres.length()).map { genres.optString(it) }.joinToString(", ")
                    },
                    meta.optJSONArray("director")?.let { directors ->
                        (0 until directors.length()).map { directors.optString(it) }.joinToString(", ")
                    },
                    meta.optJSONArray("cast")?.let { cast ->
                        "Cast: " + (0 until cast.length()).take(5).map { cast.optString(it) }.joinToString(", ")
                    },
                    meta.optString("description").takeIf { it.isNotBlank() }
                ).filter { it.isNotBlank() }.joinToString(" • ")
            }.orEmpty().ifBlank { item.name + (item.description?.let { " • $it" } ?: "") }
            ResolvedTitle(summary, found)
        }
        val resolved = attempt.getOrNull()
        if (resolved != null && resolved.streams.isNotEmpty()) return@runCatching resolved
    }
    throw IllegalStateException("No direct HTTPS streams were returned by your installed add-ons.")
}

private fun parseSubtitles(array: org.json.JSONArray?): List<SubtitleChoice> {
    val result = mutableListOf<SubtitleChoice>()
    if (array == null) return result
    for (index in 0 until array.length()) {
        val subtitle = array.optJSONObject(index) ?: continue
        val url = subtitle.optString("url")
        if (!url.startsWith("https://")) continue
        result.add(
            SubtitleChoice(
                id = subtitle.optString("id"),
                url = url,
                language = subtitle.optString("lang"),
                label = subtitle.optString("label").ifBlank { subtitle.optString("lang") }
            )
        )
    }
    return result
}

private fun normalizeManifestUrl(input: String): String {
    val value = input.trim()
    require(value.startsWith("https://")) { "Apex currently requires HTTPS add-ons." }
    return if (value.endsWith("/manifest.json")) value else value.trimEnd('/') + "/manifest.json"
}


