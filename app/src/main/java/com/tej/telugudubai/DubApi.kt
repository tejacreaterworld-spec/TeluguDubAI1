package com.tej.telugudubai

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.*

data class CreateJobResponse(val job_id: String, val status: String, val message: String? = null)
data class JobStatusResponse(
    val job_id: String,
    val status: String,
    val progress: Int = 0,
    val message: String? = null,
    val output_url: String? = null
)

interface DubApi {
    @Multipart
    @POST("jobs/upload")
    suspend fun uploadEpisode(
        @Part video: MultipartBody.Part,
        @Part("target_language") language: RequestBody,
        @Part("voice_style") voiceStyle: RequestBody,
        @Part("voice") voice: RequestBody
    ): Response<CreateJobResponse>

    @POST("jobs/url")
    suspend fun submitUrl(@Body body: Map<String, String>): Response<CreateJobResponse>

    @GET("jobs/{id}")
    suspend fun getJob(@Path("id") id: String): Response<JobStatusResponse>
}
