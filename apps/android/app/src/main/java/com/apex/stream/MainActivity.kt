package com.apex.stream

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

private data class InstalledAddon(val name: String, val url: String, val description: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ApexApp() }
    }
}

@Composable
private fun ApexApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("apex_addons", 0) }
    val addons = remember { mutableStateListOf<InstalledAddon>() }
    var selected by remember { mutableStateOf("Home") }
    var addonUrl by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Add a Stremio-compatible add-on using its manifest URL.") }
    var installing by remember { mutableStateOf(false) }
    var playback by remember { mutableStateOf<StreamChoice?>(null) }
    val sections = listOf("Home", "Movies", "Series", "Add-ons", "Library")

    LaunchedEffect(Unit) {
        val saved = runCatching { JSONArray(prefs.getString("items", "[]")) }.getOrNull()
        if (saved != null) {
            for (i in 0 until saved.length()) {
                val item = saved.optJSONObject(i) ?: continue
                addons.add(
                    InstalledAddon(
                        item.optString("name"),
                        item.optString("url"),
                        item.optString("description")
                    )
                )
            }
        }
    }

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF080B14)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF1B2340), Color(0xFF0D1222), Color(0xFF080B14))
                        )
                    )
                    .padding(horizontal = 22.dp, vertical = 18.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("APEX", color = Color(0xFFD8E0FF), fontSize = 27.sp)
                    Spacer(Modifier.weight(1f))
                    Text("STREAMING, REIMAGINED", color = Color(0xFF9AA8CB), fontSize = 10.sp)
                }
                Spacer(Modifier.height(18.dp))
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(sections) { section ->
                        val active = selected == section
                        TextButton(
                            onClick = { selected = section },
                            modifier = Modifier.focusable()
                        ) {
                            Text(
                                section,
                                color = if (active) Color(0xFFE0E7FF) else Color(0xFF9AA8CB)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (playback != null) {
                    PlaybackScreen(stream = playback!!, onClose = { playback = null })
                } else AnimatedContent(
                    targetState = selected,
                    transitionSpec = {
                        (fadeIn() + slideInVertically { it / 12 }) togetherWith fadeOut()
                    },
                    label = "apex-section"
                ) { page ->
                    when (page) {
                        "Add-ons" -> AddonsPage(
                            addons = addons,
                            addonUrl = addonUrl,
                            onUrlChange = { addonUrl = it },
                            message = message,
                            installing = installing,
                            onInstall = {
                                if (!installing) {
                                    installing = true
                                    message = "Checking add-on manifest…"
                                }
                            },
                            onRemove = { addon ->
                                addons.remove(addon)
                                saveAddons(prefs, addons)
                            }
                        )
                        "Library" -> InfoPage(
                            title = "YOUR LIBRARY",
                            subtitle = "Your local watchlist and viewing history will live on this device. Cloud accounts are intentionally not part of Apex."
                        )
                        "Movies" -> CatalogBrowser(
                            mediaType = "movie",
                            addonUrls = addons.map { it.url },
                            onPlay = { playback = it }
                        )
                        "Series" -> CatalogBrowser(
                            mediaType = "series",
                            addonUrls = addons.map { it.url },
                            onPlay = { playback = it }
                        )
                        else -> HomePage()
                    }
                }
            }
        }
    }

    LaunchedEffect(installing) {
        if (installing) {
            val result = withContext(Dispatchers.IO) { fetchAddonManifest(addonUrl) }
            result.onSuccess { addon ->
                if (addons.none { it.url == addon.url }) addons.add(addon)
                saveAddons(prefs, addons)
                message = "Connected: ${addon.name}"
                addonUrl = ""
            }.onFailure { error ->
                message = error.message ?: "Could not read this add-on manifest."
            }
            installing = false
        }
    }
}

