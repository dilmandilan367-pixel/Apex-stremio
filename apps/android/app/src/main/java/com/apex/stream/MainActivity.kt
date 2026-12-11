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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private data class InstalledAddon(val name: String, val url: String, val description: String)

private data class AddonPreset(val name: String, val url: String, val description: String)

private val recommendedAddons = listOf(
    AddonPreset("Cinemeta", "https://v3-cinemeta.strem.io/manifest.json", "Official movie and series catalogs"),
    AddonPreset("WatchHub", "https://watchhub.strem.io/manifest.json", "Find legal streaming availability by region"),
    AddonPreset("Torrentio", "https://torrentio.strem.fun/manifest.json", "Community stream provider; P2P playback needs a torrent engine"),
    AddonPreset("OpenSubtitles v3", "https://opensubtitles-v3.strem.io/manifest.json", "Movie and series subtitle provider"),
    AddonPreset("Public Domain Movies", "https://caching.stremio.net/publicdomainmovies.now.sh/manifest.json", "Catalog of public-domain films")
)

private val ApexBg = Color(0xFF080914)
private val ApexPanel = Color(0xFF15172B)
private val ApexPurple = Color(0xFF7665F6)
private val ApexMuted = Color(0xFF9DA2C2)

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
    var message by remember { mutableStateOf("Add-ons connect catalogs, metadata and stream providers.") }
    var installing by remember { mutableStateOf(false) }
    var playback by remember { mutableStateOf<StreamChoice?>(null) }
    var search by remember { mutableStateOf("") }
    var lastTitleId by remember { mutableStateOf(prefs.getString("last_title_id", "") ?: "") }
    var lastTitleName by remember { mutableStateOf(prefs.getString("last_title_name", "") ?: "") }
    var lastTitleType by remember { mutableStateOf(prefs.getString("last_title_type", "movie") ?: "movie") }
    val sections = listOf("Home", "Movies", "Series", "Add-ons", "Library")

    LaunchedEffect(Unit) {
        val saved = runCatching { JSONArray(prefs.getString("items", "[]")) }.getOrNull()
        if (saved != null) {
            for (i in 0 until saved.length()) {
                val item = saved.optJSONObject(i) ?: continue
                addons.add(InstalledAddon(item.optString("name"), item.optString("url"), item.optString("description")))
            }
        }
        val missingPresets = recommendedAddons.filter { preset -> addons.none { it.url == preset.url } }
        missingPresets.forEach { preset ->
            val installed = withContext(Dispatchers.IO) { fetchAddonManifest(preset.url) }
            installed.onSuccess { addon -> if (addons.none { it.url == addon.url }) addons.add(addon) }
        }
        if (missingPresets.isNotEmpty()) saveAddons(prefs, addons)
        prefs.edit().putBoolean("recommended_seeded", true).apply()
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = ApexPurple,
        background = ApexBg,
        surface = ApexPanel,
        onSurface = Color.White
    )) {
        Surface(Modifier.fillMaxSize(), color = ApexBg) {
            Row(Modifier.fillMaxSize().background(
                Brush.horizontalGradient(listOf(Color(0xFF101125), ApexBg, Color(0xFF0B1020)))
            )) {
                Column(
                    Modifier.width(68.dp).fillMaxHeight().background(Color(0xFF090A15)).padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(15.dp)
                ) {
                    Text("◆", color = ApexPurple, fontSize = 28.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(8.dp))
                    listOf("⌕", "⌂", "◉", "▣", "⚙").forEachIndexed { index, glyph ->
                        val page = listOf("Search", "Home", "Movies", "Series", "Add-ons")[index]
                        Surface(
                            color = if (selected == page) Color(0xFF29234D) else Color.Transparent,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(44.dp).clickable { selected = page }.focusable()
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(glyph, color = if (selected == page) Color.White else ApexMuted, fontSize = 23.sp)
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text("⚙", color = ApexMuted, fontSize = 20.sp)
                }
                Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 15.dp, bottom = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("APEX", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                        Spacer(Modifier.width(18.dp))
                        Spacer(Modifier.weight(1f))
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            modifier = Modifier.weight(1f).height(52.dp),
                            singleLine = true,
                            placeholder = { Text("Search movies & series…", fontSize = 12.sp) },
                            shape = RoundedCornerShape(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("●", color = Color(0xFF6CD6A5), fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(14.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp), contentPadding = PaddingValues(end = 8.dp)) {
                        items(sections) { section ->
                            val active = selected == section
                            Surface(
                                color = if (active) Color(0xFF29234D) else Color(0xFF15172B),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.clickable { selected = section }.focusable()
                            ) {
                                Text(section, color = if (active) Color.White else ApexMuted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    if (playback != null) {
                        PlaybackScreen(stream = playback!!, onClose = { playback = null })
                    } else AnimatedContent(
                        targetState = selected,
                        transitionSpec = { (fadeIn() + slideInVertically { it / 16 }) togetherWith fadeOut() },
                        label = "apex-page"
                    ) { page ->
                        when (page) {
                            "Add-ons" -> AddonsPage(
                                addons = addons, addonUrl = addonUrl, onUrlChange = { addonUrl = it },
                                message = message, installing = installing,
                                onInstall = { if (!installing) installing = true },
                                onRemove = { addon -> addons.remove(addon); saveAddons(prefs, addons) },
                                onPreset = { preset -> addonUrl = preset.url; if (!installing) installing = true }
                            )
                            "Library" -> InfoPage("YOUR LIBRARY", "Your watchlist and history stay on this device. Apex does not require an account.")
                            "Movies", "Search" -> CatalogBrowser(
                                mediaType = "movie", addonUrls = addons.map { it.url },
                                searchQuery = search, initialItemId = if (lastTitleType == "movie") lastTitleId else "",
                                onTitlePicked = { title -> lastTitleId = title.id; lastTitleName = title.name; lastTitleType = title.type; prefs.edit().putString("last_title_id", title.id).putString("last_title_name", title.name).putString("last_title_type", title.type).apply() },
                                onPlay = { playback = it }
                            )
                            "Series" -> CatalogBrowser(
                                mediaType = "series", addonUrls = addons.map { it.url },
                                searchQuery = search, initialItemId = if (lastTitleType == "series") lastTitleId else "",
                                onTitlePicked = { title -> lastTitleId = title.id; lastTitleName = title.name; lastTitleType = title.type; prefs.edit().putString("last_title_id", title.id).putString("last_title_name", title.name).putString("last_title_type", title.type).apply() },
                                onPlay = { playback = it }
                            )
                            else -> HomePage(
                                addonCount = addons.size,
                                continueTitle = lastTitleName,
                                onContinue = { selected = if (lastTitleType == "series") "Series" else "Movies" },
                                onMovies = { selected = "Movies" },
                                onSeries = { selected = "Series" },
                                onAddons = { selected = "Add-ons" }
                            )
                        }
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
            }.onFailure { error -> message = error.message ?: "Could not read this add-on manifest." }
            installing = false
        }
    }
}

@Composable
private fun HomePage(addonCount: Int, continueTitle: String, onContinue: () -> Unit, onMovies: () -> Unit, onSeries: () -> Unit, onAddons: () -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(18.dp), contentPadding = PaddingValues(bottom = 30.dp)) {
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF242448),
                modifier = Modifier.fillMaxWidth().heightIn(min = 210.dp)
            ) {
                Box(Modifier.background(Brush.horizontalGradient(listOf(Color(0xFF3B326F), Color(0xFF202343), Color(0xFF111729)))).padding(24.dp)) {
                    Column(Modifier.fillMaxWidth(0.78f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("APEX ORIGINAL", color = Color(0xFFBDB4FF), fontSize = 10.sp, letterSpacing = 3.sp)
                        Text("Your universe\nof entertainment.", color = Color.White, fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
                        Text("Discover films, series and community-powered catalogs in one beautiful place.", color = Color(0xFFD3D2EA), fontSize = 13.sp)
                        Button(onClick = onMovies, shape = RoundedCornerShape(12.dp)) { Text("Explore movies  →") }
                    }
                }
            }
        }
        if (continueTitle.isNotBlank()) item {
            Surface(color = Color(0xFF191B31), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().clickable(onClick = onContinue)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("▶", color = Color(0xFFBDB4FF), fontSize = 22.sp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("CONTINUE WATCHING", color = ApexMuted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                        Text(continueTitle, color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                    Text("Continue  →", color = Color(0xFFBDB4FF), fontSize = 12.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeTile("Movies", "Explore movie catalogs", "▶", onMovies, Modifier.weight(1f))
                HomeTile("Series", "Find your next series", "▣", onSeries, Modifier.weight(1f))
                HomeTile("Add-ons", "$addonCount connected", "✦", onAddons, Modifier.weight(1f))
            }
        }
        item { Text("YOUR STREAMING SPACE", color = ApexMuted, fontSize = 11.sp, letterSpacing = 2.sp) }
        item { Text("No account. No clutter. Just your catalogs and the add-ons you choose.", color = Color.White, fontSize = 15.sp) }
    }
}

@Composable
private fun HomeTile(title: String, subtitle: String, icon: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.clickable(onClick = onClick).focusable(), color = ApexPanel, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(icon, color = ApexPurple, fontSize = 22.sp)
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = ApexMuted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun AddonsPage(
    addons: List<InstalledAddon>, addonUrl: String, onUrlChange: (String) -> Unit,
    message: String, installing: Boolean, onInstall: () -> Unit,
    onRemove: (InstalledAddon) -> Unit, onPreset: (AddonPreset) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 28.dp)) {
        item {
            Text("ADD-ONS", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("Bring your favorite catalogs and providers into Apex.", color = ApexMuted, fontSize = 13.sp)
        }
        item {
            Text("RECOMMENDED", color = Color(0xFFBDB4FF), fontSize = 11.sp, letterSpacing = 2.sp)
            recommendedAddons.forEach { preset ->
                Surface(color = ApexPanel, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(preset.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(preset.description, color = ApexMuted, fontSize = 10.sp)
                        }
                        val added = addons.any { it.name.equals(preset.name, true) }
                        if (added) Text("ADDED", color = Color(0xFF72D6A7), fontSize = 10.sp)
                        else TextButton(onClick = { onPreset(preset) }) { Text("Install") }
                    }
                }
            }
        }
        item {
            Text("INSTALL FROM URL", color = Color(0xFFBDB4FF), fontSize = 11.sp, letterSpacing = 2.sp)
            OutlinedTextField(
                value = addonUrl, onValueChange = onUrlChange, modifier = Modifier.fillMaxWidth(),
                label = { Text("Manifest URL") }, placeholder = { Text("https://addon.example/manifest.json") },
                singleLine = true
            )
            Button(onClick = onInstall, enabled = !installing && addonUrl.startsWith("https://"), modifier = Modifier.padding(top = 8.dp)) {
                Text(if (installing) "Connecting…" else "Connect add-on")
            }
            Text(message, color = ApexMuted, fontSize = 11.sp)
        }
        item { Text("INSTALLED  ·  ${addons.size}", color = Color.White, fontSize = 13.sp) }
        items(addons, key = { it.url }) { addon ->
            Surface(color = ApexPanel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(addon.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(addon.description.ifBlank { addon.url }, color = ApexMuted, fontSize = 10.sp, maxLines = 2)
                    }
                    TextButton(onClick = { onRemove(addon) }) { Text("Remove", color = Color(0xFFFF9B9B)) }
                }
            }
        }
    }
}

@Composable
private fun InfoPage(title: String, subtitle: String) {
    Column(Modifier.padding(10.dp)) {
        Text(title, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, color = ApexMuted, fontSize = 14.sp)
    }
}

private fun fetchAddonManifest(input: String): Result<InstalledAddon> = runCatching {
    val normalized = input.trim()
    require(normalized.startsWith("https://")) { "Enter a valid HTTPS add-on URL." }
    val manifestUrl = if (normalized.endsWith("/manifest.json")) normalized else normalized.trimEnd('/') + "/manifest.json"
    val body = ApexNative.fetchManifestJson(manifestUrl)
    val json = JSONObject(body)
    val validation = ApexNative.validate(body)
    require(validation.optBoolean("ok")) { validation.optString("error", "This is not a valid add-on manifest.") }
    val name = json.optString("name").trim()
    require(name.isNotEmpty()) { "This manifest has no add-on name." }
    InstalledAddon(name, manifestUrl, json.optString("description"))
}

private fun saveAddons(prefs: android.content.SharedPreferences, addons: List<InstalledAddon>) {
    val array = JSONArray()
    addons.forEach { addon ->
        array.put(JSONObject().put("name", addon.name).put("url", addon.url).put("description", addon.description))
    }
    prefs.edit().putString("items", array.toString()).apply()
}
