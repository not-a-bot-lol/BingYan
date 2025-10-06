package com.example.aichat.model

data class ApiRequest(
    val model: String = "deepseek-chat",
    val messages: List<Message>,
    val stream: Boolean = false
)

data class Message(
    val role: String,
    val content: String
)

data class ApiResponse(
    val choices: List<Choice>
)

data class Choice(
    val message: Message
)