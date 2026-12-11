package com.apex.stream

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

@Composable
fun PlaybackScreen(
    stream: StreamChoice,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val subtitles = stream.subtitles
    varSelection(subtitles)
    val selectedSubtitle = SubtitleSelection.current
    key(stream.url, selectedSubtitle?.id) {
        val player = remember(stream.url, selectedSubtitle?.id) {
            val mediaBuilder = MediaItem.Builder().setUri(Uri.parse(stream.url))
            if (selectedSubtitle != null) {
                val mime = if (selectedSubtitle.url.substringBefore('?').endsWith(".srt", true)) {
                    MimeTypes.APPLICATION_SUBRIP
                } else {
                    MimeTypes.TEXT_VTT
                }
                val subtitleConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(selectedSubtitle.url))
                    .setMimeType(mime)
                    .setLanguage(selectedSubtitle.language)
                    .setLabel(selectedSubtitle.label)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                mediaBuilder.setSubtitleConfigurations(listOf(subtitleConfig))
            }
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(mediaBuilder.build())
                prepare()
                playWhenReady = true
            }
        }
        DisposableEffect(player) {
            onDispose { player.release() }
        }
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stream.title, color = Color.White)
                Button(onClick = onClose) { Text("Close") }
            }
            AndroidView(
                factory = { viewContext -> PlayerView(viewContext).apply { this.player = player } },
                update = { it.player = player },
                modifier = Modifier.fillMaxWidth().height(240.dp)
            )
            Text("SUBTITLES", color = Color(0xFFB7C5F5))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Button(onClick = { SubtitleSelection.current = null }) { Text("Off") } }
                items(subtitles) { subtitle ->
                    Button(onClick = { SubtitleSelection.current = subtitle }) {
                        Text(subtitle.label.ifBlank { subtitle.language })
                    }
                }
            }
        }
    }
}

private object SubtitleSelection {
    var current: SubtitleChoice? = null
}

@Composable
private fun varSelection(subtitles: List<SubtitleChoice>) {
    // Reset stale selections when the selected stream changes.
    androidx.compose.runtime.LaunchedEffect(subtitles) {
        if (SubtitleSelection.current !in subtitles) SubtitleSelection.current = null
    }
}
