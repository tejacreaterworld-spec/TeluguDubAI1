package com.tej.telugudubai

import android.app.Application
import android.net.Uri
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okio.Buffer
import okio.BufferedSink
import okio.ForwardingSink
import okio.buffer
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

data class SavedVideo(
    val file: File,
    val name: String,
    val sizeBytes: Long,
    val modified: Long,
    val sessionId: String? = null
)

data class DubUiState(
    val fileUri: Uri? = null,
    val fileName: String? = null,
    val loading: Boolean = false,
    val message: String = "Add an episode to begin.",
    val jobId: String? = null,
    val outputUrl: String? = null,
    val selectedVoice: String = "ahana",
    val speakerIds: List<String> = emptyList(),
    val segments: List<DubSegment> = emptyList(),
    val speakerVoices: Map<String, String> = emptyMap(),
    val progress: Float = 0f,
    val progressStage: String = "",
    val etaSeconds: Int? = null,
    val savedVideos: List<SavedVideo> = emptyList()
)

private class ProgressRequestBody(
    private val delegate: RequestBody,
    private val onProgress: (Int) -> Unit
) : RequestBody() {
    override fun contentType() = delegate.contentType()
    override fun contentLength() = delegate.contentLength()

    override fun writeTo(sink: BufferedSink) {
        val total = contentLength()
        var uploaded = 0L

        val countingSink = object : ForwardingSink(sink) {
            override fun write(source: Buffer, byteCount: Long) {
                super.write(source, byteCount)
                uploaded += byteCount
                if (total > 0L) {
                    onProgress(((uploaded * 100L) / total).toInt().coerceIn(0, 100))
                }
            }
        }.buffer()

        delegate.writeTo(countingSink)
        countingSink.flush()
    }
}

class DubViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(DubUiState())
    val state = _state.asStateFlow()

    private var baseUrl = BuildConfig.DEFAULT_API_BASE_URL

    private val validVoices = listOf(
        "satvik", "charvi", "ahana", "vaidehi", "malini",
        "jahnavi", "anirban", "nakul", "vasant", "siddhant"
    )

    fun setVoice(voice: String) {
        if (voice in validVoices) {
            val current = _state.value
            _state.value = current.copy(
                selectedVoice = voice,
                speakerVoices = current.speakerIds.associateWith { voice }
            )
        }
    }

    fun setSpeakerVoice(speakerId: String, voice: String) {
        if (voice !in validVoices) return
        val current = _state.value
        _state.value = current.copy(
            speakerVoices = current.speakerVoices + (speakerId to voice)
        )
    }

    fun setBaseUrl(url: String) {
        baseUrl = if (url.endsWith("/")) url else "$url/"
    }

    fun selectVideo(uri: Uri) {
        val name = getApplication<Application>().contentResolver
            .query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(
                    android.provider.OpenableColumns.DISPLAY_NAME
                )
                if (cursor.moveToFirst() && index >= 0) {
                    cursor.getString(index)
                } else null
            } ?: "Selected video"

        _state.value = _state.value.copy(
            fileUri = uri,
            fileName = name,
            jobId = null,
            outputUrl = null,
            speakerIds = emptyList(),
            segments = emptyList(),
            speakerVoices = emptyMap(),
            progress = 0f,
            progressStage = "",
            etaSeconds = null,
            message = "Episode selected. Ready to analyze."
        )
    }

    private fun api(): DubApi {
        val client = OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.HOURS)
            .writeTimeout(2, TimeUnit.HOURS)
            .callTimeout(2, TimeUnit.HOURS)
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(DubApi::class.java)
    }

    fun startJob(url: String = "") {
        viewModelScope.launch {
            val current = _state.value
            val uri = current.fileUri

            if (uri == null) {
                _state.value = current.copy(
                    message = "Please select a video file first."
                )
                return@launch
            }

            _state.value = current.copy(
                loading = true,
                progress = 0f,
                progressStage = "Preparing upload",
                etaSeconds = null,
                message = "Preparing episode upload..."
            )

            var temp: File? = null

            try {
                val app = getApplication<Application>()
                val uploadFile = File.createTempFile(
                    "episode_upload_", ".video", app.cacheDir
                )
                temp = uploadFile

                app.contentResolver.openInputStream(uri)?.use { input ->
                    uploadFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: error("Cannot read selected video.")

                val originalBody = uploadFile.asRequestBody(
                    "application/octet-stream".toMediaType()
                )

                val progressBody = ProgressRequestBody(originalBody) { percent ->
                    _state.value = _state.value.copy(
                        progress = percent.toFloat(),
                        progressStage = "Uploading episode",
                        message = "Uploading episode: $percent%"
                    )
                }

                val part = MultipartBody.Part.createFormData(
                    "video",
                    current.fileName ?: "episode.mp4",
                    progressBody
                )

                val response = api().analyzeEpisode(part)

                if (!response.isSuccessful) {
                    error(
                        "Server error ${response.code()}: " +
                            (response.errorBody()?.string() ?: "Unknown error")
                    )
                }

                val start = response.body() ?: error("Empty upload response")
                val session = start.session_id

                _state.value = _state.value.copy(
                    jobId = session,
                    progress = 1f,
                    progressStage = "Starting analysis",
                    message = "Upload complete. Starting episode analysis..."
                )

                while (true) {
                    delay(1500)

                    val statusResponse = api().getDubStatus(session)
                    if (!statusResponse.isSuccessful) {
                        error(
                            "Status error ${statusResponse.code()}: " +
                                (statusResponse.errorBody()?.string() ?: "Unknown error")
                        )
                    }

                    val status = statusResponse.body()
                        ?: error("Empty progress response")

                    _state.value = _state.value.copy(
                        progress = status.progress.coerceIn(0, 100).toFloat(),
                        progressStage = status.stage,
                        etaSeconds = status.eta_seconds,
                        message = status.message
                    )

                    if (status.stage == "failed") {
                        error(status.error ?: status.message)
                    }

                    if (status.stage == "completed") {
                        val result = status.result
                            ?: error("Analysis completed but result is missing")

                        val voices = result.speaker_ids.associateWith { speaker ->
                            result.speaker_voice_map[speaker]
                                ?.takeIf { it in validVoices } ?: "ahana"
                        }

                        _state.value = _state.value.copy(
                            loading = false,
                            progress = 100f,
                            progressStage = "completed",
                            etaSeconds = 0,
                            jobId = result.session_id,
                            speakerIds = result.speaker_ids,
                            speakerVoices = voices,
                            segments = result.segments,
                            message = result.message
                                ?: "Analysis complete. Select a voice for each character."
                        )
                        break
                    }
                }

            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    loading = false,
                    progressStage = "failed",
                    etaSeconds = null,
                    message = "Analysis failed: ${e.message}"
                )
            } finally {
                temp?.delete()
            }
        }
    }

    private fun videosDirectory(): File {
        val app = getApplication<Application>()
        return (app.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: app.filesDir)
            .apply { mkdirs() }
    }

    fun refreshSavedVideos() {
    viewModelScope.launch {
        val videos = withContext(Dispatchers.IO) {
            val files = videosDirectory().listFiles()
                ?.filter { it.isFile && it.extension.equals("mp4", ignoreCase = true) }
                ?.sortedByDescending { it.lastModified() }
                ?: emptyList()

            files.map {
                SavedVideo(
                    it, it.name, it.length(), it.lastModified(),
                    File(it.absolutePath + ".session").takeIf { sidecar -> sidecar.isFile }
                        ?.readText()?.trim()?.takeIf { id -> id.isNotBlank() }
                )
            }
        }

        _state.value = _state.value.copy(savedVideos = videos)
    }
}

    fun loadDubSession(sessionId: String) {
        viewModelScope.launch {
            try {
                val response = api().getDubSession(sessionId)
                if (!response.isSuccessful) {
                    error("Session load failed: ${response.code()}")
                }
                val session = response.body() ?: error("Empty session response")
                _state.value = _state.value.copy(
                    segments = session.segments,
                    speakerIds = session.speaker_ids,
                    message = "Dialogue details loaded."
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    message = "Could not load dialogue details: ${e.message}"
                )
            }
        }
    }

    fun editDubSegment(
        sessionId: String,
        segmentId: String,
        text: String,
        onComplete: (Int?) -> Unit = {}
    ) {
        viewModelScope.launch {
            _state.value = _state.value.copy(
                loading = true,
                message = "Regenerating dialogue audio..."
            )
            try {
                val response = api().editSegment(
                    SegmentEditRequest(
                        session_id = sessionId,
                        segment_id = segmentId,
                        text = text
                    )
                )
                if (!response.isSuccessful) {
                    error("Dialogue edit failed: ${response.code()}: ${response.errorBody()?.string()}")
                }

                val version = response.body()?.version
                    ?: error("Generated version number missing")

                _state.value = _state.value.copy(
                    loading = false,
                    message = "Preview audio generated successfully."
                )
                onComplete(version)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    loading = false,
                    message = "Dialogue edit failed: ${e.message}"
                )
                onComplete(null)
            }
        }
    }

    fun downloadSegmentPreview(
    sessionId: String,
    segmentId: String,
    version: Int,
    onComplete: (File?) -> Unit = {}
) {
    viewModelScope.launch {
        _state.value = _state.value.copy(
            loading = true,
            message = "Downloading voice preview..."
        )
        try {
            val response = api().previewSegment(sessionId, segmentId, version)
            if (!response.isSuccessful) {
                error("Preview download failed: ${response.code()}: ${response.errorBody()?.string()}")
            }
            val body = response.body() ?: error("Empty preview audio")
            val previewFile = File(
                videosDirectory(),
                "preview_${segmentId}_v${version}.wav"
            )
            body.byteStream().use { input ->
                previewFile.outputStream().use { output -> input.copyTo(output) }
            }
            _state.value = _state.value.copy(
                loading = false,
                message = "Voice preview ready."
            )
            onComplete(previewFile)
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                loading = false,
                message = "Preview failed: ${e.message}"
            )
            onComplete(null)
        }
    }
}

