package com.tej.telugudubai

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

private val Ink = Color(0xFF100D19)
private val Panel = Color(0xFF211A30)
private val Violet = Color(0xFF9B6CFF)
private val Pink = Color(0xFFFF6EAD)

private val MaleVoices = listOf("satvik", "anirban", "nakul", "vasant", "siddhant")
private val FemaleVoices = listOf("charvi", "ahana", "vaidehi", "malini", "jahnavi")
private val AllVoices = MaleVoices + FemaleVoices

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TeluguDubApp() }
    }
}

@Composable
fun TeluguDubApp(vm: DubViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    var apiUrl by remember { mutableStateOf(BuildConfig.DEFAULT_API_BASE_URL) }
    var showSettings by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? -> uri?.let(vm::selectVideo) }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Violet,
            secondary = Pink,
            background = Ink,
            surface = Panel,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF241638), Ink, Color(0xFF0B0A11)))
            )
        ) {
            Column(
                Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(15.dp),
                        color = Violet.copy(alpha = .2f)
                    ) {
                        Icon(
                            Icons.Default.GraphicEq,
                            null,
                            tint = Violet,
                            modifier = Modifier.padding(12.dp).size(28.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "TELUGUDUB",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            "AI ANIME VOICE STUDIO",
                            color = Color(0xFFB9A9D1),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    IconButton(onClick = { showSettings = !showSettings }) {
                        Icon(Icons.Default.Settings, "Settings", tint = Color.White)
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = Panel.copy(alpha = .94f))) {
                    Column(
                        Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Your episode. In Telugu.",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Dub anime episodes with separate Telugu voices for each character.",
                            color = Color(0xFFC8BED5)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(
                                onClick = {},
                                label = { Text("Character voices") },
                                leadingIcon = { Icon(Icons.Default.Groups, null) }
                            )
                            AssistChip(
                                onClick = {},
                                label = { Text("Telugu AI") },
                                leadingIcon = { Icon(Icons.Default.Translate, null) }
                            )
                        }
                    }
                }

                Text(
                    "1. ADD YOUR EPISODE",
                    color = Violet,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                OutlinedButton(
                    onClick = { picker.launch(arrayOf("video/*")) },
                    modifier = Modifier.fillMaxWidth().height(62.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.UploadFile, null)
                    Spacer(Modifier.width(10.dp))
                    Text(state.fileName ?: "Choose video from phone", maxLines = 1)
                }

                Text(
                    "Currently, the character-wise workflow accepts uploaded video files.",
                    color = Color(0xFF9F95AE),
                    style = MaterialTheme.typography.bodySmall
                )

                Text(
                    "2. DEFAULT VOICE",
                    color = Violet,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Default voice for detected characters", fontWeight = FontWeight.Bold)
                        Text("MALE", color = Violet, fontWeight = FontWeight.Bold)
                        VoiceChips(MaleVoices, state.selectedVoice, vm)
                        Text("FEMALE", color = Violet, fontWeight = FontWeight.Bold)
                        VoiceChips(FemaleVoices, state.selectedVoice, vm)
                        Text(
                            "You can change each character's voice separately after analysis.",
                            color = Color(0xFFB8AEC7),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Button(
                    onClick = { vm.startJob() },
                    enabled = !state.loading && state.fileUri != null && state.jobId == null,
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (state.loading) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Analytics, null)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("ANALYZE EPISODE")
                }

                if (state.speakerIds.isNotEmpty()) {
                    Text(
                        "3. CHARACTER VOICE PROFILES",
                        color = Violet,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "${state.speakerIds.size} characters detected · Choose a voice for each",
                        color = Color(0xFFC8BED5)
                    )

                    state.speakerIds.forEach { speakerId ->
                        CharacterVoiceCard(
                            speakerId = speakerId,
                            voice = state.speakerVoices[speakerId] ?: "ahana",
                            segments = state.segments.filter { it.speaker_id == speakerId },
                            onVoiceSelected = { vm.setSpeakerVoice(speakerId, it) }
                        )
                    }

                    Button(
                        onClick = { vm.generateDub() },
                        enabled = !state.loading && state.jobId != null && state.outputUrl == null,
                        modifier = Modifier.fillMaxWidth().height(60.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Pink)
                    ) {
                        if (state.loading) {
                            CircularProgressIndicator(
                                Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.AutoAwesome, null)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("GENERATE TELUGU DUB", fontWeight = FontWeight.Bold)
                    }
                }

                if (state.message.isNotBlank()) {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("JOB STATUS", color = Violet, fontWeight = FontWeight.Bold)
                            Text(state.message)

                if (state.loading || state.progress > 0f) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                state.progressStage.replace("_", " ").uppercase(),
                                color = Violet,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${state.progress.toInt()}%",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        LinearProgressIndicator(
                            progress = (state.progress / 100f).coerceIn(0f, 1f),
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = Pink,
                            trackColor = Color(0xFF453653)
                        )

                        state.etaSeconds?.let { seconds ->
                            val minutes = seconds / 60
                            val remaining = seconds % 60
                            Text(
                                if (seconds > 0)
                                    "Estimated time remaining: ${minutes}m ${remaining}s"
                                else
                                    "Finishing up...",
                                color = Color(0xFFB8AEC7),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                            state.jobId?.let {
                                Text(
                                    "Session: $it",
                                    color = Color.LightGray,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            state.outputUrl?.let {
                                Text("Output saved: $it", color = Color(0xFF9DE6B2))
                            }
                        }
                    }
                }

                if (showSettings) {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Backend server", fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = apiUrl,
                                onValueChange = { apiUrl = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text("API base URL") }
                            )
                            Button(onClick = {
                                vm.setBaseUrl(apiUrl)
                                showSettings = false
                            }) {
                                Text("Save server URL")
                            }
                            Text(
                                "Use the address where your TeluguDubAI backend is running.",
                                color = Color.LightGray,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                Text(
                    "Use videos you own or have permission to dub. Processing requires the AI backend.",
                    color = Color(0xFF8E849C),
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun VoiceChips(
    voices: List<String>,
    selectedVoice: String,
    vm: DubViewModel
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        voices.chunked(3).forEach { rowVoices ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rowVoices.forEach { voice ->
                    FilterChip(
                        selected = selectedVoice == voice,
                        onClick = { vm.setVoice(voice) },
                        label = { Text(voice.replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CharacterVoiceCard(
    speakerId: String,
    voice: String,
    segments: List<DubSegment>,
    onVoiceSelected: (String) -> Unit
) {
    var expanded by remember(speakerId) { mutableStateOf(false) }

    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Person, null, tint = Violet)
                Spacer(Modifier.width(8.dp))
                Text(
                    speakerId.replaceFirstChar { it.uppercase() },
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    OutlinedButton(onClick = { expanded = true }) {
                        Text(voice.replaceFirstChar { it.uppercase() })
                        Icon(Icons.Default.ArrowDropDown, null)
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        AllVoices.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.replaceFirstChar { it.uppercase() }) },
                                onClick = {
                                    onVoiceSelected(option)
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }

            Text(
                "${segments.size} dialogue segments",
                color = Color(0xFFB8AEC7),
                style = MaterialTheme.typography.labelSmall
            )

            segments.take(2).forEach { segment ->
                Text(
                    segment.translated_text,
                    color = Color(0xFFC8BED5),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
