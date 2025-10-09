package com.example.aichat.network

import com.example.aichat.model.ApiRequest
import com.example.aichat.model.ApiResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface AIApiService {
    @POST("chat/completions")
    suspend fun sendMessage(
        @Header("Authorization") authorization: String,
        @Header("Content-Type") contentType: String = "application/json",
        @Body request: ApiRequest
    ): Response<ApiResponse>
}