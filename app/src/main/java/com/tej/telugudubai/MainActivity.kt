package com.tej.telugudubai

import android.net.Uri
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import android.widget.Toast
import android.provider.MediaStore
import android.os.Environment
import android.os.Build
import android.content.Intent
import android.content.ContentValues
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser

import androidx.compose.animation.core.*

import androidx.compose.foundation.border

import androidx.compose.foundation.shape.CircleShape

import androidx.compose.ui.draw.rotate

import kotlinx.coroutines.delay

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
    val auth = remember { FirebaseAuth.getInstance() }
    var user by remember { mutableStateOf(auth.currentUser) }
    var showSplash by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(3000)
        showSplash = false
    }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { user = it.currentUser }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    if (showSplash) {
        AnimeSplashScreen()
    } else if (user == null) {
        AuthScreen()
    } else {
        TeluguDubMainApp(vm, user!!)
    }
}

@Composable
private fun AnimeSplashScreen() {
    val transition = rememberInfiniteTransition(label = "chakra")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(6000, easing = LinearEasing)
        ),
        label = "rotation"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF080611), Color(0xFF1B0D18), Color(0xFF080611))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(290.dp)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0x66FF7A18), Color(0x22FF9D00), Color.Transparent)
                    ),
                    CircleShape
                )
        )

        Box(
            modifier = Modifier
                .size(238.dp)
                .rotate(rotation)
                .border(
                    4.dp,
                    Brush.sweepGradient(
                        listOf(Color(0xFFFF4D00), Color(0xFFFFD54A),
                            Color(0x44FF6D00), Color(0xFFFF8A00))
                    ),
                    CircleShape
                )
        )

        Box(
            modifier = Modifier
                .size(208.dp)
                .rotate(-rotation * 0.65f)
                .border(
                    2.dp,
                    Brush.sweepGradient(
                        listOf(Color.Transparent, Color(0xFFFFC247),
                            Color.Transparent, Color(0xFFFF6D00))
                    ),
                    CircleShape
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(R.drawable.telugudub_logo),
                contentDescription = "TeluguDub AI Logo",
                modifier = Modifier
                    .size(142.dp)
                    .graphicsLayer {
                        scaleX = pulse
                        scaleY = pulse
                    },
                contentScale = ContentScale.Fit
            )
            Spacer(modifier = Modifier.height(30.dp))
            Text(
                "TELUGUDUB AI",
                color = Color(0xFFFFC247),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                "UNLEASH THE POWER OF ANIME",
                color = Color(0xFFFF914D),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}@Composable
private fun TeluguDubMainApp(vm: DubViewModel, user: FirebaseUser) {
    val state by vm.state.collectAsState()
    var apiUrl by remember { mutableStateOf(BuildConfig.DEFAULT_API_BASE_URL) }
    var showSettings by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf("Home") }
    BackHandler(enabled = selectedTab != "Home") {
        selectedTab = "Home"
    }
    val context = LocalContext.current

    LaunchedEffect(selectedTab) {
        if (selectedTab == "My Projects") vm.refreshSavedVideos()
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            vm.selectVideo(it)
            selectedTab = "Voice Studio"
        }
    }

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
            Column(Modifier.fillMaxSize()) {
                Column(
                    Modifier.weight(1f).fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                if (selectedTab == "Home") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(R.drawable.telugudub_logo),
                            contentDescription = "TeluguDub AI Logo",
                            modifier = Modifier.size(58.dp),
                            contentScale = ContentScale.Fit
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("TeluguDub ", color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    style = MaterialTheme.typography.titleLarge)
                                Text("AI", color = Color(0xFF45D8FF),
                                    fontWeight = FontWeight.Black,
                                    style = MaterialTheme.typography.titleLarge)
                            }
                            Text("AI Anime Dubbing Studio",
                                color = Color(0xFFB9A9D1),
                                style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { showSettings = !showSettings }) {
                            Icon(Icons.Default.Settings, "Settings", tint = Color.White)
                        }
                    }

                    AnimeHeroBanner()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { picker.launch(arrayOf("video/*")) },
                            modifier = Modifier.weight(1f).height(112.dp),
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF7139B9)
                            )
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(27.dp))
                                Text("Upload Video", fontWeight = FontWeight.Bold)
                                Text("Choose anime video",
                                    style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Button(
                            onClick = {
                                Toast.makeText(context,
                                    "URL importing is coming soon.",
                                    Toast.LENGTH_LONG).show()
                            },
                            modifier = Modifier.weight(1f).height(112.dp),
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF176B9C)
                            )
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Link, null, modifier = Modifier.size(27.dp))
                                Text("Paste URL", fontWeight = FontWeight.Bold)
                                Text("Coming Soon",
                                    style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("✦", color = Color(0xFFFFD36B),
                            style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.width(8.dp))
                        Text("Powerful Features", color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { selectedTab = "Voice Studio" }) {
                            Text("View All →", color = Violet)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val features = listOf(
                            Triple(Icons.Default.RecordVoiceOver, "Voice Studio", "Choose anime voice style"),
                            Triple(Icons.Default.Translate, "Multi-Language", "Translate to Telugu"),
                            Triple(Icons.Default.Bolt, "Fast Dubbing", "High quality audio"),
                            Triple(Icons.Default.VideoLibrary, "My Projects", "Manage dubbed videos")
                        )
                        features.forEach { feature ->
                            Card(
                                modifier = Modifier.width(150.dp),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color(0xFF211A30)
                                ),
                                onClick = {
                                    selectedTab = if (feature.second == "My Projects")
                                        "My Projects" else "Voice Studio"
                                }
                            ) {
                                Column(
                                    Modifier.padding(15.dp),
                                    verticalArrangement = Arrangement.spacedBy(9.dp)
                                ) {
                                    Icon(feature.first, null, tint = Violet,
                                        modifier = Modifier.size(27.dp))
                                    Text(feature.second, color = Color.White,
                                        fontWeight = FontWeight.Bold)
                                    Text(feature.third, color = Color(0xFFB9A9D1),
                                        style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF302044)
                        )
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Star, null,
                                tint = Color(0xFFFFD36B),
                                modifier = Modifier.size(34.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Premium Experience",
                                    color = Color.White, fontWeight = FontWeight.Bold)
                                Text("Unlock more features & high-quality voices",
                                    color = Color(0xFFD0C1E2),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            Text("Coming Soon", color = Color(0xFFFFD36B),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold)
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
                            }
                        }
                    }
                } else if (selectedTab == "Voice Studio") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(15.dp),
                        color = Violet.copy(alpha = .22f)
                    ) {
                        Icon(
                            Icons.Default.GraphicEq,
                            null,
                            tint = Pink,
                            modifier = Modifier.padding(12.dp).size(28.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "TELUGUDUB AI",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                        Text(
                            "NEXT-GEN ANIME VOICE STUDIO",
                            color = Color(0xFFB9A9D1),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    IconButton(onClick = { showSettings = !showSettings }) {
                        Icon(Icons.Default.Settings, "Settings", tint = Color.White)
                    }
                }

                Card(
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF29183D))
                ) {
                    Box(
                        Modifier.fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF51266F), Color(0xFF251632), Color(0xFF15101F))
                                )
                            )
                            .padding(22.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                            Surface(
                                color = Pink.copy(alpha = .16f),
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Text(
                                    "✦  AI POWERED TELUGU DUBBING",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    color = Color(0xFFFFB5D5),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                "YOUR ANIME.\nYOUR VOICES.\nYOUR LANGUAGE.",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                lineHeight = MaterialTheme.typography.headlineMedium.lineHeight
                            )
                            Text(
                                "Bring every character to life with expressive Telugu AI voices.",
                                color = Color(0xFFD8C9E8),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AssistChip(
                                    onClick = {},
                                    label = { Text("CHARACTER VOICES") },
                                    leadingIcon = { Icon(Icons.Default.Groups, null) }
                                )
                                AssistChip(
                                    onClick = {},
                                    label = { Text("AI DUB") },
                                    leadingIcon = { Icon(Icons.Default.AutoAwesome, null) }
                                )
                            }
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
                } else if (selectedTab == "My Projects") {
                    MyVideosScreen(state.savedVideos, vm)
                } else {
                    ProfileScreen(user)
                }

                }
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .navigationBarsPadding()
                        .background(Panel, RoundedCornerShape(18.dp))
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextButton(onClick = { selectedTab = "Home" }) {
                        Icon(Icons.Default.Home, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Home")
                    }
                    TextButton(onClick = { selectedTab = "Voice Studio" }) {
                        Icon(Icons.Default.Mic, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Voice Studio")
                    }
                    TextButton(onClick = { selectedTab = "My Projects" }) {
                        Icon(Icons.Default.VideoLibrary, null)
                        Spacer(Modifier.width(6.dp))
                        Text("My Projects")
                    }
                    TextButton(onClick = { selectedTab = "Profile" }) {
                        Icon(Icons.Default.Person, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Profile")
                    }
                }
            }
        }
    }
}

