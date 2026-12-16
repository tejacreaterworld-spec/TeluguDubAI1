package com.tej.telugudubai

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
    sessionId: String? = null,
    segments: List<DubSegment> = emptyList(),
    onEditSegment: (String, String, (Int?) -> Unit) -> Unit = { _, _, done -> done(null) },
    onPreviewSegment: (String, Int, (File?) -> Unit) -> Unit = { _, _, done -> done(null) },
    onConfirmSegment: (String, Int, (Boolean) -> Unit) -> Unit = { _, _, done -> done(false) },
    onExportEdits: () -> Unit = {},
    isEditing: Boolean = false,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity

    var fullscreen by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    var showSpeed by remember { mutableStateOf(false) }
    var showAudio by remember { mutableStateOf(false) }
    var showCaptions by remember { mutableStateOf(false) }
    var showReEdit by remember { mutableStateOf(false) }
    var editText by remember { mutableStateOf("") }
    var chosenSegment by remember { mutableStateOf<DubSegment?>(null) }
    var generatedVersion by remember { mutableIntStateOf(0) }
    var previewFile by remember { mutableStateOf<File?>(null) }
    var wasPlayingBeforePreview by remember { mutableStateOf(false) }

    var currentPositionSeconds by remember { mutableDoubleStateOf(0.0) }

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

    LaunchedEffect(player) {
        while (true) {
            currentPositionSeconds = player.currentPosition.coerceAtLeast(0L) / 1000.0
            delay(300)
        }
    }

    val previewPlayer = remember(context) {
        ExoPlayer.Builder(context).build()
    }

    DisposableEffect(previewPlayer) {
        onDispose { previewPlayer.release() }
    }

    DisposableEffect(player, previewPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    if (wasPlayingBeforePreview) player.play() else player.pause()
                }
            }
        }
        previewPlayer.addListener(listener)
        onDispose {
            previewPlayer.removeListener(listener)
        }
    }

    val activeSegment = segments.firstOrNull {
        currentPositionSeconds >= it.start && currentPositionSeconds <= it.end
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
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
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

        if (fullscreen) {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            this.player = exoPlayer
                            useController = true
                        }
                    },
                    update = { view -> view.player = exoPlayer },
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = { setFullscreen(false) },
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Icon(
                        Icons.Default.FullscreenExit,
                        contentDescription = "Exit fullscreen",
                        tint = Color.White
                    )
                }
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = exoPlayer
                        useController = true
                    }
                },
                update = { view -> view.player = exoPlayer },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.65f)
            )
        }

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

            if (sessionId != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        modifier = Modifier.weight(1f),
                        enabled = segments.isNotEmpty(),
                        onClick = {
                            wasPlayingBeforePreview = player.isPlaying
                            player.pause()
                            chosenSegment = activeSegment
                            editText = activeSegment?.translated_text.orEmpty()
                            showReEdit = true
                        }
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Re-Edit")
                    }

                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        enabled = !isEditing,
                        onClick = onExportEdits
                    ) {
                        Text(if (isEditing) "Exporting..." else "Export Edited")
                    }
                }

                Text(
                    text = activeSegment?.let {
                        "Current dialogue: ${it.translated_text}"
                    } ?: "Current dialogue not detected. Tap Re-Edit to choose a dialogue.",
                    color = Color.LightGray,
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                Text(
                    "Re-Edit is available for videos generated with the latest app version.",
                    color = Color.LightGray,
                    style = MaterialTheme.typography.bodySmall
                )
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

    if (showReEdit) {
        AlertDialog(
            onDismissRequest = {
                previewPlayer.stop()
                if (wasPlayingBeforePreview) player.play() else player.pause()
                showReEdit = false
            },
            title = { Text("Re-Edit Telugu Dialogue") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (chosenSegment == null) {
                        Text("Select the dialogue you want to correct:")
                        segments.forEach { segment ->
                            TextButton(
                                onClick = {
                                    previewPlayer.stop()
                                    previewFile = null
                                    generatedVersion = 0
                                    chosenSegment = segment
                                    editText = segment.translated_text
                                }
                            ) {
                                Text(
                                    "${"%.1f".format(segment.start)}s • ${segment.speaker_id}: ${segment.translated_text}"
                                )
                            }
                        }
                    } else {
                        Text("Character: ${chosenSegment?.speaker_id ?: "Unknown"}")
                        Text(
                            "Time: ${"%.2f".format(chosenSegment?.start ?: 0.0)}s – ${"%.2f".format(chosenSegment?.end ?: 0.0)}s"
                        )
                        OutlinedTextField(
                            value = editText,
                            onValueChange = {
                                previewPlayer.stop()
                                editText = it
                                previewFile = null
                                generatedVersion = 0
                            },
                            label = { Text("Correct Telugu dialogue") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3,
                            maxLines = 6
                        )
                        Text(
                            "Only this dialogue audio will be regenerated. Other dialogue versions remain unchanged.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (previewFile != null) {
                            Text("Preview audio is ready.")
                            TextButton(
                                onClick = {
                                    val audio = previewFile
                                    if (audio != null) {
                                        player.pause()
                                        previewPlayer.setMediaItem(
                                            MediaItem.fromUri(android.net.Uri.fromFile(audio))
                                        )
                                        previewPlayer.prepare()
                                        previewPlayer.playWhenReady = true
                                    }
                                }
                            ) {
                                Text("Play Preview")
                            }
                        }
                    }
                }
            },
            confirmButton = {
            if (chosenSegment != null) {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(
                        enabled = editText.isNotBlank() && !isEditing,
                        onClick = {
                            val id = chosenSegment?.segment_id
                            if (id != null) {
                                onEditSegment(id, editText.trim()) { version ->
                                    if (version != null) {
                                        generatedVersion = version
                                        onPreviewSegment(id, version) { audio ->
                                            previewFile = audio
                                        }
                                    }
                                }
                            }
                        }
                    ) {
                        Text(if (isEditing) "Generating..." else "Generate Preview")
                    }
                    TextButton(
                        enabled = previewFile != null && generatedVersion > 0 && !isEditing,
                        onClick = {
                            val id = chosenSegment?.segment_id
                            if (id != null) {
                                onConfirmSegment(id, generatedVersion) { success ->
                                    if (success) {
                                        previewPlayer.stop()
                                        if (wasPlayingBeforePreview) player.play() else player.pause()
                                        showReEdit = false
                                    }
                                }
                            }
                        }
                    ) {
                        Text("Confirm Replace")
                    }
                }
            }
        },
        dismissButton = {
                TextButton(onClick = {
                    previewPlayer.stop()
                    if (wasPlayingBeforePreview) player.play() else player.pause()
                    showReEdit = false
                }) {
                    Text("Close")
                }
            }
        )
    }


}
