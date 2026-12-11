package com.apex.stream

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

private val CatalogBg = Color(0xFF111326)
private val CatalogMuted = Color(0xFF9DA2C2)

@Composable
fun CatalogBrowser(
    mediaType: String,
    addonUrls: List<String>,
    searchQuery: String = "",
    initialItemId: String = "",
    onTitlePicked: (CatalogItem) -> Unit = {},
    onPlay: (StreamChoice) -> Unit
) {
    val catalogItems = remember(mediaType, addonUrls) { mutableStateListOf<CatalogItem>() }
    val availableStreams = remember(mediaType, addonUrls) { mutableStateListOf<StreamChoice>() }
    var loading by remember(mediaType, addonUrls) { mutableStateOf(true) }
    var resolving by remember(mediaType, addonUrls) { mutableStateOf(false) }
    var status by remember(mediaType, addonUrls) { mutableStateOf("Loading catalogs…") }
    var selectedItem by remember(mediaType, addonUrls) { mutableStateOf<CatalogItem?>(null) }

    LaunchedEffect(mediaType, addonUrls) {
        loading = true
        catalogItems.clear()
        val result = withContext(Dispatchers.IO) { loadCatalogItems(mediaType, addonUrls) }
        result.onSuccess { found ->
            catalogItems.addAll(found)
            status = if (found.isEmpty()) "No titles returned. ${addonUrls.size} add-ons checked. Open Add-ons to retry Cinemeta, or check your connection." else ""
        }.onFailure { status = it.message ?: "Catalog request failed." }
        loading = false
    }

    LaunchedEffect(catalogItems.size, initialItemId) {
        if (selectedItem == null && initialItemId.isNotBlank()) {
            catalogItems.firstOrNull { it.id == initialItemId }?.let { selectedItem = it }
        }
    }

    LaunchedEffect(selectedItem, addonUrls) {
        val item = selectedItem ?: return@LaunchedEffect
        resolving = true
        availableStreams.clear()
        status = "Finding details and sources for ${item.name}…"
        val result = withContext(Dispatchers.IO) { loadMetadataAndStreams(item, addonUrls) }
        result.onSuccess {
            availableStreams.addAll(it.streams)
            status = it.summary + if (it.streams.isEmpty()) " • No playable direct streams found." else ""
        }.onFailure { status = it.message ?: "Could not resolve this title." }
        resolving = false
    }

    val filtered = catalogItems.filter { searchQuery.isBlank() || it.name.contains(searchQuery, true) }
    if (loading || resolving) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(color = Color(0xFF9A8CFF))
            Text(status, color = CatalogMuted, fontSize = 12.sp)
        }
    } else if (selectedItem != null) {
        val item = selectedItem!!
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Box(Modifier.fillMaxWidth().height(190.dp)) {
                    if (item.background != null) AsyncImage(item.background, null, Modifier.fillMaxWidth().height(190.dp), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxWidth().height(190.dp).background(Brush.verticalGradient(listOf(Color.Transparent, CatalogBg))))
                    Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                        Text(item.name, color = Color.White, fontSize = 25.sp)
                        Text(item.year.orEmpty(), color = Color(0xFFC2B8FF), fontSize = 12.sp)
                    }
                }
                Text(item.description ?: status, color = CatalogMuted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 6.dp))
                Text("SOURCES", color = Color(0xFFBDB4FF), fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
            }
            if (availableStreams.isEmpty()) item {
                Text(status, color = CatalogMuted, fontSize = 12.sp)
            }
            items(availableStreams) { stream ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable(enabled = stream.canPlayDirectly) { onPlay(stream) },
                    colors = CardDefaults.cardColors(containerColor = CatalogBg),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stream.name.ifBlank { "Stream" }, color = Color.White, fontSize = 14.sp)
                            Text(stream.title, color = CatalogMuted, fontSize = 11.sp)
                        }
                        Text(if (stream.canPlayDirectly) "PLAY  ▶" else "P2P SOURCE · NOT PLAYABLE YET", color = if (stream.canPlayDirectly) Color(0xFFBDB4FF) else Color(0xFFFFC27A), fontSize = 10.sp)
                    }
                }
            }
            item { Button(onClick = { selectedItem = null; availableStreams.clear(); status = "" }) { Text("Back to titles") } }
        }
    } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(15.dp), contentPadding = PaddingValues(bottom = 28.dp)) {
            item {
                Text(if (mediaType == "movie") "Movies" else "Series", color = Color.White, fontSize = 27.sp)
                Text("Discover popular titles", color = CatalogMuted, fontSize = 12.sp)
            }
            if (filtered.isEmpty()) item {
                Surface(color = Color(0xFF191B31), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Your catalog is empty", color = Color.White, fontSize = 17.sp)
                        Text(status.ifBlank { "Try reconnecting Cinemeta in Add-ons." }, color = CatalogMuted, fontSize = 12.sp)
                    }
                }
            }
            if (filtered.isNotEmpty()) item {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    modifier = Modifier.fillMaxWidth().height(((filtered.size + 1) / 2 * 230).coerceAtLeast(230).dp),
                    userScrollEnabled = false,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    gridItems(filtered, key = { "${it.type}:${it.id}" }) { item -> PosterTile(item, onClick = { selectedItem = item; onTitlePicked(item) }) }
                }
            }
        }
    }
}

