package com.tej.telugudubai

import android.app.Application
import android.net.Uri
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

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
    val speakerVoices: Map<String, String> = emptyMap()
)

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

    // Step 1: Upload episode and analyze its characters/dialogue.
    fun startJob(url: String = "") {
        viewModelScope.launch {
            val current = _state.value
            val uri = current.fileUri

            if (uri == null) {
                _state.value = current.copy(
                    message = "Please select a video file first. URL dubbing will be added separately."
                )
                return@launch
            }

            _state.value = current.copy(
                loading = true,
                message = "Uploading episode and analyzing characters..."
            )

            var temp: File? = null

            try {
                val app = getApplication<Application>()
                temp = File.createTempFile(
                    "episode_upload_", ".video", app.cacheDir
                )

                app.contentResolver.openInputStream(uri)?.use { input ->
                    temp.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: error("Cannot read selected video.")

                val request = temp.asRequestBody(
                    "application/octet-stream".toMediaType()
                )

                val part = MultipartBody.Part.createFormData(
                    "video",
                    current.fileName ?: "episode.video",
                    request
                )

                val response = api().analyzeEpisode(part)

                if (!response.isSuccessful) {
                    error(
                        "Server error ${response.code()}: " +
                            (response.errorBody()?.string() ?: "Unknown error")
                    )
                }

                val result = response.body()
                    ?: error("Empty analysis response")

                val voices = result.speaker_ids.associateWith { speaker ->
                    result.speaker_voice_map[speaker]
                        ?.takeIf { it in validVoices } ?: "ahana"
                }

                _state.value = _state.value.copy(
                    loading = false,
                    jobId = result.session_id,
                    speakerIds = result.speaker_ids,
                    speakerVoices = voices,
                    segments = result.segments,
                    message = result.message
                        ?: "Analysis complete. Select a voice for each character."
                )

            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    loading = false,
                    message = "Analysis failed: ${e.message}"
                )
            } finally {
                temp?.delete()
            }
        }
    }

    // Step 2: Generate Telugu voices and render the dubbed episode.
    fun generateDub() {
        viewModelScope.launch {
            val current = _state.value
            val session = current.jobId

            if (session.isNullOrBlank()) {
                _state.value = current.copy(
                    message = "Analyze the episode first."
                )
                return@launch
            }

            _state.value = current.copy(
                loading = true,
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

                val body = response.body()
                    ?: error("Empty dubbed video response")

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

                _state.value = _state.value.copy(
                    loading = false,
                    outputUrl = outputFile.absolutePath,
                    message = "Telugu dubbing complete! Video saved successfully."
                )

            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    loading = false,
                    message = "Dubbing failed: ${e.message}"
                )
            }
        }
    }
}
