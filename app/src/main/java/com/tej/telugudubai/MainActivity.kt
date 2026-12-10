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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TeluguDubApp() }
    }
}

@Composable
fun TeluguDubApp(vm: DubViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    var videoUrl by remember { mutableStateOf("") }
    var apiUrl by remember { mutableStateOf(BuildConfig.DEFAULT_API_BASE_URL) }
    var showSettings by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? -> uri?.let(vm::selectVideo) }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Violet, secondary = Pink, background = Ink,
            surface = Panel, onBackground = Color.White, onSurface = Color.White
        )
    ) {
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF241638), Ink, Color(0xFF0B0A11)))
        )) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(15.dp), color = Violet.copy(alpha = .2f)) {
                        Icon(Icons.Default.GraphicEq, null, tint = Violet, modifier = Modifier.padding(12.dp).size(28.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("TELUGUDUB", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                        Text("AI ANIME VOICE STUDIO", color = Color(0xFFB9A9D1), style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { showSettings = !showSettings }) {
                        Icon(Icons.Default.Settings, "Settings", tint = Color.White)
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = Panel.copy(alpha = .94f))) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Your episode. In Telugu.", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Turn supported videos into cinematic Telugu dubs with character-specific voices.", color = Color(0xFFC8BED5))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(onClick = {}, label = { Text("Multi-character") }, leadingIcon = { Icon(Icons.Default.Groups, null) })
                            AssistChip(onClick = {}, label = { Text("Telugu AI") }, leadingIcon = { Icon(Icons.Default.Translate, null) })
                        }
                    }
                }

                Text("1. ADD YOUR EPISODE", color = Violet, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                OutlinedButton(
                    onClick = { picker.launch(arrayOf("video/*")) },
                    modifier = Modifier.fillMaxWidth().height(62.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.UploadFile, null)
                    Spacer(Modifier.width(10.dp))
                    Text(if (state.fileName == null) "Choose video from phone" else state.fileName!!)
                }
                Text("OR PASTE A VIDEO LINK", color = Color(0xFFB9A9D1), style = MaterialTheme.typography.labelSmall)
                OutlinedTextField(
                    value = videoUrl, onValueChange = { videoUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("https://…") },
                    leadingIcon = { Icon(Icons.Default.Link, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                Text("Only direct video URLs or sources supported by your configured backend can be processed.", color = Color(0xFF9F95AE), style = MaterialTheme.typography.bodySmall)

                Text("2. DUBBING SETTINGS", color = Violet, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SettingRow("Output language", "Telugu (తెలుగు)", Icons.Default.Translate)
                        Text("Select Telugu voice", fontWeight = FontWeight.Bold)
                        Text("MALE", color = Violet, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("satvik", "anirban", "nakul").forEach { v ->
                                FilterChip(selected = state.selectedVoice == v, onClick = { vm.setVoice(v) }, label = { Text(v.replaceFirstChar { it.uppercase() }) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("vasant", "siddhant").forEach { v ->
                                FilterChip(selected = state.selectedVoice == v, onClick = { vm.setVoice(v) }, label = { Text(v.replaceFirstChar { it.uppercase() }) })
                            }
                        }
                        Text("FEMALE", color = Violet, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("charvi", "Ahana", "vaidehi").forEach { v ->
                                val id = v.lowercase()
                                FilterChip(selected = state.selectedVoice == id, onClick = { vm.setVoice(id) }, label = { Text(v.replaceFirstChar { it.uppercase() }) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("malini", "jahnavi").forEach { v ->
                                FilterChip(selected = state.selectedVoice == v, onClick = { vm.setVoice(v) }, label = { Text(v.replaceFirstChar { it.uppercase() }) })
                            }
                        }
                        Text("CUSTOM / LYRIC LITE", color = Violet, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("hero", "hero_new").forEach { v ->
                                FilterChip(selected = state.selectedVoice == v, onClick = { vm.setVoice(v) }, label = { Text(if (v == "hero_new") "Hero 2" else "Hero") })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("villain", "energetic").forEach { v ->
                                FilterChip(selected = state.selectedVoice == v, onClick = { vm.setVoice(v) }, label = { Text(v.replaceFirstChar { it.uppercase() }) })
                            }
                        }
                        Text("Selected: ${state.selectedVoice}", color = Violet, style = MaterialTheme.typography.bodySmall)
                        Text("One voice per job for now. Automatic character-wise voice assignment is not connected yet.", color = Color(0xFFB8AEC7), style = MaterialTheme.typography.bodySmall)
                        SettingRow("Original background audio", "Preserve where possible", Icons.Default.MusicNote)
                        SettingRow("Subtitles", "Telugu subtitles", Icons.Default.Subtitles)
                    }
                }

                Button(
                    onClick = { vm.startJob(videoUrl) },
                    enabled = !state.loading && (state.fileUri != null || videoUrl.startsWith("http")),
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (state.loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.AutoAwesome, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.loading) "Sending episode…" else "CREATE TELUGU DUB")
                }

                if (state.message.isNotBlank()) {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("JOB STATUS", color = Violet, fontWeight = FontWeight.Bold)
                            Text(state.message)
                            state.jobId?.let { Text("Job ID: $it", color = Color.LightGray, style = MaterialTheme.typography.bodySmall) }
                            state.outputUrl?.let { Text("Output: $it", color = Color(0xFF9DE6B2)) }
                        }
                    }
                }

                if (showSettings) {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Backend server", fontWeight = FontWeight.Bold)
                            OutlinedTextField(apiUrl, { apiUrl = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("API base URL") })
                            Button(onClick = { vm.setBaseUrl(apiUrl); showSettings = false }) { Text("Save server URL") }
                            Text("Emulator default: http://10.0.2.2:8000/ . For a real phone, use your computer's LAN IP or a hosted HTTPS server.", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Text("Use videos you own or have permission to dub. Processing requires a configured AI backend.", color = Color(0xFF8E849C), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SettingRow(title: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Violet)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(value, color = Color(0xFFB8AEC7), style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.Default.ChevronRight, null, tint = Color.Gray)
    }
}
