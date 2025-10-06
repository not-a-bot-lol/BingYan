package com.example.aichat.repository


import com.example.aichat.model.ApiRequest
import com.example.aichat.model.Message
import com.example.aichat.network.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ChatRepository {
    private val apiService = RetrofitClient.aiApiService

    suspend fun sendMessage(message: String): String {
        return withContext(Dispatchers.IO) {
            try {
                val request = ApiRequest(
                    messages = listOf(
                        Message(role = "user", content = message)
                    )
                )

                val response = apiService.sendMessage(
                    authorization = "Bearer ${RetrofitClient.API_KEY}",
                    request = request
                )

                response.choices.firstOrNull()?.message?.content ?: "抱歉，我没有收到回复"
            } catch (e: Exception) {
                "网络错误: ${e.message}"
            }
        }
    }
}