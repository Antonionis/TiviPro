package com.tivipro.ui.screens.livetv

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.tivipro.data.repository.DataRepository
import com.tivipro.model.LiveChannel
import com.tivipro.ui.components.FocusableCard
import com.tivipro.ui.theme.OrangePrimary
import com.tivipro.ui.theme.SurfaceDark

@OptIn(UnstableApi::class)
@Composable
fun MultiviewDialog(
    channels: List<LiveChannel>,
    initialChannel1: LiveChannel?,
    initialChannel2: LiveChannel?,
    repository: DataRepository,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var channel1 by remember { mutableStateOf(initialChannel1 ?: channels.firstOrNull()) }
    var channel2 by remember { mutableStateOf(initialChannel2 ?: channels.getOrNull(1) ?: channels.firstOrNull()) }
    var activeAudio by remember { mutableIntStateOf(1) }

    val okHttpClient = remember { repository.getPlayerOkHttpClient() }
    val dataSourceFactory = remember { OkHttpDataSource.Factory(okHttpClient) }
    val mediaSourceFactory = remember { DefaultMediaSourceFactory(dataSourceFactory) }

    val player1 = remember {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build().apply {
                playWhenReady = true
                repeatMode = Player.REPEAT_MODE_OFF
            }
    }

    val player2 = remember {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build().apply {
                playWhenReady = true
                repeatMode = Player.REPEAT_MODE_OFF
            }
    }

    LaunchedEffect(activeAudio) {
        player1.volume = if (activeAudio == 1) 1f else 0f
        player2.volume = if (activeAudio == 2) 1f else 0f
    }

    LaunchedEffect(channel1?.streamUrl) {
        channel1?.streamUrl?.let { url ->
            if (url.isNotBlank()) {
                player1.setMediaItem(MediaItem.fromUri(url))
                player1.prepare()
            }
        }
    }

    LaunchedEffect(channel2?.streamUrl) {
        channel2?.streamUrl?.let { url ->
            if (url.isNotBlank()) {
                player2.setMediaItem(MediaItem.fromUri(url))
                player2.prepare()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            player1.release()
            player2.release()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceDark)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("📺 MODO MULTIVIEW (2 CANALES)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Surface(
                            color = OrangePrimary,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text("Audio: Pantalla $activeAudio", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = Color.White)
                    }
                }

                // Dual Video Split Layout
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    // Left Screen (Canal 1)
                    Box(modifier = Modifier.weight(1f).fillMaxHeight().border(2.dp, if (activeAudio == 1) OrangePrimary else Color.Transparent)) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = player1
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.6f))
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "1. ${channel1?.name ?: "Canal 1"}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                FocusableCard(
                                    onClick = { activeAudio = 1 },
                                    shape = RoundedCornerShape(4.dp),
                                    colors = CardDefaults.cardColors(containerColor = if (activeAudio == 1) OrangePrimary else Color(0xFF2A2A40))
                                ) {
                                    Box(modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)) {
                                        Text("🔊 AUDIO 1", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }
                            }
                        }
                    }

                    // Right Screen (Canal 2)
                    Box(modifier = Modifier.weight(1f).fillMaxHeight().border(2.dp, if (activeAudio == 2) OrangePrimary else Color.Transparent)) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = player2
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.6f))
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "2. ${channel2?.name ?: "Canal 2"}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                FocusableCard(
                                    onClick = { activeAudio = 2 },
                                    shape = RoundedCornerShape(4.dp),
                                    colors = CardDefaults.cardColors(containerColor = if (activeAudio == 2) OrangePrimary else Color(0xFF2A2A40))
                                ) {
                                    Box(modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)) {
                                        Text("🔊 AUDIO 2", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