@Composable
private fun PosterTile(item: CatalogItem, onClick: () -> Unit) {
    val scale by animateFloatAsState(1f, animationSpec = spring(stiffness = 520f), label = "poster-scale")
    Column(Modifier.width(116.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clickable(onClick = onClick)) {
        Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF252740))) {
            Box(Modifier.width(116.dp).height(168.dp).background(Brush.linearGradient(listOf(Color(0xFF37345F), Color(0xFF171A2C))))) {
                AsyncImage(model = item.poster, contentDescription = item.name, modifier = Modifier.fillMaxWidth().height(168.dp), contentScale = ContentScale.Crop)
                if (item.poster.isNullOrBlank()) Box(Modifier.fillMaxWidth().height(168.dp), contentAlignment = Alignment.Center) {
                    Text(item.name.take(1).uppercase(), color = Color(0xFFBDB4FF), fontSize = 36.sp)
                }
            }
        }
        Text(item.name, color = Color.White, fontSize = 11.sp, maxLines = 2, modifier = Modifier.padding(top = 6.dp))
        item.year?.let { Text(it, color = CatalogMuted, fontSize = 10.sp) }
    }
}

private fun loadCatalogItems(mediaType: String, addonUrls: List<String>): Result<List<CatalogItem>> = runCatching {
    val output = mutableListOf<CatalogItem>()
    val failures = mutableListOf<String>()
    val urls = (addonUrls + "https://v3-cinemeta.strem.io/manifest.json").distinct()
    urls.forEach { addonUrl ->
        runCatching {
            val manifestUrl = normalizeManifestUrl(addonUrl)
            val manifestText = ApexNative.fetchManifestJson(manifestUrl)
            val parsed = ApexNative.validate(manifestText)
            require(parsed.optBoolean("ok")) { parsed.optString("error", "Invalid add-on manifest") }
            val manifest = JSONObject(manifestText)
            val resources = manifest.optJSONArray("resources")
            if (resources != null && (0 until resources.length()).none { resources.optString(it) == "catalog" || resources.optJSONObject(it)?.optString("name") == "catalog" }) return@runCatching
            val catalogs = manifest.optJSONArray("catalogs") ?: return@runCatching
            for (index in 0 until catalogs.length()) {
                val catalog = catalogs.optJSONObject(index) ?: continue
                if (catalog.optString("type") != mediaType) continue
                val catalogId = catalog.optString("id")
                if (catalogId.isBlank()) continue
                val metas = ApexNative.fetchResourceJson(manifestUrl, "catalog", mediaType, catalogId).optJSONArray("metas") ?: continue
                for (metaIndex in 0 until metas.length()) {
                    val meta = metas.optJSONObject(metaIndex) ?: continue
                    val id = meta.optString("id")
                    if (id.isBlank()) continue
                    output.add(CatalogItem(
                        id = id, type = meta.optString("type", mediaType), name = meta.optString("name", "Untitled"),
                        poster = meta.optString("poster").takeIf { it.startsWith("https://") },
                        background = meta.optString("background").takeIf { it.startsWith("https://") },
                        description = meta.optString("description").takeIf { it.isNotBlank() },
                        year = meta.optString("releaseInfo").takeIf { it.isNotBlank() }
                    ))
                }
            }
        }.onFailure { failures.add("${addonUrl.substringAfter("://").substringBefore("/")}: ${it.message ?: "request failed"}") }
    }
    val distinct = output.distinctBy { it.id }
    if (distinct.isEmpty() && failures.isNotEmpty()) throw IllegalStateException(failures.take(3).joinToString("\n"))
    distinct
}

private fun loadMetadataAndStreams(item: CatalogItem, addonUrls: List<String>): Result<ResolvedTitle> = runCatching {
    val found = mutableListOf<StreamChoice>()
    val externalSubtitles = mutableListOf<SubtitleChoice>()
    val sourceErrors = mutableListOf<String>()
    var summary = item.name + (item.description?.let { " • $it" } ?: "")
    addonUrls.forEach { addonUrl ->
        runCatching {
            val manifestUrl = normalizeManifestUrl(addonUrl)
            val manifest = JSONObject(ApexNative.fetchManifestJson(manifestUrl))
            val resources = manifest.optJSONArray("resources")
            val supportsMeta = resources?.let { array -> (0 until array.length()).any { array.optString(it) == "meta" || array.optJSONObject(it)?.optString("name") == "meta" } } ?: true
            val supportsStreams = resources?.let { array -> (0 until array.length()).any { array.optString(it) == "stream" || array.optJSONObject(it)?.optString("name") == "stream" } } ?: true
            val supportsSubtitles = resources?.let { array -> (0 until array.length()).any { array.optString(it) == "subtitles" || array.optJSONObject(it)?.optString("name") == "subtitles" } } ?: false
            if (supportsSubtitles) runCatching {
                externalSubtitles.addAll(parseSubtitles(ApexNative.fetchResourceJson(manifestUrl, "subtitles", item.type, item.id).optJSONArray("subtitles")))
            }
            if (supportsMeta) {
                val meta = ApexNative.fetchResourceJson(manifestUrl, "meta", item.type, item.id).optJSONObject("meta")
                if (meta != null) {
                    summary = listOfNotNull(meta.optString("name"), meta.optString("releaseInfo"), meta.optString("imdbRating")?.let { if (it.isBlank()) null else "IMDb $it" }, meta.optString("description")).filter { it.isNotBlank() }.joinToString(" • ")
                }
            }
            if (supportsStreams) {
                val streams = ApexNative.fetchResourceJson(manifestUrl, "stream", item.type, item.id).optJSONArray("streams") ?: return@runCatching
                for (index in 0 until streams.length()) {
                    val stream = streams.optJSONObject(index) ?: continue
                    val url = stream.optString("url").takeIf { it.startsWith("https://") || it.startsWith("http://") }.orEmpty()
                    val infoHash = stream.optString("infoHash").takeIf { it.isNotBlank() }
                    val requestHeaders = buildMap {
                        val request = stream.optJSONObject("behaviorHints")?.optJSONObject("proxyHeaders")?.optJSONObject("request")
                        if (request != null) {
                            val keys = request.keys()
                            while (keys.hasNext()) {
                                val key = keys.next()
                                put(key, request.optString(key))
                            }
                        }
                    }
                    val mimeType = stream.optJSONObject("behaviorHints")?.optString("mimeType")?.takeIf { it.isNotBlank() }
                    if (url.isBlank() && infoHash == null) continue
                    val subtitles = parseSubtitles(stream.optJSONArray("subtitles"))
                    found.add(StreamChoice(
                        stream.optString("name", "Stream"), stream.optString("title", "Available stream"), url, subtitles,
                        infoHash, if (stream.has("fileIdx")) stream.optInt("fileIdx") else null,
                        requestHeaders, mimeType
                    ))
                }
            }
        }.onFailure { sourceErrors.add("${manifestUrlHost(addonUrl)}: ${it.message ?: "request failed"}") }
    }
    if (found.isEmpty() && sourceErrors.isNotEmpty()) {
        summary += " • Source lookup: " + sourceErrors.take(3).joinToString(" | ")
    }
    val withSubtitles = found.map { stream ->
        stream.copy(subtitles = (stream.subtitles + externalSubtitles).distinctBy { subtitle -> subtitle.id.ifBlank { subtitle.url } })
    }
    ResolvedTitle(summary, withSubtitles.distinctBy { it.url.ifBlank { it.infoHash.orEmpty() } })
}

private fun manifestUrlHost(url: String): String = runCatching { java.net.URI(url).host ?: url }.getOrDefault(url)

private fun parseSubtitles(array: org.json.JSONArray?): List<SubtitleChoice> {
    val result = mutableListOf<SubtitleChoice>()
    if (array == null) return result
    for (index in 0 until array.length()) {
        val subtitle = array.optJSONObject(index) ?: continue
        val url = subtitle.optString("url")
        if (url.startsWith("https://") || url.startsWith("http://")) result.add(SubtitleChoice(
            id = subtitle.optString("id"), url = url, language = subtitle.optString("lang"),
            label = subtitle.optString("label").ifBlank { subtitle.optString("lang") }
        ))
    }
    return result
}

private fun normalizeManifestUrl(input: String): String {
    val value = input.trim()
    require(value.startsWith("https://")) { "Apex currently requires HTTPS add-ons." }
    return if (value.endsWith("/manifest.json")) value else value.trimEnd('/') + "/manifest.json"
}