@Composable
private fun HomePage() {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF29365F))
            ) {
                Column(Modifier.padding(24.dp)) {
                    Text("YOUR NEXT FAVORITE", color = Color(0xFFAFC0FF), fontSize = 11.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("Everything you love to watch. In one place.", color = Color.White, fontSize = 27.sp)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "A community-powered streaming hub, built with a Rust core.",
                        color = Color(0xFFD0D8F2),
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(20.dp))
                    Text("EARLY ACCESS  •  APEX 0.1", color = Color(0xFFB7C5F5), fontSize = 11.sp)
                }
            }
        }
        item {
            Text("BUILT FOR THE BIG SCREEN", color = Color.White, fontSize = 19.sp)
            Text(
                "Phone touch controls and Android TV remote navigation share one interface.",
                color = Color(0xFF9AA8CB),
                fontSize = 13.sp
            )
        }
        item {
            Text("WHAT'S NEXT", color = Color(0xFFB7C5F5), fontSize = 11.sp)
            Text(
                "Local-first • community catalogs • stream playback • subtitle selection",
                color = Color(0xFF9AA8CB),
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun AddonsPage(
    addons: List<InstalledAddon>,
    addonUrl: String,
    onUrlChange: (String) -> Unit,
    message: String,
    installing: Boolean,
    onInstall: () -> Unit,
    onRemove: (InstalledAddon) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("ADD-ON LIBRARY", color = Color.White, fontSize = 27.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Connect community add-ons that expose the Stremio HTTP add-on protocol.",
                color = Color(0xFF9AA8CB),
                fontSize = 13.sp
            )
        }
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF171F35))
            ) {
                Column(Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = addonUrl,
                        onValueChange = onUrlChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Add-on manifest URL") },
                        placeholder = { Text("https://example.com/manifest.json") },
                        singleLine = true
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onInstall,
                        enabled = !installing && addonUrl.startsWith("https://"),
                        modifier = Modifier.fillMaxWidth().focusable()
                    ) {
                        Text(if (installing) "Checking…" else "Install add-on")
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(message, color = Color(0xFFB6C2E0), fontSize = 12.sp)
                    Text(
                        "For safety, Apex currently accepts HTTPS manifest URLs only.",
                        color = Color(0xFF7785A8),
                        fontSize = 11.sp
                    )
                }
            }
        }
        item {
            Text("INSTALLED  ·  ${addons.size}", color = Color(0xFFB7C5F5), fontSize = 12.sp)
        }
        if (addons.isEmpty()) {
            item {
                Text("No add-ons installed yet.", color = Color(0xFF9AA8CB), fontSize = 14.sp)
            }
        }
        items(addons, key = { it.url }) { addon ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF171F35))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(addon.name, color = Color.White, fontSize = 16.sp)
                        Text(addon.description.ifBlank { addon.url }, color = Color(0xFF9AA8CB), fontSize = 11.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { onRemove(addon) }, modifier = Modifier.focusable()) {
                        Text("Remove", color = Color(0xFFFFA6A6))
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoPage(title: String, subtitle: String) {
    Column {
        Text(title, color = Color.White, fontSize = 29.sp)
        Spacer(Modifier.height(10.dp))
        Text(subtitle, color = Color(0xFF9AA8CB), fontSize = 14.sp)
    }
}

private fun fetchAddonManifest(input: String): Result<InstalledAddon> = runCatching {
    val normalized = input.trim()
    require(normalized.startsWith("https://")) { "Enter a valid HTTPS add-on URL." }
    val manifestUrl = if (normalized.endsWith("/manifest.json")) normalized
        else normalized.trimEnd('/') + "/manifest.json"
    val connection = URL(manifestUrl).openConnection() as HttpsURLConnection
    try {
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.requestMethod = "GET"
        connection.setRequestProperty("Accept", "application/json")
        require(connection.responseCode in 200..299) { "Manifest request failed (HTTP ${connection.responseCode})." }
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(body)
        val validation = ApexNative.validate(body)
        require(validation.optBoolean("ok")) {
            validation.optString("error", "This is not a valid add-on manifest.")
        }
        val name = json.optString("name").trim()
        require(name.isNotEmpty()) { "This manifest has no add-on name." }
        InstalledAddon(name, manifestUrl, json.optString("description"))
    } finally {
        connection.disconnect()
    }
}

private fun saveAddons(
    prefs: android.content.SharedPreferences,
    addons: List<InstalledAddon>
) {
    val array = JSONArray()
    addons.forEach { addon ->
        array.put(
            JSONObject()
                .put("name", addon.name)
                .put("url", addon.url)
                .put("description", addon.description)
        )
    }
    prefs.edit().putString("items", array.toString()).apply()
}
