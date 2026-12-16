package com.tej.telugudubai

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path

data class DubSegment(
    val segment_id: String? = null,
    val speaker_id: String,
    val source_text: String = "",
    val translated_text: String = "",
    val start: Double,
    val end: Double
)

data class AnalyzeStartResponse(
    val session_id: String,
    val status: String,
    val message: String? = null
)

data class AnalyzeDubResponse(
    val session_id: String,
    val status: String,
    val speaker_ids: List<String>,
    val speaker_voice_map: Map<String, String>,
    val segments: List<DubSegment>,
    val message: String? = null
)

data class DubProgressResponse(
    val session_id: String,
    val stage: String,
    val progress: Int,
    val message: String,
    val elapsed_seconds: Int = 0,
    val eta_seconds: Int? = null,
    val result: AnalyzeDubResponse? = null,
    val error: String? = null
)

data class GenerateDubRequest(
    val session_id: String,
    val speaker_voices: Map<String, String>
)


data class SegmentEditRequest(
    val session_id: String,
    val segment_id: String,
    val text: String? = null,
    val voice: String? = null,
    val emotion: String? = null
)

data class SegmentVersion(
    val version: Int,
    val text: String,
    val voice: String,
    val emotion: String = "normal",
    val filename: String
)

data class SegmentHistoryResponse(
    val segment_id: String,
    val selected_version: Int = 0,
    val versions: List<SegmentVersion> = emptyList()
)

data class SegmentEditResponse(
    val segment_id: String,
    val version: Int,
    val versions: List<SegmentVersion> = emptyList()
)

data class SegmentSelectRequest(
    val session_id: String,
    val segment_id: String,
    val version: Int
)

data class DubExportRequest(
    val session_id: String
)


data class DubSessionResponse(
    val session_id: String,
    val segments: List<DubSegment>,
    val speaker_ids: List<String> = emptyList()
)

interface DubApi {
    @Multipart
    @POST("dub/analyze")
    suspend fun analyzeEpisode(
        @Part video: MultipartBody.Part
    ): Response<AnalyzeStartResponse>

    @GET("dub/status/{session_id}")
    suspend fun getDubStatus(
        @Path("session_id") sessionId: String
    ): Response<DubProgressResponse>

    @POST("dub/generate")
    suspend fun generateDub(
        @Body body: GenerateDubRequest
    ): Response<okhttp3.ResponseBody>


    @GET("dub/session/{session_id}")
    suspend fun getDubSession(
        @Path("session_id") sessionId: String
    ): Response<DubSessionResponse>

    @POST("dub/segment/edit")
    suspend fun editSegment(
        @Body body: SegmentEditRequest
    ): Response<SegmentEditResponse>

    @GET("dub/segment/preview")
    suspend fun previewSegment(
        @retrofit2.http.Query("session_id") sessionId: String,
        @retrofit2.http.Query("segment_id") segmentId: String,
        @retrofit2.http.Query("version") version: Int
    ): Response<okhttp3.ResponseBody>

    @GET("dub/segment/history")
    suspend fun getSegmentHistory(
        @retrofit2.http.Query("session_id") sessionId: String,
        @retrofit2.http.Query("segment_id") segmentId: String
    ): Response<SegmentHistoryResponse>

    @POST("dub/segment/select")
    suspend fun selectSegmentVersion(
        @Body body: SegmentSelectRequest
    ): Response<okhttp3.ResponseBody>

    @POST("dub/export")
    suspend fun exportEditedDub(
        @Body body: DubExportRequest
    ): Response<okhttp3.ResponseBody>
}
