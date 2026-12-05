package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class LinkedSchool(
    val schoolId: String = "",
    val schoolName: String = "",
    val accessCode: String = "",
    val uid: String = "",
    @ServerTimestamp val linkedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class School(
    @DocumentId val id: String = "",
    val name: String = "",
    val city: String = "",
    val state: String = "",
    val accessCode: String = "",
    val panelCode: String = "",
    val panelPasswordHash: String? = null,
    val ownerUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasPanelPassword: Boolean get() = !panelPasswordHash.isNullOrBlank()
}

@Keep
@IgnoreExtraProperties
data class AdminSchoolMembership(
    @DocumentId val id: String = "",
    val uid: String = "",
    val schoolId: String = "",
    val schoolName: String = "",
    val city: String = "",
    val state: String = "",
    val role: String = "staff",
    @ServerTimestamp val joinedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserReportRef(
    @DocumentId val id: String = "",
    val uid: String = "",
    val schoolId: String = "",
    val reportId: String = "",
    val protocolCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BullyingReport(
    @DocumentId val id: String = "",
    val protocolCode: String = "",
    val schoolId: String = "",
    val schoolName: String = "",
    val reporterUid: String = "",
    val category: String = ReportCategory.VERBAL.raw,
    val severity: String = ReportSeverity.MEDIA.raw,
    val location: String = ReportLocation.PATIO.raw,
    val incidentPeriod: String = "",
    val description: String = "",
    val status: String = ReportStatus.RECEBIDA.raw,
    val lastMessageSenderRole: String? = null,
    val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: ReportCategory get() = ReportCategory.fromRaw(category)
    val severityEnum: ReportSeverity get() = ReportSeverity.fromRaw(severity)
    val locationEnum: ReportLocation get() = ReportLocation.fromRaw(location)
    val statusEnum: ReportStatus get() = ReportStatus.fromRaw(status)
    val lastSenderEnum: MessageSenderRole?
        get() = lastMessageSenderRole?.let { MessageSenderRole.fromRaw(it) }
}

@Keep
@IgnoreExtraProperties
data class ReportMessage(
    @DocumentId val id: String = "",
    val senderRole: String = MessageSenderRole.ALUNO.raw,
    val text: String = "",
    val reporterUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val roleEnum: MessageSenderRole get() = MessageSenderRole.fromRaw(senderRole)
}
