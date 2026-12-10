package com.tej.telugudubai

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File

data class DubUiState(
    val fileUri: Uri? = null,
    val fileName: String? = null,
    val loading: Boolean = false,
    val message: String = "Add an episode to begin.",
    val jobId: String? = null,
    val outputUrl: String? = null,
    val selectedVoice: String = "ahana"
)

class DubViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(DubUiState())
    val state = _state.asStateFlow()
    private var baseUrl = BuildConfig.DEFAULT_API_BASE_URL

    fun setVoice(voice: String) {
        if (voice in listOf("satvik", "anirban", "nakul", "vasant", "siddhant", "charvi", "ahana", "vaidehi", "malini", "jahnavi", "hero", "hero_new", "villain", "energetic")) {
            _state.value = _state.value.copy(selectedVoice = voice)
        }
    }

    fun setBaseUrl(url: String) {
        baseUrl = if (url.endsWith("/")) url else "$url/"
    }

    fun selectVideo(uri: Uri) {
        val name = getApplication<Application>().contentResolver
            .query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else null
            } ?: "Selected video"
        _state.value = _state.value.copy(fileUri = uri, fileName = name, message = "Episode selected. Ready to submit.")
    }

    private fun api(): DubApi = Retrofit.Builder()
        .baseUrl(baseUrl)
        .addConverterFactory(GsonConverterFactory.create())
        .build().create(DubApi::class.java)

    fun startJob(url: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = "Connecting to dubbing server…")
            try {
                val response = if (_state.value.fileUri != null) {
                    val app = getApplication<Application>()
                    val uri = _state.value.fileUri!!
                    val temp = File.createTempFile("episode_upload_", ".video", app.cacheDir)
                    app.contentResolver.openInputStream(uri)?.use { input ->
                        temp.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("Cannot read selected video.")
                    val request = temp.asRequestBody("application/octet-stream".toMediaType())
                    val part = MultipartBody.Part.createFormData("video", _state.value.fileName ?: "episode.video", request)
                    try {
                        api().uploadEpisode(
                            part,
                            "te".toRequestBody("text/plain".toMediaType()),
                            "anime_cinematic".toRequestBody("text/plain".toMediaType()),
                            _state.value.selectedVoice.toRequestBody("text/plain".toMediaType())
                        )
                    } finally { temp.delete() }
                } else {
                    api().submitUrl(mapOf(
                        "url" to url,
                        "target_language" to "te",
                        "voice_style" to "anime_cinematic",
                        "voice" to _state.value.selectedVoice
                    ))
                }
                if (!response.isSuccessful) error("Server error ${response.code()}: ${response.errorBody()?.string() ?: "Unknown error"}")
                val job = response.body() ?: error("Empty server response")
                _state.value = _state.value.copy(
                    loading = false, jobId = job.job_id,
                    message = "Job accepted (${job.status}). Connect the AI processing pipeline on your server to generate the final dub."
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, message = "Could not submit: ${e.message}. Check the backend URL and server.")
            }
        }
    }
}
