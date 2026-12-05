package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SchoolReportRepository
import com.example.data.mapPortugueseError
import com.example.data.unwrapFirestoreException
import com.example.model.AdminSchoolMembership
import com.example.model.BullyingReport
import com.example.model.ReportSeverity
import com.example.model.ReportStatus
import com.example.model.School
import com.example.model.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SchoolPortalUiState(
    val panelCodeInput: String = "",
    val panelPasswordInput: String = "",
    val newSchoolName: String = "",
    val newSchoolCity: String = "",
    val newSchoolState: String = "",
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val passwordDialogError: String? = null,
    val statusFilter: ReportStatus? = null,
    val severityFilter: ReportSeverity? = null,
    val feedbackMessage: String? = null
)

class SchoolViewModel(
    private val repository: SchoolReportRepository,
    val currentUserId: String
) : ViewModel() {

    val adminSchoolsState: StateFlow<UiState<List<AdminSchoolMembership>>> =
        repository.observeAdminSchools(currentUserId)
            .map<List<AdminSchoolMembership>, UiState<List<AdminSchoolMembership>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = error.unwrapFirestoreException()
                if (fsError == null && error is CancellationException) throw error
                val rootError = fsError ?: error
                Log.w(TAG, "Erro ao carregar escolas administradas", rootError)
                emit(UiState.Error(mapPortugueseError(rootError, "Não foi possível carregar suas escolas.")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = UiState.Loading
            )

    private val _selectedSchoolId = MutableStateFlow<String?>(null)
    val selectedSchoolId: StateFlow<String?> = _selectedSchoolId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedSchoolState: StateFlow<UiState<School?>> = _selectedSchoolId
        .flatMapLatest { schoolId ->
            if (schoolId.isNullOrBlank()) {
                flowOf(UiState.Success(null))
            } else {
                repository.observeSchoolDetail(schoolId)
                    .map<School?, UiState<School?>> { UiState.Success(it) }
                    .catch { error ->
                        val fsError = error.unwrapFirestoreException()
                        if (fsError == null && error is CancellationException) throw error
                        val rootError = fsError ?: error
                        Log.w(TAG, "Erro ao observar escola $schoolId", rootError)
                        emit(UiState.Error(mapPortugueseError(rootError, "Erro ao carregar dados da escola.")))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val schoolReportsState: StateFlow<UiState<List<BullyingReport>>> = _selectedSchoolId
        .flatMapLatest { schoolId ->
            if (schoolId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeSchoolReports(schoolId)
                    .map<List<BullyingReport>, UiState<List<BullyingReport>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsError = error.unwrapFirestoreException()
                        if (fsError == null && error is CancellationException) throw error
                        val rootError = fsError ?: error
                        Log.w(TAG, "Erro ao observar denúncias da escola $schoolId", rootError)
                        emit(UiState.Error(mapPortugueseError(rootError, "Erro ao carregar ocorrências.")))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _uiState = MutableStateFlow(SchoolPortalUiState())
    val uiState: StateFlow<SchoolPortalUiState> = _uiState.asStateFlow()

    fun selectSchool(schoolId: String) {
        _selectedSchoolId.value = schoolId
        _uiState.update { it.copy(errorMessage = null, feedbackMessage = null) }
    }

    fun clearSelectedSchool() {
        _selectedSchoolId.value = null
        _uiState.update { it.copy(statusFilter = null, severityFilter = null, errorMessage = null) }
    }

    fun updatePanelCodeInput(value: String) {
        _uiState.update { it.copy(panelCodeInput = value.uppercase(), errorMessage = null) }
    }

    fun updatePanelPasswordInput(value: String) {
        if (value.length <= 64) {
            _uiState.update { it.copy(panelPasswordInput = value, errorMessage = null) }
        }
    }

    fun clearPasswordDialogError() {
        _uiState.update { it.copy(passwordDialogError = null) }
    }

    fun updateNewSchoolName(value: String) {
        if (value.length <= 120) _uiState.update { it.copy(newSchoolName = value, errorMessage = null) }
    }

    fun updateNewSchoolCity(value: String) {
        if (value.length <= 80) _uiState.update { it.copy(newSchoolCity = value, errorMessage = null) }
    }

    fun updateNewSchoolState(value: String) {
        if (value.length <= 4) _uiState.update { it.copy(newSchoolState = value.uppercase(), errorMessage = null) }
    }

    fun updateStatusFilter(status: ReportStatus?) {
        _uiState.update { it.copy(statusFilter = status) }
    }

    fun updateSeverityFilter(severity: ReportSeverity?) {
        _uiState.update { it.copy(severityFilter = severity) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }

    fun joinWithPanelCode(onJoined: (String) -> Unit) {
        val code = _uiState.value.panelCodeInput.trim()
        if (code.length < 8) {
            _uiState.update { it.copy(errorMessage = "Digite o código completo do painel (ex.: PNL-8K3M-9Q2P).") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.joinSchoolPanelWithCode(code)
                .onSuccess { membership ->
                    _selectedSchoolId.value = membership.schoolId
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            panelCodeInput = "",
                            feedbackMessage = "Acesso liberado para ${membership.schoolName}."
                        )
                    }
                    onJoined(membership.schoolId)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = mapPortugueseError(error, "Código de painel inválido.")
                        )
                    }
                }
        }
    }

    fun joinWithPanelPassword(onJoined: (String) -> Unit) {
        val password = _uiState.value.panelPasswordInput.trim()
        if (password.length < 6) {
            _uiState.update { it.copy(errorMessage = "Digite a senha do painel (mínimo 6 caracteres).") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.joinSchoolPanelWithPassword(password)
                .onSuccess { membership ->
                    _selectedSchoolId.value = membership.schoolId
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            panelPasswordInput = "",
                            feedbackMessage = "Acesso liberado para ${membership.schoolName}."
                        )
                    }
                    onJoined(membership.schoolId)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = mapPortugueseError(error, "Senha incorreta ou escola não encontrada.")
                        )
                    }
                }
        }
    }

    fun savePanelPassword(
        rawPanelCode: String,
        newPassword: String,
        confirmPassword: String,
        knownSchool: School? = null,
        onSaved: (School, Boolean) -> Unit
    ) {
        val code = rawPanelCode.trim().uppercase()
        val cleanPw = newPassword.trim()
        val cleanConfirm = confirmPassword.trim()

        if (code.length < 8) {
            _uiState.update {
                it.copy(passwordDialogError = "Informe o código de acesso completo do painel (ex.: PNL-8K3M-9Q2P).")
            }
            return
        }
        if (cleanPw.length !in 6..64) {
            _uiState.update {
                it.copy(passwordDialogError = "A senha deve ter entre 6 e 64 caracteres.")
            }
            return
        }
        if (cleanPw != cleanConfirm) {
            _uiState.update {
                it.copy(passwordDialogError = "A confirmação de senha não confere.")
            }
            return
        }

        val hadPrevious = knownSchool?.hasPanelPassword == true
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, passwordDialogError = null, errorMessage = null) }
            repository.setOrChangePanelPassword(code, cleanPw, knownSchool)
                .onSuccess { updatedSchool ->
                    _selectedSchoolId.value = updatedSchool.id
                    val actionMsg = if (hadPrevious) {
                        "Senha do painel alterada com sucesso!"
                    } else {
                        "Senha do painel cadastrada com sucesso!"
                    }
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            passwordDialogError = null,
                            feedbackMessage = actionMsg
                        )
                    }
                    onSaved(updatedSchool, hadPrevious)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            passwordDialogError = mapPortugueseError(error, "Não foi possível salvar a senha.")
                        )
                    }
                }
        }
    }

    fun createSchool(onCreated: (String) -> Unit) {
        val state = _uiState.value
        val name = state.newSchoolName.trim()
        val city = state.newSchoolCity.trim()
        val uf = state.newSchoolState.trim().uppercase()

        if (name.length < 2) {
            _uiState.update { it.copy(errorMessage = "Informe o nome da escola (mínimo 2 caracteres).") }
            return
        }
        if (city.length < 2) {
            _uiState.update { it.copy(errorMessage = "Informe a cidade.") }
            return
        }
        if (uf.length < 2) {
            _uiState.update { it.copy(errorMessage = "Informe a UF (ex.: SP).") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.createSchool(name, city, uf)
                .onSuccess { school ->
                    _selectedSchoolId.value = school.id
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            newSchoolName = "",
                            newSchoolCity = "",
                            newSchoolState = "",
                            feedbackMessage = "Escola cadastrada! Códigos gerados com segurança."
                        )
                    }
                    onCreated(school.id)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = mapPortugueseError(error, "Não foi possível cadastrar a escola.")
                        )
                    }
                }
        }
    }

    fun rotateStudentCode(school: School) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.rotateStudentCode(school)
                .onSuccess { newCode ->
                    _uiState.update {
                        it.copy(isBusy = false, feedbackMessage = "Novo código para alunos: $newCode")
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isBusy = false, errorMessage = mapPortugueseError(error, "Falha ao rotacionar código."))
                    }
                }
        }
    }

    fun rotatePanelCode(school: School) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.rotatePanelCode(school)
                .onSuccess { newCode ->
                    _uiState.update {
                        it.copy(isBusy = false, feedbackMessage = "Novo código do painel: $newCode")
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isBusy = false, errorMessage = mapPortugueseError(error, "Falha ao rotacionar código."))
                    }
                }
        }
    }

    fun updateReportStatus(schoolId: String, reportId: String, newStatus: ReportStatus) {
        viewModelScope.launch {
            repository.updateReportStatus(schoolId, reportId, newStatus)
                .onSuccess {
                    _uiState.update { it.copy(feedbackMessage = "Status atualizado para ${newStatus.labelPt}.") }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(errorMessage = mapPortugueseError(error, "Não foi possível atualizar o status."))
                    }
                }
        }
    }

    private companion object {
        const val TAG = "SchoolVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
