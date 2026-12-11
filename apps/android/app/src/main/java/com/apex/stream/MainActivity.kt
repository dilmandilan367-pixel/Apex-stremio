package com.apex.stream

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ApexApp() }
    }
}

@Composable
private fun ApexApp() {
    var selected by remember { mutableStateOf("Home") }
    val sections = listOf("Home", "Movies", "Series", "Add-ons", "Library")
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF080B14)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF171D35), Color(0xFF080B14))))
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("APEX", color = Color(0xFFB9C8FF), fontSize = 24.sp)
                    Spacer(Modifier.weight(1f))
                    Text("STREAMING, REIMAGINED", color = Color.LightGray, fontSize = 11.sp)
                }
                Spacer(Modifier.height(28.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                    items(sections) { section ->
                        Button(onClick = { selected = section }, modifier = Modifier.focusable()) {
                            Text(section)
                        }
                    }
                }
                Spacer(Modifier.height(26.dp))
                AnimatedVisibility(visible = true, enter = fadeIn() + slideInVertically(initialOffsetY = { it / 5 })) {
                    Column {
                        Text(selected.uppercase(), color = Color.White, fontSize = 34.sp)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            when (selected) {
                                "Add-ons" -> "Connect compatible community add-ons. Add-on management is coming next."
                                "Library" -> "Your saved titles and watch progress will live here."
                                else -> "Your entertainment, gathered in one place."
                            },
                            color = Color(0xFFB8C0D9), fontSize = 15.sp
                        )
                        Spacer(Modifier.height(24.dp))
                        Text("WELCOME TO APEX", color = Color(0xFF9CB0FF), fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("A new way to discover what to watch.", color = Color.White, fontSize = 22.sp)
                        Spacer(Modifier.height(12.dp))
                        Text("Early preview · Rust-powered core in development", color = Color(0xFF929BB5), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
