package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.MarketplaceRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatViewModel(
    private val repository: MarketplaceRepository,
    private val currentUserId: String,
    private val conversationId: String
) : ViewModel() {

    val messages: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeMessages(currentUserId, conversationId)
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { list ->
                UiState.Success(list.sortedBy { it.createdAt ?: Timestamp(0, 0) })
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("ChatVM", "Error observing messages", rootError)
                emit(UiState.Error(rootError.message ?: "Erro ao carregar mensagens"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun clearError() { _errorMessage.value = null }

    fun sendMessage(conversation: Conversation, senderName: String, text: String, onSent: () -> Unit = {}) {
        if (text.isBlank()) return
        viewModelScope.launch {
            _isSending.value = true
            repository.sendMessage(conversation, currentUserId, senderName, text)
                .onSuccess { onSent() }
                .onFailure { _errorMessage.value = it.message ?: "Não foi possível enviar a mensagem." }
            _isSending.value = false
        }
    }
}
