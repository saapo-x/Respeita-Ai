package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SchoolReportRepository
import com.example.data.mapPortugueseError
import com.example.data.unwrapFirestoreException
import com.example.model.BullyingReport
import com.example.model.MessageSenderRole
import com.example.model.ReportMessage
import com.example.model.ReportStatus
import com.example.model.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatComposerState(
    val draft: String = "",
    val isSending: Boolean = false,
    val isUpdatingStatus: Boolean = false,
    val errorMessage: String? = null
)

class ReportChatViewModel(
    private val repository: SchoolReportRepository,
    private val schoolId: String,
    private val reportId: String
) : ViewModel() {

    val reportState: StateFlow<UiState<BullyingReport?>> =
        repository.observeReport(schoolId, reportId)
            .map<BullyingReport?, UiState<BullyingReport?>> { UiState.Success(it) }
            .catch { error ->
                val fsError = error.unwrapFirestoreException()
                if (fsError == null && error is CancellationException) throw error
                val rootError = fsError ?: error
                Log.w(TAG, "Erro ao observar denúncia", rootError)
                emit(UiState.Error(mapPortugueseError(rootError, "Erro ao carregar detalhes do protocolo.")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val messagesState: StateFlow<UiState<List<ReportMessage>>> =
        repository.observeReportMessages(schoolId, reportId)
            .map<List<ReportMessage>, UiState<List<ReportMessage>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = error.unwrapFirestoreException()
                if (fsError == null && error is CancellationException) throw error
                val rootError = fsError ?: error
                Log.w(TAG, "Erro ao observar mensagens", rootError)
                emit(UiState.Error(mapPortugueseError(rootError, "Erro ao carregar conversa anônima.")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _composerState = MutableStateFlow(ChatComposerState())
    val composerState: StateFlow<ChatComposerState> = _composerState.asStateFlow()

    fun updateDraft(value: String) {
        if (value.length <= 1000) {
            _composerState.update { it.copy(draft = value, errorMessage = null) }
        }
    }

    fun sendMessage(reporterUid: String, senderRole: MessageSenderRole) {
        val text = _composerState.value.draft.trim()
        if (text.isEmpty()) return
        viewModelScope.launch {
            _composerState.update { it.copy(isSending = true, errorMessage = null) }
            repository.sendReportMessage(
                schoolId = schoolId,
                reportId = reportId,
                reporterUid = reporterUid,
                senderRole = senderRole,
                text = text
            ).onSuccess {
                _composerState.update { it.copy(draft = "", isSending = false, errorMessage = null) }
            }.onFailure { error ->
                _composerState.update {
                    it.copy(
                        isSending = false,
                        errorMessage = mapPortugueseError(error, "Não foi possível enviar a mensagem.")
                    )
                }
            }
        }
    }

    fun updateStatus(newStatus: ReportStatus) {
        viewModelScope.launch {
            _composerState.update { it.copy(isUpdatingStatus = true, errorMessage = null) }
            repository.updateReportStatus(schoolId, reportId, newStatus)
                .onSuccess {
                    _composerState.update { it.copy(isUpdatingStatus = false) }
                }
                .onFailure { error ->
                    _composerState.update {
                        it.copy(
                            isUpdatingStatus = false,
                            errorMessage = mapPortugueseError(error, "Não foi possível atualizar o status.")
                        )
                    }
                }
        }
    }

    private companion object {
        const val TAG = "ReportChatVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
