package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SchoolReportRepository
import com.example.data.StudentPreferences
import com.example.data.mapPortugueseError
import com.example.data.unwrapFirestoreException
import com.example.model.BullyingReport
import com.example.model.LinkedSchool
import com.example.model.ReportCategory
import com.example.model.ReportLocation
import com.example.model.ReportSeverity
import com.example.model.ReportStatus
import com.example.model.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StudentFormState(
    val codeInput: String = "",
    val isLinkingSchool: Boolean = false,
    val linkError: String? = null,
    val category: ReportCategory = ReportCategory.VERBAL,
    val severity: ReportSeverity = ReportSeverity.MEDIA,
    val location: ReportLocation = ReportLocation.PATIO,
    val incidentPeriod: String = "",
    val description: String = "",
    val isSubmitting: Boolean = false,
    val submitError: String? = null,
    val submittedReceipt: BullyingReport? = null,
    val searchProtocol: String = "",
    val statusFilter: ReportStatus? = null
)

class StudentViewModel(
    private val repository: SchoolReportRepository,
    private val preferences: StudentPreferences,
    private val currentUserId: String
) : ViewModel() {

    private val _firestoreSchools = MutableStateFlow<List<LinkedSchool>>(emptyList())
    val savedSchools: StateFlow<List<LinkedSchool>> = _firestoreSchools.asStateFlow()

    private val _isSwitchingSchool = MutableStateFlow(false)
    val isSwitchingSchool: StateFlow<Boolean> = _isSwitchingSchool.asStateFlow()
    private var didAttemptLegacyMigration = false

    init {
        viewModelScope.launch {
            repository.observeStudentLinkedSchools(currentUserId)
                .catch { error ->
                    val fsError = error.unwrapFirestoreException()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Erro ao sincronizar escolas vinculadas da conta Google", fsError ?: error)
                }
                .collect { cloudSchools ->
                    _firestoreSchools.value = cloudSchools
                    if (cloudSchools.isNotEmpty()) {
                        val local = preferences.observeLinkedSchool(currentUserId).firstOrNull()
                        if (local == null || cloudSchools.none { it.schoolId == local.schoolId }) {
                            preferences.saveLinkedSchool(currentUserId, cloudSchools.first())
                        }
                    } else if (!didAttemptLegacyMigration) {
                        didAttemptLegacyMigration = true
                        val legacyLocal = preferences.observeLinkedSchool(currentUserId).firstOrNull()
                        if (legacyLocal != null) {
                            repository.saveStudentLinkedSchool(
                                currentUserId,
                                legacyLocal.copy(uid = currentUserId)
                            )
                        }
                    }
                }
        }
    }

    val linkedSchool: StateFlow<LinkedSchool?> = combine(
        _firestoreSchools,
        preferences.observeLinkedSchool(currentUserId),
        _isSwitchingSchool
    ) { cloudSchools, localCached, switching ->
        if (switching) {
            null
        } else {
            localCached?.takeIf { local ->
                cloudSchools.isEmpty() || cloudSchools.any { it.schoolId == local.schoolId }
            } ?: cloudSchools.firstOrNull()
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = null
    )

    val reportsState: StateFlow<UiState<List<BullyingReport>>> =
        repository.observeStudentReports(currentUserId)
            .map<List<BullyingReport>, UiState<List<BullyingReport>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = error.unwrapFirestoreException()
                if (fsError == null && error is CancellationException) throw error
                val rootError = fsError ?: error
                Log.w(TAG, "Erro ao observar protocolos do estudante", rootError)
                emit(UiState.Error(mapPortugueseError(rootError, "Não foi possível carregar seus protocolos.")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = UiState.Loading
            )

    private val _formState = MutableStateFlow(StudentFormState())
    val formState: StateFlow<StudentFormState> = _formState.asStateFlow()

    fun updateCodeInput(value: String) {
        _formState.update { it.copy(codeInput = value.uppercase(), linkError = null) }
    }

    fun validateAndLinkSchool() {
        val raw = _formState.value.codeInput.trim()
        if (raw.length < 4) {
            _formState.update { it.copy(linkError = "Digite o código completo fornecido pela escola (ex.: ESC-8492).") }
            return
        }
        viewModelScope.launch {
            _formState.update { it.copy(isLinkingSchool = true, linkError = null) }
            val result = repository.linkStudentToSchool(currentUserId, raw)
            result.onSuccess { school ->
                preferences.saveLinkedSchool(currentUserId, school)
                _isSwitchingSchool.value = false
                _formState.update { it.copy(isLinkingSchool = false, codeInput = "", linkError = null) }
            }.onFailure { error ->
                _formState.update {
                    it.copy(
                        isLinkingSchool = false,
                        linkError = mapPortugueseError(error, "Código inválido ou não encontrado.")
                    )
                }
            }
        }
    }

    fun selectSavedSchool(school: LinkedSchool) {
        viewModelScope.launch {
            preferences.saveLinkedSchool(currentUserId, school)
            repository.saveStudentLinkedSchool(currentUserId, school.copy(uid = currentUserId))
            _isSwitchingSchool.value = false
            _formState.update { it.copy(linkError = null, submitError = null) }
        }
    }

    fun requestSwitchSchool() {
        _isSwitchingSchool.value = true
        _formState.update { it.copy(linkError = null, submitError = null) }
    }

    fun cancelSwitchSchool() {
        _isSwitchingSchool.value = false
        _formState.update { it.copy(linkError = null) }
    }

    fun removeSavedSchool(schoolId: String) {
        viewModelScope.launch {
            repository.unlinkStudentSchool(currentUserId, schoolId)
                .onSuccess {
                    val remaining = _firestoreSchools.value.filterNot { it.schoolId == schoolId }
                    val cached = preferences.observeLinkedSchool(currentUserId).firstOrNull()
                    if (cached?.schoolId == schoolId) {
                        val next = remaining.firstOrNull()
                        if (next != null) {
                            preferences.saveLinkedSchool(currentUserId, next)
                        } else {
                            preferences.clearLinkedSchool(currentUserId)
                        }
                    }
                    _formState.update { it.copy(linkError = null) }
                }
                .onFailure { error ->
                    _formState.update {
                        it.copy(linkError = mapPortugueseError(error, "Não foi possível remover o vínculo da escola."))
                    }
                }
        }
    }

    fun updateCategory(category: ReportCategory) {
        _formState.update { it.copy(category = category, submitError = null) }
    }

    fun updateSeverity(severity: ReportSeverity) {
        _formState.update { it.copy(severity = severity, submitError = null) }
    }

    fun updateLocation(location: ReportLocation) {
        _formState.update { it.copy(location = location, submitError = null) }
    }

    fun updateIncidentPeriod(period: String) {
        if (period.length <= 60) {
            _formState.update { it.copy(incidentPeriod = period, submitError = null) }
        }
    }

    fun updateDescription(description: String) {
        if (description.length <= 2000) {
            _formState.update { it.copy(description = description, submitError = null) }
        }
    }

    fun submitReport() {
        val school = linkedSchool.value
        if (school == null) {
            _formState.update { it.copy(submitError = "Vincule uma escola antes de enviar.") }
            return
        }
        val state = _formState.value
        val periodTrim = state.incidentPeriod.trim()
        val descTrim = state.description.trim()

        if (periodTrim.length < 2) {
            _formState.update { it.copy(submitError = "Informe quando ocorreu (ex.: Hoje, intervalo).") }
            return
        }
        if (descTrim.length < 20) {
            _formState.update {
                it.copy(submitError = "Conte com um pouco mais de detalhes (mínimo de 20 caracteres).")
            }
            return
        }

        viewModelScope.launch {
            _formState.update { it.copy(isSubmitting = true, submitError = null) }
            val result = repository.submitReport(
                schoolId = school.schoolId,
                schoolName = school.schoolName,
                category = state.category,
                severity = state.severity,
                location = state.location,
                incidentPeriod = periodTrim,
                description = descTrim
            )
            result.onSuccess { receipt ->
                _formState.update {
                    it.copy(
                        isSubmitting = false,
                        incidentPeriod = "",
                        description = "",
                        submitError = null,
                        submittedReceipt = receipt
                    )
                }
            }.onFailure { error ->
                _formState.update {
                    it.copy(
                        isSubmitting = false,
                        submitError = mapPortugueseError(error, "Não foi possível registrar a denúncia.")
                    )
                }
            }
        }
    }

    fun dismissReceipt() {
        _formState.update { it.copy(submittedReceipt = null) }
    }

    fun updateProtocolSearch(query: String) {
        _formState.update { it.copy(searchProtocol = query) }
    }

    fun updateStatusFilter(status: ReportStatus?) {
        _formState.update { it.copy(statusFilter = status) }
    }

    private companion object {
        const val TAG = "StudentVM"
    }
}
