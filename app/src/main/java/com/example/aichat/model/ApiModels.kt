package com.example.aichat.model

import com.google.gson.annotations.SerializedName

// API请求相关模型
data class ApiRequest(
    val model: String = "deepseek-chat",
    val messages: List<Message>,
    val stream: Boolean = false
)

data class Message(
    val role: String, // "user" or "assistant"
    val content: String
)

data class ApiResponse(
    val id: String? = null,
    val choices: List<Choice>,
    val error: ApiError? = null
)

data class Choice(
    val message: Message,
    val finish_reason: String? = null,
    val index: Int = 0
)

data class ApiError(
    val message: String? = null,
    val type: String? = null,
    val code: String? = null
)

// 应用内部使用的聊天消息模型
data class ChatMessage(
    val id: Long = System.currentTimeMillis(),
    val conversationId: Long,
    val content: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
    var isError: Boolean = false
)

// 对话会话模型
data class Conversation(
    val id: Long = System.currentTimeMillis(),
    var title: String,
    val messages: MutableList<ChatMessage> = mutableListOf(),
    val createdAt: Long = System.currentTimeMillis(),
    var updatedAt: Long = System.currentTimeMillis()
)