private fun videoUri(context: android.content.Context, file: java.io.File): Uri {
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
}

private fun playSavedVideo(context: android.content.Context, file: java.io.File) {
    runCatching {
        val uri = videoUri(context, file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "Unable to open video: ${it.message}", Toast.LENGTH_LONG).show()
    }
}

private fun shareSavedVideo(context: android.content.Context, file: java.io.File) {
    runCatching {
        val uri = videoUri(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share dubbed video"))
    }.onFailure {
        Toast.makeText(context, "Unable to share video: ${it.message}", Toast.LENGTH_LONG).show()
    }
}

private fun saveVideoToGallery(context: android.content.Context, file: java.io.File) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        throw IllegalStateException("Gallery saving requires Android 10 or newer.")
    }

    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/TeluguDubAI")
        put(MediaStore.Video.Media.IS_PENDING, 1)
    }

    val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        ?: throw IllegalStateException("Could not create Gallery entry")

    try {
        resolver.openOutputStream(uri)?.use { output ->
            file.inputStream().use { input -> input.copyTo(output) }
        } ?: throw IllegalStateException("Could not open Gallery file")

        val completed = ContentValues().apply {
            put(MediaStore.Video.Media.IS_PENDING, 0)
        }
        resolver.update(uri, completed, null, null)
    } catch (e: Exception) {
        resolver.delete(uri, null, null)
        throw e
    }
}

