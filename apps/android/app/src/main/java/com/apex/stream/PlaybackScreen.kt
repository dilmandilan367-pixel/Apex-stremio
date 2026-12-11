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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.ui.viewinterop.AndroidView

@Composable
fun PlaybackScreen(
    stream: StreamChoice,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var selectedSubtitle by remember(stream.url) { mutableStateOf<SubtitleChoice?>(null) }
    var playbackError by remember(stream.url) { mutableStateOf<String?>(null) }
    key(stream.url, selectedSubtitle?.id) {
        val player = remember(stream.url, selectedSubtitle?.id) {
            val mediaBuilder = MediaItem.Builder().setUri(Uri.parse(stream.url))
            stream.mimeType?.let { mediaBuilder.setMimeType(it) }
            if (selectedSubtitle != null) {
                val mime = if (selectedSubtitle!!.url.substringBefore('?').endsWith(".srt", true)) {
                    MimeTypes.APPLICATION_SUBRIP
                } else {
                    MimeTypes.TEXT_VTT
                }
                val subtitleConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(selectedSubtitle!!.url))
                    .setMimeType(mime)
                    .setLanguage(selectedSubtitle!!.language)
                    .setLabel(selectedSubtitle!!.label)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                mediaBuilder.setSubtitleConfigurations(listOf(subtitleConfig))
            }
            val httpFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setDefaultRequestProperties(stream.requestHeaders)
            val mediaSourceFactory = DefaultMediaSourceFactory(context).setDataSourceFactory(httpFactory)
            ExoPlayer.Builder(context).setMediaSourceFactory(mediaSourceFactory).build().apply {
                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        playbackError = error.message ?: "Playback failed. This source may be unavailable or unsupported."
                    }
                })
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
            playbackError?.let { Text("Playback error: $it", color = Color(0xFFFF9A9A)) }
            Text("SUBTITLES", color = Color(0xFFB7C5F5))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Button(onClick = { selectedSubtitle = null }) { Text("Off") } }
                items(stream.subtitles) { subtitle ->
                    Button(onClick = { selectedSubtitle = subtitle }) {
                        Text(subtitle.label.ifBlank { subtitle.language })
                    }
                }
            }
        }
    }
}
