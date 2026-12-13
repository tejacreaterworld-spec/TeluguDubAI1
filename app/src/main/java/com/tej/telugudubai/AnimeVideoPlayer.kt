package com.tej.telugudubai

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import java.io.File

private data class PlayerTrackOption(
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int
)

@OptIn(UnstableApi::class)
@Composable
fun AnimeVideoPlayer(
    file: File,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity

    var fullscreen by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    var showSpeed by remember { mutableStateOf(false) }
    var showAudio by remember { mutableStateOf(false) }
    var showCaptions by remember { mutableStateOf(false) }

    var audioTracks by remember {
        mutableStateOf(emptyList<PlayerTrackOption>())
    }
    var subtitleTracks by remember {
        mutableStateOf(emptyList<PlayerTrackOption>())
    }

    val player = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(file)))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                val audio = mutableListOf<PlayerTrackOption>()
                val subtitles = mutableListOf<PlayerTrackOption>()

                tracks.groups.forEachIndexed { groupIndex, group ->
                    for (trackIndex in 0 until group.length) {
                        val format = group.getTrackFormat(trackIndex)
                        val label = format.label
                            ?: format.language
                            ?: "Track ${trackIndex + 1}"

                        val option = PlayerTrackOption(
                            label = label,
                            groupIndex = groupIndex,
                            trackIndex = trackIndex
                        )

                        if (group.type == C.TRACK_TYPE_AUDIO) {
                            audio.add(option)
                        }

                        if (group.type == C.TRACK_TYPE_TEXT) {
                            subtitles.add(option)
                        }
                    }
                }

                audioTracks = audio
                subtitleTracks = subtitles
            }
        }

        player.addListener(listener)

        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    fun setFullscreen(enabled: Boolean) {
        fullscreen = enabled
        activity?.requestedOrientation =
            if (enabled) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
    }

    BackHandler(enabled = true) {
        if (fullscreen) {
            setFullscreen(false)
        } else {
            onBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation =
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    val exoPlayer = player

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF100D19))
            .padding(if (fullscreen) 0.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!fullscreen) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                Text(
                    text = file.name,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = exoPlayer
                    useController = true
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                view.player = exoPlayer
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (fullscreen) 1f else 0.65f)
        )

        if (!fullscreen) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { showSpeed = true }) {
                    Icon(Icons.Default.Speed, null)
                    Text("${speed}x")
                }

                TextButton(onClick = { showAudio = true }) {
                    Icon(Icons.Default.Audiotrack, null)
                    Text("Audio")
                }

                TextButton(onClick = { showCaptions = true }) {
                    Icon(Icons.Default.ClosedCaption, null)
                    Text("Captions")
                }

                TextButton(onClick = { setFullscreen(true) }) {
                    Icon(Icons.Default.Fullscreen, null)
                    Text("Full")
                }
            }

            Text(
                text = "Audio tracks: ${audioTracks.size}  •  Subtitle tracks: ${subtitleTracks.size}",
                color = Color.LightGray
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = { setFullscreen(false) }) {
                    Icon(
                        Icons.Default.FullscreenExit,
                        contentDescription = "Exit fullscreen",
                        tint = Color.White
                    )
                }
            }
        }
    }

    if (showSpeed) {
        AlertDialog(
            onDismissRequest = { showSpeed = false },
            title = { Text("Playback speed") },
            text = {
                Column {
                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { value ->
                        TextButton(
                            onClick = {
                                speed = value
                                player.setPlaybackSpeed(value)
                                showSpeed = false
                            }
                        ) {
                            Text("${value}x")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeed = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showAudio) {
        AlertDialog(
            onDismissRequest = { showAudio = false },
            title = { Text("Audio language") },
            text = {
                Column {
                    if (audioTracks.isEmpty()) {
                        Text("No selectable audio tracks found.")
                    }

                    audioTracks.forEach { track ->
                        TextButton(
                            onClick = {
                                val groups = player.currentTracks.groups
                                val group = groups.getOrNull(track.groupIndex)

                                if (group != null) {
                                    player.trackSelectionParameters =
                                        player.trackSelectionParameters
                                            .buildUpon()
                                            .setTrackTypeDisabled(
                                                C.TRACK_TYPE_AUDIO,
                                                false
                                            )
                                            .setOverrideForType(
                                                TrackSelectionOverride(
                                                    group.mediaTrackGroup,
                                                    listOf(track.trackIndex)
                                                )
                                            )
                                            .build()
                                }

                                showAudio = false
                            }
                        ) {
                            Text(track.label)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAudio = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showCaptions) {
        AlertDialog(
            onDismissRequest = { showCaptions = false },
            title = { Text("Captions / Subtitles") },
            text = {
                Column {
                    TextButton(
                        onClick = {
                            player.trackSelectionParameters =
                                player.trackSelectionParameters
                                    .buildUpon()
                                    .setTrackTypeDisabled(
                                        C.TRACK_TYPE_TEXT,
                                        true
                                    )
                                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                    .build()

                            showCaptions = false
                        }
                    ) {
                        Text("Captions Off")
                    }

                    subtitleTracks.forEach { track ->
                        TextButton(
                            onClick = {
                                val groups = player.currentTracks.groups
                                val group = groups.getOrNull(track.groupIndex)

                                if (group != null) {
                                    player.trackSelectionParameters =
                                        player.trackSelectionParameters
                                            .buildUpon()
                                            .setTrackTypeDisabled(
                                                C.TRACK_TYPE_TEXT,
                                                false
                                            )
                                            .setOverrideForType(
                                                TrackSelectionOverride(
                                                    group.mediaTrackGroup,
                                                    listOf(track.trackIndex)
                                                )
                                            )
                                            .build()
                                }

                                showCaptions = false
                            }
                        ) {
                            Text(track.label)
                        }
                    }

                    if (subtitleTracks.isEmpty()) {
                        Text(
                            "No embedded subtitles found. Telugu captions need a subtitle track."
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCaptions = false }) {
                    Text("Close")
                }
            }
        )
    }
}
