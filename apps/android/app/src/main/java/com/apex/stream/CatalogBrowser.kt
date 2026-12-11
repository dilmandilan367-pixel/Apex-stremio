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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import java.net.URL
import javax.net.ssl.HttpsURLConnection

@Composable
fun CatalogBrowser(
    mediaType: String,
    addonUrls: List<String>,
    onPlay: (StreamChoice) -> Unit
) {
    val catalogItems = remember(mediaType, addonUrls) { mutableStateListOf<CatalogItem>() }
    var loading by remember(mediaType, addonUrls) { mutableStateOf(true) }
    var status by remember(mediaType, addonUrls) { mutableStateOf("Loading catalogs from your add-ons…") }
    var selectedItem by remember(mediaType, addonUrls) { mutableStateOf<CatalogItem?>(null) }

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
        status = "Loading metadata and finding streams for ${item.name}…"
        val result = withContext(Dispatchers.IO) { loadMetadataAndStreams(item, addonUrls) }
        result.onSuccess { streams ->
            if (streams.isEmpty()) status = "Metadata loaded, but no direct playable streams were returned."
            else onPlay(streams.first())
        }.onFailure { error ->
            status = error.message ?: "Could not resolve this title."
        }
    }

    Column {
        Text(if (mediaType == "movie") "MOVIES" else "SERIES", color = Color.White, fontSize = 27.sp)
        Spacer(Modifier.height(5.dp))
        Text("Catalogs provided by your installed community add-ons.", color = Color(0xFF9AA8CB), fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        if (loading) {
            CircularProgressIndicator(color = Color(0xFFAFC0FF))
            Spacer(Modifier.height(8.dp))
            Text(status, color = Color(0xFF9AA8CB), fontSize = 12.sp)
        } else if (catalogItems.isEmpty()) {
            Text(status, color = Color(0xFF9AA8CB), fontSize = 13.sp)
        } else {
            if (status.isNotBlank()) {
                Text(status, color = Color(0xFFB7C5F5), fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(catalogItems, key = { "${it.type}:${it.id}" }) { item ->
                    CatalogCard(item = item, onClick = { selectedItem = item })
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
        val manifestUrl = normalizeManifestUrl(addonUrl)
        val manifestText = readHttps(manifestUrl)
        val parsed = ApexNative.validate(manifestText)
        require(parsed.optBoolean("ok")) { parsed.optString("error", "Invalid add-on manifest") }
        val manifest = JSONObject(manifestText)
        val catalogs = manifest.optJSONArray("catalogs") ?: return@forEach
        for (index in 0 until catalogs.length()) {
            val catalog = catalogs.optJSONObject(index) ?: continue
            if (catalog.optString("type") != mediaType) continue
            val catalogId = catalog.optString("id")
            if (catalogId.isBlank()) continue
            val route = ApexNative.resourceUrl(manifestUrl, "catalog", mediaType, catalogId)
            val response = JSONObject(readHttps(route))
            val metas = response.optJSONArray("metas") ?: continue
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
    output.distinctBy { it.id }
}

private fun loadMetadataAndStreams(item: CatalogItem, addonUrls: List<String>): Result<List<StreamChoice>> = runCatching {
    for (addonUrl in addonUrls) {
        val manifestUrl = normalizeManifestUrl(addonUrl)
        val manifest = JSONObject(readHttps(manifestUrl))
        if (manifest.optString("id").isBlank()) continue
        val metaRoute = ApexNative.resourceUrl(manifestUrl, "meta", item.type, item.id)
        val metadata = JSONObject(readHttps(metaRoute)).optJSONObject("meta")
        val resolvedId = metadata?.optString("id")?.takeIf { it.isNotBlank() } ?: item.id
        val resolvedType = metadata?.optString("type")?.takeIf { it.isNotBlank() } ?: item.type
        val route = ApexNative.resourceUrl(manifestUrl, "stream", resolvedType, resolvedId)
        val streams = JSONObject(readHttps(route)).optJSONArray("streams") ?: continue
        val found = mutableListOf<StreamChoice>()
        for (index in 0 until streams.length()) {
            val stream = streams.optJSONObject(index) ?: continue
            val url = stream.optString("url")
            if (!url.startsWith("https://") && !url.startsWith("http://")) continue
            val subtitles = mutableListOf<SubtitleChoice>()
            val subtitleArray = stream.optJSONArray("subtitles") ?: org.json.JSONArray()
            for (subtitleIndex in 0 until subtitleArray.length()) {
                val subtitle = subtitleArray.optJSONObject(subtitleIndex) ?: continue
                val subtitleUrl = subtitle.optString("url")
                if (subtitleUrl.startsWith("https://") || subtitleUrl.startsWith("http://")) {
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
                    subtitles = subtitles
                )
            )
        }
        if (found.isNotEmpty()) return@runCatching found
    }
    throw IllegalStateException("No direct HTTP(S) streams were returned by your installed add-ons.")
}

private fun normalizeManifestUrl(input: String): String {
    val value = input.trim()
    require(value.startsWith("https://")) { "Apex currently requires HTTPS add-ons." }
    return if (value.endsWith("/manifest.json")) value else value.trimEnd('/') + "/manifest.json"
}

private fun readHttps(input: String): String {
    val connection = URL(input).openConnection() as HttpsURLConnection
    try {
        connection.connectTimeout = 12_000
        connection.readTimeout = 20_000
        connection.setRequestProperty("Accept", "application/json")
        require(connection.responseCode in 200..299) { "Add-on returned HTTP ${connection.responseCode}" }
        return connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
}
