package com.example.aichat.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aichat.model.ChatMessage
import com.example.aichat.repository.ChatRepository
import kotlinx.coroutines.launch

class ChatViewModel : ViewModel() {
    private val repository = ChatRepository()

    private val _messages = MutableLiveData<MutableList<ChatMessage>>()
    val messages: LiveData<MutableList<ChatMessage>> = _messages

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    init {
        _messages.value = mutableListOf()
    }

    fun sendMessage(message: String) {
        if (message.isBlank()) return

        // 添加用户消息
        val userMessage = ChatMessage(content = message, isUser = true)
        _messages.value?.add(userMessage)
        _messages.value = _messages.value // 通知观察者

        _isLoading.value = true

        viewModelScope.launch {
            try {
                val response = repository.sendMessage(message)
                // 添加AI回复
                val aiMessage = ChatMessage(content = response, isUser = false)
                _messages.value?.add(aiMessage)
                _messages.value = _messages.value
            } catch (e: Exception) {
                val errorMessage = ChatMessage(
                    content = "发送失败: ${e.message}",
                    isUser = false
                )
                _messages.value?.add(errorMessage)
                _messages.value = _messages.value
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun clearChat() {
        _messages.value?.clear()
        _messages.value = _messages.value
    }
}