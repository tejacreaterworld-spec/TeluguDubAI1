package com.tej.telugudubai

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

data class DubSegment(
    val segment_id: Int? = null,
    val speaker_id: String,
    val source_text: String = "",
    val translated_text: String = "",
    val start: Double,
    val end: Double
)

data class AnalyzeDubResponse(
    val session_id: String,
    val status: String,
    val speaker_ids: List<String>,
    val speaker_voice_map: Map<String, String>,
    val segments: List<DubSegment>,
    val message: String? = null
)

data class GenerateDubRequest(
    val session_id: String,
    val speaker_voices: Map<String, String>
)

interface DubApi {

    @Multipart
    @POST("dub/analyze")
    suspend fun analyzeEpisode(
        @Part video: MultipartBody.Part
    ): Response<AnalyzeDubResponse>

    @POST("dub/generate")
    suspend fun generateDub(
        @Body body: GenerateDubRequest
    ): Response<okhttp3.ResponseBody>
}
