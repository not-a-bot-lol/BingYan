package com.example.aichat.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.aichat.model.ChatMessage
import com.example.aichat.model.Conversation
import com.example.aichat.repository.ChatRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val chatRepository = ChatRepository(application.applicationContext)

    // 当前对话ID
    private val _currentConversationId = MutableLiveData<Long?>()
    val currentConversationId: LiveData<Long?> = _currentConversationId

    // 当前对话的消息
    private val _messages = MutableLiveData<MutableList<ChatMessage>>()
    val messages: LiveData<MutableList<ChatMessage>> = _messages

    // 所有对话列表（内存存储）- 修复这里
    private val _conversations = MutableLiveData<MutableList<Conversation>>()
    val conversations: LiveData<MutableList<Conversation>> = _conversations

    // 加载状态
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    // 错误信息
    private val _errorMessage = MutableLiveData<String?>()
    val errorMessage: LiveData<String?> = _errorMessage

    private var currentRequest: Job? = null

    init {
        _messages.value = mutableListOf()
        _conversations.value = mutableListOf()
        createNewConversation()
    }

    fun sendMessage(message: String) {
        if (message.isBlank()) return

        val conversationId = _currentConversationId.value ?: return

        // 取消之前的请求
        currentRequest?.cancel()

        // 添加用户消息
        val userMessage = ChatMessage(
            conversationId = conversationId,
            content = message,
            isUser = true
        )
        addMessageToUI(userMessage)

        // 如果是第一条用户消息，更新对话标题
        val userMessages = _messages.value?.filter { it.isUser }
        if (userMessages?.size == 1) {
            updateConversationTitle(conversationId, generateConversationTitle(message))
        }

        // 发送到AI
        sendToAI(message, conversationId)
    }

    private fun sendToAI(userMessage: String, conversationId: Long) {
        _isLoading.value = true
        _errorMessage.value = null

        currentRequest = viewModelScope.launch {
            // 获取对话历史（排除当前用户消息）
            val history = _messages.value?.filter {
                it.id != System.currentTimeMillis()
            } ?: emptyList()

            val result = chatRepository.sendMessage(userMessage, history)
            _isLoading.value = false

            result.onSuccess { response ->
                // 添加AI回复
                val aiMessage = ChatMessage(
                    conversationId = conversationId,
                    content = response,
                    isUser = false
                )
                addMessageToUI(aiMessage)
            }.onFailure { exception ->
                _errorMessage.value = exception.message

                // 添加错误消息
                val errorMessage = ChatMessage(
                    conversationId = conversationId,
                    content = "抱歉，我暂时无法回复。错误: ${exception.message}",
                    isUser = false,
                    isError = true
                )
                addMessageToUI(errorMessage)
            }
        }
    }

    fun createNewConversation() {
        val conversationId = System.currentTimeMillis()
        val conversation = Conversation(
            id = conversationId,
            title = "新对话"
        )

        // 添加到对话列表
        _conversations.value?.add(conversation)
        _conversations.value = _conversations.value

        // 切换到新对话
        switchConversation(conversationId)
    }

    fun switchConversation(conversationId: Long) {
        _currentConversationId.value = conversationId

        // 从对话列表中加载消息
        val conversation = _conversations.value?.find { it.id == conversationId }
        if (conversation?.messages?.isNotEmpty() == true) {
            _messages.value = conversation.messages.toMutableList()
        } else {
            _messages.value = mutableListOf()
            // 添加欢迎消息
            val welcomeMessage = ChatMessage(
                conversationId = conversationId,
                content = "你好！我是AI助手，有什么可以帮你的吗？",
                isUser = false
            )
            addMessageToUI(welcomeMessage)
        }
    }

    fun deleteConversation(conversationId: Long) {
        // 从对话列表中移除
        _conversations.value?.removeAll { it.id == conversationId }
        _conversations.value = _conversations.value

        // 如果删除的是当前对话，切换到新对话
        if (_currentConversationId.value == conversationId) {
            if (_conversations.value?.isNotEmpty() == true) {
                // 切换到第一个对话
                _conversations.value?.firstOrNull()?.let {
                    switchConversation(it.id)
                }
            } else {
                createNewConversation()
            }
        }
    }

    fun retryLastMessage() {
        val lastUserMessage = _messages.value?.lastOrNull { it.isUser && !it.isError }
        lastUserMessage?.let { message ->
            sendMessage(message.content)
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    private fun updateConversationTitle(conversationId: Long, title: String) {
        val conversation = _conversations.value?.find { it.id == conversationId }
        conversation?.let {
            it.title = title
            _conversations.value = _conversations.value
        }
    }

    private fun generateConversationTitle(firstMessage: String): String {
        return if (firstMessage.length > 20) {
            firstMessage.take(20) + "..."
        } else {
            firstMessage
        }
    }

    private fun addMessageToUI(message: ChatMessage) {
        // 添加到当前消息列表
        val currentMessages = _messages.value ?: mutableListOf()
        currentMessages.add(message)
        _messages.value = currentMessages

        // 同时保存到当前对话
        val conversation = _conversations.value?.find { it.id == message.conversationId }
        conversation?.let {
            if (!it.messages.any { msg -> msg.id == message.id }) {
                it.messages.add(message)
                it.updatedAt = System.currentTimeMillis()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        currentRequest?.cancel()
    }
}