@Composable

@Composable
private fun AnimeHeroBanner() {
    val transition = rememberInfiniteTransition(label = "hero_chakra")
    val rotation = transition.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "rotation"
    )
    val pulse = transition.animateFloat(
        0.35f, 0.9f,
        infiniteRepeatable(
            tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF160F22))
    ) {
        Box(
            Modifier.fillMaxWidth().background(
                Brush.linearGradient(
                    listOf(Color(0xFF54245F), Color(0xFF25204B), Color(0xFF100D19))
                )
            ).padding(20.dp)
        ) {
            Box(
                Modifier.align(Alignment.CenterEnd).size(140.dp)
                    .graphicsLayer {
                        rotationZ = rotation.value
                        alpha = pulse.value
                    }
                    .border(2.dp, Color(0xFFFFA52F), CircleShape)
            )
            Box(
                Modifier.align(Alignment.CenterEnd).padding(17.dp).size(100.dp)
                    .rotate(-rotation.value)
                    .border(2.dp, Color(0xFFFFD47A), CircleShape)
            )
            Column(
                Modifier.fillMaxWidth(0.78f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("✦  YOUR ANIME, YOUR LANGUAGE",
                    color = Color(0xFFFFD47A), fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelSmall)
                Text("Watch Anime...\nin Telugu.",
                    color = Color.White, fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.headlineLarge)
                Text("Bring every character to life with expressive Telugu voices.",
                    color = Color(0xFFE0D3ED))
                Text("⚡  CHARACTER-WISE AI DUBBING",
                    color = Color(0xFFFFB64D), fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun MyVideosScreen(videos: List<SavedVideo>, vm: DubViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var menuVideo by remember { mutableStateOf<SavedVideo?>(null) }
    var pendingDelete by remember { mutableStateOf<SavedVideo?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            "MY VIDEOS",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            color = Color.White
        )
        Text(
            "Your completed Telugu dubbed episodes",
            color = Color(0xFFC8BED5)
        )

        if (videos.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Default.VideoLibrary,
                        null,
                        tint = Violet,
                        modifier = Modifier.size(48.dp)
                    )
                    Text("No dubbed videos yet", fontWeight = FontWeight.Bold)
                    Text(
                        "Your completed episodes will appear here.",
                        color = Color(0xFFB8AEC7)
                    )
                }
            }
        }

        videos.forEach { video ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Movie,
                        null,
                        tint = Pink,
                        modifier = Modifier.size(38.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(video.name, fontWeight = FontWeight.Bold, maxLines = 2)
                        Text(
                            String.format("%.1f MB", video.sizeBytes / (1024f * 1024f)),
                            color = Color(0xFFB8AEC7),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Box {
                        IconButton(onClick = { menuVideo = video }) {
                            Icon(Icons.Default.MoreVert, "Video options")
                        }
                        DropdownMenu(
                            expanded = menuVideo == video,
                            onDismissRequest = { menuVideo = null }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Play video") },
                                leadingIcon = { Icon(Icons.Default.PlayArrow, null) },
                                onClick = {
                                    menuVideo = null
                                    playSavedVideo(context, video.file)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Save to Gallery") },
                                leadingIcon = { Icon(Icons.Default.Download, null) },
                                onClick = {
                                    menuVideo = null
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            runCatching { saveVideoToGallery(context, video.file) }
                                        }
                                        result.onSuccess {
                                            Toast.makeText(context, "Saved to Movies/TeluguDubAI", Toast.LENGTH_LONG).show()
                                        }.onFailure {
                                            Toast.makeText(context, "Gallery save failed: ${it.message}", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Share video") },
                                leadingIcon = { Icon(Icons.Default.Share, null) },
                                onClick = {
                                    menuVideo = null
                                    shareSavedVideo(context, video.file)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete") },
                                leadingIcon = {
                                    Icon(Icons.Default.DeleteOutline, null)
                                },
                                onClick = {
                                    pendingDelete = video
                                    menuVideo = null
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { video ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete video?") },
            text = { Text("Are you sure you want to delete ${video.name}? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteSavedVideo(video)
                    pendingDelete = null
                }) {
                    Text("Confirm delete", color = Pink)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            },
            containerColor = Panel,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFC8BED5)
        )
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
