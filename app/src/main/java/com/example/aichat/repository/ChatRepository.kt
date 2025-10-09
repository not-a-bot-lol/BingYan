package com.example.aichat.repository

import android.content.Context
import com.example.aichat.model.ApiRequest
import com.example.aichat.model.ChatMessage
import com.example.aichat.model.Message
import com.example.aichat.network.NetworkHelper
import com.example.aichat.network.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

class ChatRepository(private val context: Context) {
    private val apiService = RetrofitClient.aiApiService
    private val networkHelper = NetworkHelper(context)

    /**
     * 发送消息，包含对话历史
     */
    suspend fun sendMessage(
        userMessage: String,
        conversationHistory: List<ChatMessage>
    ): Result<String> {
        return withContext(Dispatchers.IO) {
            // 检查网络连接
            if (!networkHelper.isNetworkAvailable()) {
                return@withContext Result.failure(Exception("网络不可用，请检查网络连接"))
            }

            try {
                // 构建消息历史（转换为API格式）
                val apiMessages = buildMessageHistory(conversationHistory, userMessage)

                val request = ApiRequest(
                    messages = apiMessages,
                    stream = false
                )

                // 使用协程超时控制
                val response = withTimeout(3000000) { // 120秒超时
                    apiService.sendMessage(
                        authorization = "Bearer ${RetrofitClient.API_KEY}",
                        request = request
                    )
                }

                if (response.isSuccessful) {
                    val apiResponse = response.body()
                    if (apiResponse?.choices?.isNotEmpty() == true) {
                        Result.success(apiResponse.choices[0].message.content)
                    } else {
                        Result.failure(Exception("AI没有返回有效回复"))
                    }
                } else {
                    when (response.code()) {
                        400 -> Result.failure(Exception("请求参数错误"))
                        401 -> Result.failure(Exception("API密钥无效"))
                        429 -> Result.failure(Exception("请求过于频繁，请稍后重试"))
                        500 -> Result.failure(Exception("服务器内部错误"))
                        503 -> Result.failure(Exception("服务暂时不可用"))
                        else -> {
                            val errorBody = response.errorBody()?.string() ?: "未知错误"
                            Result.failure(Exception("API错误: ${response.code()} - $errorBody"))
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Result.failure(Exception("请求超时，请检查网络连接或稍后重试"))
            } catch (e: Exception) {
                // 更详细的错误信息
                val errorMessage = when {
                    e.message?.contains("Unable to resolve host") == true -> "网络连接失败，请检查网络设置"
                    e.message?.contains("timeout") == true -> "请求超时，请稍后重试"
                    e.message?.contains("canceled") == true -> "请求被取消"
                    else -> "网络错误: ${e.message ?: "未知错误"}"
                }
                Result.failure(Exception(errorMessage))
            }
        }
    }

    /**
     * 构建消息历史，限制token数量
     */
    private fun buildMessageHistory(
        conversationHistory: List<ChatMessage>,
        newMessage: String
    ): List<Message> {
        val apiMessages = mutableListOf<Message>()

        // 添加系统消息（可选）
        apiMessages.add(Message(role = "system", content = "你是一个有用的AI助手。"))

        // 添加历史消息（限制数量以避免超出token限制）
        val maxHistoryMessages = 10 // 最多保留10轮历史对话
        val recentHistory = conversationHistory.takeLast(maxHistoryMessages * 2) // 用户和AI各一条为一轮

        recentHistory.forEach { chatMessage ->
            apiMessages.add(
                Message(
                    role = if (chatMessage.isUser) "user" else "assistant",
                    content = chatMessage.content
                )
            )
        }

        // 添加新消息
        apiMessages.add(Message(role = "user", content = newMessage))

        return apiMessages
    }

    /**
     * 估算消息的token数量（简化版）
     */
    private fun estimateTokens(text: String): Int {
        // 简单估算：英文大约1个token=4个字符，中文大约1个token=2个字符
        val chineseChars = text.count { it in '\u4e00'..'\u9fff' }
        val otherChars = text.length - chineseChars
        return (chineseChars / 2 + otherChars / 4).coerceAtLeast(1)
    }
}