fun confirmDubSegment(
    sessionId: String,
    segmentId: String,
    version: Int,
    onComplete: (Boolean) -> Unit = {}
) {
    viewModelScope.launch {
        _state.value = _state.value.copy(
            loading = true,
            message = "Confirming dialogue replacement..."
        )
        try {
            val response = api().selectSegmentVersion(
                SegmentSelectRequest(
                    session_id = sessionId,
                    segment_id = segmentId,
                    version = version
                )
            )
            if (!response.isSuccessful) {
                error("Confirm failed: ${response.code()}: ${response.errorBody()?.string()}")
            }
            _state.value = _state.value.copy(
                loading = false,
                message = "Dialogue replacement confirmed."
            )
            onComplete(true)
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                loading = false,
                message = "Confirm failed: ${e.message}"
            )
            onComplete(false)
        }
    }
}

fun exportEditedDub(
        sessionId: String,
        onComplete: (SavedVideo?) -> Unit = {}
    ) {
        viewModelScope.launch {
            _state.value = _state.value.copy(
                loading = true,
                message = "Exporting edited dubbed video..."
            )
            try {
                val response = api().exportEditedDub(DubExportRequest(session_id = sessionId))
                if (!response.isSuccessful) {
                    error("Export failed: ${response.code()}: ${response.errorBody()?.string()}")
                }
                val body = response.body() ?: error("Empty export response")
                val outputFile = File(
                    videosDirectory(),
                    "TeluguDubAI_Edit_${System.currentTimeMillis()}.mp4"
                )
                body.byteStream().use { input ->
                    outputFile.outputStream().use { output -> input.copyTo(output) }
                }
                File(outputFile.absolutePath + ".session").writeText(sessionId)

                val saved = SavedVideo(
                    outputFile, outputFile.name, outputFile.length(),
                    outputFile.lastModified(), sessionId
                )
                refreshSavedVideos()
                _state.value = _state.value.copy(
                    loading = false,
                    outputUrl = outputFile.absolutePath,
                    message = "Edited video exported successfully."
                )
                onComplete(saved)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    loading = false,
                    message = "Edited video export failed: ${e.message}"
                )
                onComplete(null)
            }
        }
    }

    fun deleteSavedVideo(video: SavedVideo) {
        val directory = videosDirectory().canonicalFile
        val target = runCatching { video.file.canonicalFile }.getOrNull() ?: return

        if (target.parentFile != directory) return

        if (target.exists() && target.isFile && target.delete()) {
            refreshSavedVideos()
        }
    }

    fun generateDub() {
        viewModelScope.launch {
            val current = _state.value
            val session = current.jobId

            if (session.isNullOrBlank()) {
                _state.value = current.copy(message = "Analyze the episode first.")
                return@launch
            }

            _state.value = current.copy(
                loading = true,
                progress = 0f,
                progressStage = "Generating Telugu voices",
                etaSeconds = null,
                message = "Generating character voices and dubbed video..."
            )

            try {
                val response = api().generateDub(
                    GenerateDubRequest(
                        session_id = session,
                        speaker_voices = current.speakerVoices
                    )
                )

                if (!response.isSuccessful) {
                    error(
                        "Server error ${response.code()}: " +
                            (response.errorBody()?.string() ?: "Unknown error")
                    )
                }

                val body = response.body() ?: error("Empty dubbed video response")
                val app = getApplication<Application>()
                val outputDir = app.getExternalFilesDir(
                    Environment.DIRECTORY_MOVIES
                ) ?: app.filesDir

                val outputFile = File(
                    outputDir,
                    "TeluguDubAI_${System.currentTimeMillis()}.mp4"
                )

                body.byteStream().use { input ->
                    outputFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                File(outputFile.absolutePath + ".session").writeText(session)

                _state.value = _state.value.copy(
                    loading = false,
                    progress = 100f,
                    progressStage = "completed",
                    outputUrl = outputFile.absolutePath,
                    message = "Telugu dubbing complete! Video saved successfully."
                )
                refreshSavedVideos()

            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    loading = false,
                    progressStage = "failed",
                    message = "Dubbing failed: ${e.message}"
                )
            }
        }
    }
}
