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
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.foundation.clickable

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
        delay(500)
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

    var selectedTab by remember { mutableStateOf("Home") }
    var selectedVideo by remember { mutableStateOf<SavedVideo?>(null) }
    BackHandler(enabled = selectedVideo != null || selectedTab != "Home") {
        if (selectedVideo != null) selectedVideo = null
        else selectedTab = "Home"
    }
    val context = LocalContext.current

    LaunchedEffect(selectedTab) {
        if (selectedTab == "My Projects") vm.refreshSavedVideos()
    }


    LaunchedEffect(selectedVideo?.sessionId) {
        selectedVideo?.sessionId?.let { sessionId ->
            vm.loadDubSession(sessionId)
        }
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
            if (selectedVideo != null) {
                AnimeVideoPlayer(
                    file = selectedVideo!!.file,
                    sessionId = selectedVideo!!.sessionId,
                    segments = if (selectedVideo!!.sessionId != null) state.segments else emptyList(),
                    onEditSegment = { segmentId, text, done ->
                        selectedVideo?.sessionId?.let { sessionId ->
                            vm.editDubSegment(sessionId, segmentId, text, done)
                        } ?: done(null)
                    },
                    onPreviewSegment = { segmentId, version, done ->
                        selectedVideo?.sessionId?.let { sessionId ->
                            vm.downloadSegmentPreview(sessionId, segmentId, version, done)
                        } ?: done(null)
                    },
                    onConfirmSegment = { segmentId, version, done ->
                        selectedVideo?.sessionId?.let { sessionId ->
                            vm.confirmDubSegment(sessionId, segmentId, version) { success ->
                                done(success)
                            }
                        } ?: done(false)
                    },
                    onExportEdits = {
                        selectedVideo!!.sessionId?.let { sessionId ->
                            vm.exportEditedDub(sessionId) { savedVideo ->
                                if (savedVideo != null) selectedVideo = savedVideo
                            }
                        }
                    },
                    isEditing = state.loading,
                    onBack = { selectedVideo = null }
                )
            } else {
            Box(Modifier.fillMaxSize()) {
                Column(
                    Modifier.fillMaxSize().padding(bottom = 110.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                if (selectedTab == "Home") {
                // CINEMATIC HOME HEADER
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(R.drawable.telugudub_logo),
                        contentDescription = "TeluguDub AI Logo",
                        modifier = Modifier.size(54.dp),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "TeluguDub ",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                "AI",
                                color = Color(0xFF45D8FF),
                                fontWeight = FontWeight.Black,
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        Text(
                            "YOUR ANIME. YOUR TELUGU.",
                            color = Color(0xFFB9A9D1),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Panel)
                            .border(
                                2.dp,
                                Brush.linearGradient(listOf(Violet, Pink)),
                                CircleShape
                            )
                            .clickable { selectedTab = "Profile" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = "Profile",
                            tint = Color.White,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }

                AnimeHeroBanner()

                // LANGUAGE STRIP
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF211A30)
                    )
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text("🇯🇵  JAPANESE", color = Color.White,
                            fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(12.dp))
                        Icon(Icons.Default.ArrowForward, null, tint = Pink)
                        Spacer(Modifier.width(12.dp))
                        Text("TELUGU  🇮🇳", color = Color(0xFFFF8BC2),
                            fontWeight = FontWeight.Bold)
                    }
                }

                // UPLOAD ACTIONS
                Text(
                    "START YOUR DUBBING",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f).height(126.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF382052)
                        ),
                        onClick = { picker.launch(arrayOf("video/*")) }
                    ) {
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF7139B9), Color(0xFF302044))
                                )
                            ).padding(14.dp)
                        ) {
                            Column(
                                Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.CloudUpload, null,
                                    tint = Color.White,
                                    modifier = Modifier.size(31.dp)
                                )
                                Spacer(Modifier.height(7.dp))
                                Text("Upload Episode", color = Color.White,
                                    fontWeight = FontWeight.Bold)
                                Text("Choose video", color = Color(0xFFDCC8F5),
                                    style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Card(
                        modifier = Modifier.weight(1f).height(126.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF173C55)
                        ),
                        onClick = {
                            Toast.makeText(
                                context,
                                "URL importing is coming soon.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    ) {
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF176B9C), Color(0xFF17263F))
                                )
                            ).padding(14.dp)
                        ) {
                            Column(
                                Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.Link, null,
                                    tint = Color.White,
                                    modifier = Modifier.size(31.dp)
                                )
                                Spacer(Modifier.height(7.dp))
                                Text("Import URL", color = Color.White,
                                    fontWeight = FontWeight.Bold)
                                Text("Coming Soon", color = Color(0xFFB9DDF5),
                                    style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // LIVE DUBBING PROGRESS
                if (state.loading || state.progress > 0f || state.jobId != null) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF241B35)
                        )
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(17.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.GraphicEq, null, tint = Pink)
                                Spacer(Modifier.width(9.dp))
                                Text("DUBBING PROGRESS",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold)
                                Spacer(Modifier.weight(1f))
                                Text("${state.progress.toInt()}%",
                                    color = Pink,
                                    fontWeight = FontWeight.ExtraBold)
                            }
                            Text(
                                state.progressStage.replace("_", " ").ifBlank {
                                    state.message
                                },
                                color = Color(0xFFD0C1E2),
                                style = MaterialTheme.typography.bodySmall
                            )
                            LinearProgressIndicator(
                                progress = (state.progress / 100f).coerceIn(0f, 1f),
                                modifier = Modifier.fillMaxWidth().height(8.dp),
                                color = Pink,
                                trackColor = Color(0xFF453653)
                            )
                            state.etaSeconds?.let { seconds ->
                                Text(
                                    if (seconds > 0)
                                        "Estimated time: ${seconds / 60}m ${seconds % 60}s"
                                    else "Finishing up...",
                                    color = Color(0xFFB8AEC7),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Text(state.message, color = Color.White,
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                // RECENT PROJECTS
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "RECENT PROJECTS",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { selectedTab = "My Projects" }) {
                        Text("View All →", color = Violet)
                    }
                }

                if (state.savedVideos.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Panel)
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.VideoLibrary, null,
                                tint = Violet,
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text("No projects yet", color = Color.White,
                                fontWeight = FontWeight.Bold)
                            Text(
                                "Your dubbed episodes will appear here.",
                                color = Color(0xFFB9A9D1),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                } else {
                    state.savedVideos.take(4).forEach { video ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(17.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Panel
                            ),
                            onClick = { selectedVideo = video }
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Violet.copy(alpha = 0.20f)
                                ) {
                                    Icon(
                                        Icons.Default.PlayArrow, null,
                                        tint = Pink,
                                        modifier = Modifier.padding(12.dp).size(25.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        video.name,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    Text(
                                        "${video.sizeBytes / (1024 * 1024)} MB",
                                        color = Color(0xFFB9A9D1),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                Icon(
                                    Icons.Default.ChevronRight, null,
                                    tint = Violet
                                )
                            }
                        }
                    }
                }

                // VOICE STUDIO FEATURE
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF302044)
                    ),
                    onClick = { selectedTab = "Voice Studio" }
                ) {
                    Box(
                        Modifier.fillMaxWidth().background(
                            Brush.linearGradient(
                                listOf(Color(0xFF49245F), Color(0xFF211A30))
                            )
                        ).padding(19.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.RecordVoiceOver, null,
                                tint = Pink,
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text("VOICE STUDIO",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold)
                                Text(
                                    "Choose character voices for your anime.",
                                    color = Color(0xFFD0C1E2),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Icon(Icons.Default.ArrowForward, null, tint = Pink)
                        }
                    }
                }


            } else if (selectedTab == "Voice Studio") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Violet.copy(alpha = 0.22f)
                        ) {
                            Icon(
                                Icons.Default.GraphicEq,
                                contentDescription = "Voice Studio",
                                tint = Pink,
                                modifier = Modifier.padding(11.dp).size(26.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "VOICE STUDIO",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                            Text(
                                "CREATE YOUR TELUGU ANIME DUB",
                                color = Color(0xFFB9A9D1),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        IconButton(onClick = { selectedTab = "Settings" }) {
                            Icon(Icons.Default.Settings, "Settings", tint = Color.White)
                        }
                    }

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF29183D))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF51266F), Color(0xFF251632))
                                    )
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFFFFB5D5)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "ANIME TO TELUGU",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    "Choose an episode and assign character voices",
                                    color = Color(0xFFD8C9E8),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Panel),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, Violet.copy(alpha = 0.35f)
                    )
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.VideoLibrary,
                                contentDescription = null,
                                tint = Pink
                            )
                            Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "01  ·  EPISODE",
                                    color = Violet,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Add your anime episode",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { picker.launch(arrayOf("video/*")) },
                            modifier = Modifier.fillMaxWidth().height(58.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                state.fileName ?: "Choose video from phone",
                                maxLines = 1
                            )
                        }

                        Text(
                            if (state.fileName != null) "Episode selected · Ready for analysis"
                            else "Select a video file from your phone to begin.",
                            color = Color(0xFFB8AEC7),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Panel),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, Violet.copy(alpha = 0.35f)
                    )
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.RecordVoiceOver,
                                contentDescription = null,
                                tint = Pink
                            )
                            Spacer(Modifier.width(9.dp))
                            Column {
                                Text(
                                    "02  ·  DEFAULT VOICE",
                                    color = Violet,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Choose character voices",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }

                        Text(
                            "MALE VOICES",
                            color = Color(0xFFB9A9D1),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                        VoiceChips(MaleVoices, state.selectedVoice, vm)

                        Divider(color = Violet.copy(alpha = 0.25f))

                        Text(
                            "FEMALE VOICES",
                            color = Color(0xFFB9A9D1),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                        VoiceChips(FemaleVoices, state.selectedVoice, vm)

                        Text(
                            "Each detected character can receive a different voice after analysis.",
                            color = Color(0xFFB8AEC7),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Button(
                    onClick = { vm.startJob() },
                    enabled = !state.loading && state.fileUri != null && state.jobId == null,
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF7139B5)
                    )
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



                Text(
                    "Use videos you own or have permission to dub. Processing requires the AI backend.",
                    color = Color(0xFF8E849C),
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(12.dp))
                } else if (selectedTab == "My Projects") {
                    MyVideosScreen(state.savedVideos, vm, onPlay = { selectedVideo = it })
                } else if (selectedTab == "Profile") {
                    ProfileScreen(user)
                } else if (selectedTab == "Settings") {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Violet.copy(alpha = 0.22f)
            ) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = null,
                    tint = Pink,
                    modifier = Modifier.padding(11.dp).size(25.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    "SETTINGS",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    "CUSTOMIZE YOUR DUBBING STUDIO",
                    color = Color(0xFFB9A9D1),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Panel),
            border = androidx.compose.foundation.BorderStroke(
                1.dp, Violet.copy(alpha = 0.35f)
            )
        ) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Cloud, null, tint = Pink)
                    Spacer(Modifier.width(9.dp))
                    Text(
                        "BACKEND SERVER",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedTextField(
                    value = apiUrl,
                    onValueChange = { apiUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("API base URL") }
                )
                Button(
                    onClick = { vm.setBaseUrl(apiUrl) },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF7139B5)
                    )
                ) {
                    Icon(Icons.Default.Save, null)
                    Spacer(Modifier.width(8.dp))
                    Text("SAVE SERVER URL")
                }
                Text(
                    "Enter the address where your TeluguDubAI backend is running.",
                    color = Color(0xFFB8AEC7),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Panel),
            border = androidx.compose.foundation.BorderStroke(
                1.dp, Violet.copy(alpha = 0.3f)
            )
        ) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PlayCircle, null, tint = Pink)
                    Spacer(Modifier.width(9.dp))
                    Text(
                        "VIDEO PLAYER",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text("Playback speeds: 0.5x to 2x", color = Color(0xFFE4D9EF))
                Text(
                    "Audio and subtitles: available embedded tracks",
                    color = Color(0xFFE4D9EF)
                )
                Text(
                    "Telugu subtitles require a Telugu subtitle track.",
                    color = Color(0xFFB8AEC7),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Panel),
            border = androidx.compose.foundation.BorderStroke(
                1.dp, Violet.copy(alpha = 0.3f)
            )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Violet.copy(alpha = 0.2f)
                ) {
                    Icon(
                        Icons.Default.Mic,
                        null,
                        tint = Pink,
                        modifier = Modifier.padding(10.dp).size(23.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        "TeluguDub AI",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Anime dubbing studio · Version 1.0", color = Color(0xFFB8AEC7))
                }
            }
        }
    }
}
                }
                val navItems = listOf(
                    Triple("Home", Icons.Default.Home, "Home"),
                    Triple("Voice Studio", Icons.Default.Mic, "Studio"),
                    Triple("My Projects", Icons.Default.VideoLibrary, "Projects"),
                    Triple("Profile", Icons.Default.Person, "Profile"),
                    Triple("Settings", Icons.Default.Settings, "Settings")
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(76.dp)
                            .background(Panel, RoundedCornerShape(20.dp))
                            .padding(horizontal = 4.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                    navItems.forEach { item ->
                        val selected = selectedTab == item.first
                        Column(
                            modifier = Modifier.weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) Violet.copy(alpha = 0.22f)
                                    else Color.Transparent
                                )
                                .clickable { selectedTab = item.first }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                item.second,
                                contentDescription = item.first,
                                tint = if (selected) Pink else Color(0xFFB8AEC7),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                item.third,
                                color = if (selected) Color.White else Color(0xFFB8AEC7),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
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
private fun AnimeHeroBanner() {
    val windTransition = rememberInfiniteTransition(label = "heroWind")
    val windPhase by windTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 5200,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "heroWindPhase"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF160F22)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(26.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.telugudub_anime_hero),
                contentDescription = "TeluguDub AI anime hero artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            val linePositions = remember {
                listOf(0.18f, 0.34f, 0.52f, 0.69f, 0.84f)
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                linePositions.forEachIndexed { index, yFraction ->
                    val progress = (windPhase + index * 0.21f) % 1f
                    val startX = progress * size.width
                    val y = size.height * yFraction

                    drawLine(
                        color = Color(0xFFEADFFF).copy(alpha = 0.16f),
                        start = Offset(startX, y),
                        end = Offset(
                            startX + size.width * 0.09f,
                            y - 5.dp.toPx()
                        ),
                        strokeWidth = 1.3.dp.toPx()
                    )
                }
            }
        }
    }
}
@Composable
private fun MyVideosScreen(
    videos: List<SavedVideo>,
    vm: DubViewModel,
    onPlay: (SavedVideo) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var menuVideo by remember { mutableStateOf<SavedVideo?>(null) }
    var pendingDelete by remember { mutableStateOf<SavedVideo?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Violet.copy(alpha = 0.22f)
            ) {
                Icon(
                    Icons.Default.VideoLibrary,
                    null,
                    tint = Pink,
                    modifier = Modifier.padding(11.dp).size(25.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "MY PROJECTS",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    "YOUR TELUGU DUBBED EPISODES",
                    color = Color(0xFFB9A9D1),
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Surface(
                shape = RoundedCornerShape(50.dp),
                color = Violet.copy(alpha = 0.2f)
            ) {
                Text(
                    "${videos.size} VIDEOS",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    color = Pink,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (videos.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(22.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, Violet.copy(alpha = 0.35f)
                )
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Violet.copy(alpha = 0.18f)
                    ) {
                        Icon(
                            Icons.Default.VideoLibrary,
                            null,
                            tint = Pink,
                            modifier = Modifier.padding(18.dp).size(38.dp)
                        )
                    }
                    Text(
                        "No dubbed videos yet",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "Your completed episodes will appear here.",
                        color = Color(0xFFB8AEC7),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        videos.forEach { video ->
            Card(
                onClick = { onPlay(video) },
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF21172F)
                ),
                shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, Violet.copy(alpha = 0.35f)
                )
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Violet.copy(alpha = 0.2f)
                    ) {
                        Icon(
                            Icons.Default.Movie,
                            null,
                            tint = Pink,
                            modifier = Modifier.padding(13.dp).size(30.dp)
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(Modifier.weight(1f)) {
                        Text(
                            video.name,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            String.format(
                                "%.1f MB",
                                video.sizeBytes / (1024f * 1024f)
                            ),
                            color = Color(0xFFB8AEC7),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    IconButton(onClick = { onPlay(video) }) {
                        Icon(
                            Icons.Default.PlayArrow,
                            "Play video",
                            tint = Pink
                        )
                    }

                    Box {
                        IconButton(onClick = { menuVideo = video }) {
                            Icon(
                                Icons.Default.MoreVert,
                                "Video options",
                                tint = Color.White
                            )
                        }

                        DropdownMenu(
                            expanded = menuVideo == video,
                            onDismissRequest = { menuVideo = null }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Play video") },
                                leadingIcon = {
                                    Icon(Icons.Default.PlayArrow, null)
                                },
                                onClick = {
                                    menuVideo = null
                                    onPlay(video)
                                }
                            )

                            DropdownMenuItem(
                                text = { Text("Save to Gallery") },
                                leadingIcon = {
                                    Icon(Icons.Default.Download, null)
                                },
                                onClick = {
                                    menuVideo = null
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            runCatching {
                                                saveVideoToGallery(context, video.file)
                                            }
                                        }
                                        result.onSuccess {
                                            Toast.makeText(
                                                context,
                                                "Saved to Movies/TeluguDubAI",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }.onFailure {
                                            Toast.makeText(
                                                context,
                                                "Gallery save failed: ${it.message}",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                }
                            )

                            DropdownMenuItem(
                                text = { Text("Share video") },
                                leadingIcon = {
                                    Icon(Icons.Default.Share, null)
                                },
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
            text = {
                Text("Are you sure you want to delete ${video.name}? This cannot be undone.")
            },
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF21172F)
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, Violet.copy(alpha = 0.35f)
        )
    ) {
        Column(
            Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Violet.copy(alpha = 0.2f)
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = "Character",
                        tint = Pink,
                        modifier = Modifier.padding(9.dp).size(22.dp)
                    )
                }

                Spacer(Modifier.width(10.dp))

                Column(Modifier.weight(1f)) {
                    Text(
                        speakerId.replaceFirstChar { it.uppercase() },
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "CHARACTER VOICE",
                        color = Color(0xFFB8AEC7),
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = Pink.copy(alpha = 0.15f)
                ) {
                    Text(
                        "${segments.size} lines",
                        modifier = Modifier.padding(
                            horizontal = 9.dp,
                            vertical = 5.dp
                        ),
                        color = Pink,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.GraphicEq,
                    contentDescription = null,
                    tint = Pink,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "VOICE",
                    color = Color(0xFFB8AEC7),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.weight(1f))

                Box {
                    OutlinedButton(
                        onClick = { expanded = true },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(voice.replaceFirstChar { it.uppercase() })
                        Icon(Icons.Default.ArrowDropDown, null)
                    }

                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        AllVoices.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(option.replaceFirstChar { it.uppercase() })
                                },
                                onClick = {
                                    onVoiceSelected(option)
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }

            if (segments.isNotEmpty()) {
                Divider(color = Violet.copy(alpha = 0.25f))

                Text(
                    "DIALOGUE PREVIEW",
                    color = Violet,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )

                segments.take(2).forEach { segment ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text("❝", color = Pink)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            segment.translated_text,
                            color = Color(0xFFE4D9EF),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
