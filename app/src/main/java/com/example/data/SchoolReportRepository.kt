package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AdminSchoolMembership
import com.example.model.BullyingReport
import com.example.model.LinkedSchool
import com.example.model.MessageSenderRole
import com.example.model.ReportCategory
import com.example.model.ReportLocation
import com.example.model.ReportMessage
import com.example.model.ReportSeverity
import com.example.model.ReportStatus
import com.example.model.School
import com.example.model.UserReportRef
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SchoolReportRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val random = SecureRandom()

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Usuário precisa estar autenticado com Google.")

    private fun randomChars(length: Int): String {
        val alphabet = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
        return buildString(length) {
            repeat(length) {
                append(alphabet[random.nextInt(alphabet.length)])
            }
        }
    }

    private fun generateStudentCode(): String = "ESC-${randomChars(4)}"
    private fun generatePanelCode(): String = "PNL-${randomChars(4)}-${randomChars(4)}"
    private fun generateProtocolCode(): String = "PRT-${randomChars(4)}-${randomChars(4)}"

    private fun hashPanelPassword(rawPassword: String): String {
        val normalized = rawPassword.trim()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("vozsegura:panel_password:v1:$normalized".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    suspend fun lookupSchoolByStudentCode(rawCode: String): Result<LinkedSchool> {
        val normalized = rawCode.trim().uppercase()
        val path = "schoolCodes/$normalized"
        return try {
            val uid = requireUserId()
            require(normalized.length in 4..32 && normalized.matches(Regex("^[A-Z0-9\\-]+$"))) {
                "Informe um código válido (ex.: ESC-8492)."
            }
            val snap = db.collection("schoolCodes").document(normalized).get().await()
            if (!snap.exists()) {
                return Result.failure(
                    IllegalArgumentException("Código não encontrado. Verifique com a coordenação da sua escola.")
                )
            }
            val schoolId = snap.getString("schoolId").orEmpty()
            val schoolName = snap.getString("schoolName").orEmpty()
            if (schoolId.isBlank() || schoolName.isBlank()) {
                return Result.failure(IllegalStateException("Dados da escola incompletos para este código."))
            }
            Result.success(
                LinkedSchool(
                    schoolId = schoolId,
                    schoolName = schoolName,
                    accessCode = normalized,
                    uid = uid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun linkStudentToSchool(uid: String, rawCode: String): Result<LinkedSchool> {
        val lookup = lookupSchoolByStudentCode(rawCode).getOrElse { return Result.failure(it) }
        return saveStudentLinkedSchool(uid, lookup).map { lookup }
    }

    suspend fun saveStudentLinkedSchool(uid: String, school: LinkedSchool): Result<Unit> {
        val path = "users/$uid/linkedSchools/${school.schoolId}"
        return try {
            val authUid = requireUserId()
            require(authUid == uid && school.schoolId.isNotBlank() && school.schoolName.isNotBlank()) {
                "Dados inválidos para vincular escola à conta."
            }
            db.collection("users").document(uid)
                .collection("linkedSchools").document(school.schoolId)
                .set(
                    mapOf(
                        "uid" to uid,
                        "schoolId" to school.schoolId,
                        "schoolName" to school.schoolName,
                        "accessCode" to school.accessCode.trim().uppercase(),
                        "linkedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeStudentLinkedSchools(uid: String): Flow<List<LinkedSchool>> {
        val path = "users/$uid/linkedSchools"
        return db.collection("users").document(uid)
            .collection("linkedSchools")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    LinkedSchool::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.linkedAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val fsError = error.unwrapFirestoreException()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun unlinkStudentSchool(uid: String, schoolId: String): Result<Unit> {
        val path = "users/$uid/linkedSchools/$schoolId"
        return try {
            val authUid = requireUserId()
            require(authUid == uid && schoolId.isNotBlank()) { "Identificador inválido." }
            db.collection("users").document(uid)
                .collection("linkedSchools").document(schoolId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        schoolId: String,
        schoolName: String,
        category: ReportCategory,
        severity: ReportSeverity,
        location: ReportLocation,
        incidentPeriod: String,
        description: String
    ): Result<BullyingReport> {
        val cleanPeriod = incidentPeriod.trim()
        val cleanDescription = description.trim()
        var docPath = "schools/$schoolId/reports"
        return try {
            val uid = requireUserId()
            require(schoolId.isNotBlank() && schoolName.length in 2..120) {
                "Vincule uma escola válida antes de enviar."
            }
            require(cleanPeriod.length in 2..60) {
                "Informe quando aconteceu (entre 2 e 60 caracteres)."
            }
            require(cleanDescription.length in 20..2000) {
                "Descreva o ocorrido com pelo menos 20 caracteres (máx. 2000)."
            }

            val reportRef = db.collection("schools").document(schoolId)
                .collection("reports").document()
            val reportId = reportRef.id
            docPath = reportRef.path
            val protocolCode = generateProtocolCode()

            val reportPayload = mapOf(
                "protocolCode" to protocolCode,
                "schoolId" to schoolId,
                "schoolName" to schoolName,
                "reporterUid" to uid,
                "category" to category.raw,
                "severity" to severity.raw,
                "location" to location.raw,
                "incidentPeriod" to cleanPeriod,
                "description" to cleanDescription,
                "status" to ReportStatus.RECEBIDA.raw,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val userRef = db.collection("users").document(uid)
                .collection("myReports").document(reportId)
            val userRefPayload = mapOf(
                "uid" to uid,
                "schoolId" to schoolId,
                "reportId" to reportId,
                "protocolCode" to protocolCode,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(reportRef, reportPayload)
            batch.set(userRef, userRefPayload)
            batch.commit().await()

            Result.success(
                BullyingReport(
                    id = reportId,
                    protocolCode = protocolCode,
                    schoolId = schoolId,
                    schoolName = schoolName,
                    reporterUid = uid,
                    category = category.raw,
                    severity = severity.raw,
                    location = location.raw,
                    incidentPeriod = cleanPeriod,
                    description = cleanDescription,
                    status = ReportStatus.RECEBIDA.raw
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeStudentReports(uid: String): Flow<List<BullyingReport>> = flow {
        require(uid.isNotBlank()) { "UID inválido para consulta de protocolos." }
        val groupQuery = db.collectionGroup("reports")
            .whereEqualTo("reporterUid", uid)
            .orderBy("updatedAt", Query.Direction.DESCENDING)

        var needsFallback = false
        try {
            emitAll(
                groupQuery.snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            BullyingReport::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    }
                    .catch { error ->
                        val fsError = error.unwrapFirestoreException()
                        if (fsError == null && error is CancellationException) throw error
                        if (fsError?.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION) {
                            throw FallbackToUserIndexException()
                        }
                        if (auth.currentUser?.uid == uid) {
                            handleFirestoreError(fsError ?: error, OperationType.LIST, "collectionGroup/reports")
                        }
                        throw error
                    }
            )
        } catch (_: FallbackToUserIndexException) {
            needsFallback = true
        }

        if (needsFallback) {
            emitAll(observeStudentReportsViaUserIndex(uid))
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeStudentReportsViaUserIndex(uid: String): Flow<List<BullyingReport>> {
        val indexPath = "users/$uid/myReports"
        return db.collection("users").document(uid)
            .collection("myReports")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    UserReportRef::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .flatMapLatest { refs ->
                if (refs.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    val reportFlows = refs.map { ref ->
                        db.collection("schools").document(ref.schoolId)
                            .collection("reports").document(ref.reportId)
                            .snapshots()
                            .map { doc ->
                                if (doc.exists()) {
                                    doc.toObject(
                                        BullyingReport::class.java,
                                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                    )
                                } else null
                            }
                            .catch { emit(null) }
                    }
                    combine(reportFlows) { reports ->
                        reports.filterNotNull()
                            .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    }
                }
            }
            .catch { error ->
                val fsError = error.unwrapFirestoreException()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, indexPath)
                }
                throw error
            }
    }

    fun observeAdminSchools(uid: String): Flow<List<AdminSchoolMembership>> {
        val path = "users/$uid/adminSchools"
        return db.collection("users").document(uid)
            .collection("adminSchools")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    AdminSchoolMembership::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.joinedAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val fsError = error.unwrapFirestoreException()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    fun observeSchoolDetail(schoolId: String): Flow<School?> {
        val path = "schools/$schoolId"
        return db.collection("schools").document(schoolId)
            .snapshots()
            .map { doc ->
                if (doc.exists()) {
                    doc.toObject(
                        School::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else null
            }
            .catch { error ->
                val fsError = error.unwrapFirestoreException()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsError ?: error, OperationType.GET, path)
                }
                throw error
            }
    }

    suspend fun createSchool(name: String, city: String, state: String): Result<School> {
        val cleanName = name.trim()
        val cleanCity = city.trim()
        val cleanState = state.trim().uppercase()
        var docPath = "schools"
        return try {
            val uid = requireUserId()
            require(cleanName.length in 2..120) {
                "Nome da escola deve ter entre 2 e 120 caracteres."
            }
            require(cleanCity.length in 2..80) {
                "Cidade deve ter entre 2 e 80 caracteres."
            }
            require(cleanState.length in 2..4) {
                "Informe a UF válida (ex.: SP)."
            }

            val schoolRef = db.collection("schools").document()
            val schoolId = schoolRef.id
            docPath = schoolRef.path
            val accessCode = generateStudentCode()
            val panelCode = generatePanelCode()

            val batch = db.batch()
            batch.set(
                schoolRef,
                mapOf(
                    "name" to cleanName,
                    "city" to cleanCity,
                    "state" to cleanState,
                    "accessCode" to accessCode,
                    "panelCode" to panelCode,
                    "ownerUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                schoolRef.collection("admins").document(uid),
                mapOf(
                    "uid" to uid,
                    "schoolId" to schoolId,
                    "schoolName" to cleanName,
                    "city" to cleanCity,
                    "state" to cleanState,
                    "role" to "owner",
                    "panelCode" to panelCode,
                    "joinedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("users").document(uid).collection("adminSchools").document(schoolId),
                mapOf(
                    "uid" to uid,
                    "schoolId" to schoolId,
                    "schoolName" to cleanName,
                    "city" to cleanCity,
                    "state" to cleanState,
                    "role" to "owner",
                    "joinedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("schoolCodes").document(accessCode),
                mapOf(
                    "schoolId" to schoolId,
                    "schoolName" to cleanName,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("schoolPanelCodes").document(panelCode),
                mapOf(
                    "schoolId" to schoolId,
                    "schoolName" to cleanName,
                    "ownerUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            Result.success(
                School(
                    id = schoolId,
                    name = cleanName,
                    city = cleanCity,
                    state = cleanState,
                    accessCode = accessCode,
                    panelCode = panelCode,
                    ownerUid = uid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinSchoolPanelWithCode(rawPanelCode: String): Result<AdminSchoolMembership> {
        val panelCode = rawPanelCode.trim().uppercase()
        var docPath = "schoolPanelCodes/$panelCode"
        return try {
            val uid = requireUserId()
            require(panelCode.length in 8..32 && panelCode.matches(Regex("^[A-Z0-9\\-]+$"))) {
                "Informe o código completo do painel (ex.: PNL-8K3M-9Q2P)."
            }

            val lookupSnap = db.collection("schoolPanelCodes").document(panelCode).get().await()
            if (!lookupSnap.exists()) {
                return Result.failure(
                    IllegalArgumentException("Código de painel não encontrado. Solicite o código atual à direção.")
                )
            }
            val schoolId = lookupSnap.getString("schoolId").orEmpty()
            val schoolName = lookupSnap.getString("schoolName").orEmpty()
            require(schoolId.isNotBlank() && schoolName.isNotBlank()) {
                "Dados da escola indisponíveis para este código."
            }

            val adminRef = db.collection("schools").document(schoolId).collection("admins").document(uid)
            val bookmarkRef = db.collection("users").document(uid).collection("adminSchools").document(schoolId)
            docPath = adminRef.path

            val existingAdmin = adminRef.get().await()
            if (existingAdmin.exists()) {
                val role = existingAdmin.getString("role") ?: "staff"
                val city = existingAdmin.getString("city") ?: "Brasil"
                val state = existingAdmin.getString("state") ?: "BR"
                val existingBookmark = bookmarkRef.get().await()
                if (!existingBookmark.exists()) {
                    bookmarkRef.set(
                        mapOf(
                            "uid" to uid,
                            "schoolId" to schoolId,
                            "schoolName" to schoolName,
                            "city" to city,
                            "state" to state,
                            "role" to role,
                            "joinedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                return Result.success(
                    AdminSchoolMembership(
                        id = schoolId,
                        uid = uid,
                        schoolId = schoolId,
                        schoolName = schoolName,
                        city = city,
                        state = state,
                        role = role
                    )
                )
            }

            val batch = db.batch()
            batch.set(
                adminRef,
                mapOf(
                    "uid" to uid,
                    "schoolId" to schoolId,
                    "schoolName" to schoolName,
                    "city" to "Equipe",
                    "state" to "BR",
                    "role" to "staff",
                    "panelCode" to panelCode,
                    "joinedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bookmarkRef,
                mapOf(
                    "uid" to uid,
                    "schoolId" to schoolId,
                    "schoolName" to schoolName,
                    "city" to "Equipe",
                    "state" to "BR",
                    "role" to "staff",
                    "joinedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            val schoolSnap = runCatching {
                db.collection("schools").document(schoolId).get().await()
            }.getOrNull()

            Result.success(
                AdminSchoolMembership(
                    id = schoolId,
                    uid = uid,
                    schoolId = schoolId,
                    schoolName = schoolSnap?.getString("name") ?: schoolName,
                    city = schoolSnap?.getString("city") ?: "Equipe",
                    state = schoolSnap?.getString("state") ?: "BR",
                    role = "staff"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinSchoolPanelWithPassword(rawPassword: String): Result<AdminSchoolMembership> {
        val cleanPassword = rawPassword.trim()
        var docPath = "schoolPanelPasswords"
        return try {
            val uid = requireUserId()
            require(cleanPassword.length in 6..64) {
                "Informe uma senha válida (entre 6 e 64 caracteres)."
            }

            val passwordHash = hashPanelPassword(cleanPassword)
            docPath = "schoolPanelPasswords/$passwordHash"

            val lookupSnap = db.collection("schoolPanelPasswords").document(passwordHash).get().await()
            if (!lookupSnap.exists()) {
                return Result.failure(
                    IllegalArgumentException("Senha incorreta ou nenhuma escola cadastrada com esta senha.")
                )
            }

            val schoolId = lookupSnap.getString("schoolId").orEmpty()
            val schoolName = lookupSnap.getString("schoolName").orEmpty()
            require(schoolId.isNotBlank() && schoolName.isNotBlank()) {
                "Dados da escola indisponíveis para esta senha."
            }

            val adminRef = db.collection("schools").document(schoolId).collection("admins").document(uid)
            val bookmarkRef = db.collection("users").document(uid).collection("adminSchools").document(schoolId)
            docPath = adminRef.path

            val existingAdmin = adminRef.get().await()
            if (existingAdmin.exists()) {
                val role = existingAdmin.getString("role") ?: "staff"
                val city = existingAdmin.getString("city") ?: "Equipe"
                val state = existingAdmin.getString("state") ?: "BR"
                val existingBookmark = bookmarkRef.get().await()
                if (!existingBookmark.exists()) {
                    bookmarkRef.set(
                        mapOf(
                            "uid" to uid,
                            "schoolId" to schoolId,
                            "schoolName" to schoolName,
                            "city" to city,
                            "state" to state,
                            "role" to role,
                            "joinedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                return Result.success(
                    AdminSchoolMembership(
                        id = schoolId,
                        uid = uid,
                        schoolId = schoolId,
                        schoolName = schoolName,
                        city = city,
                        state = state,
                        role = role
                    )
                )
            }

            val batch = db.batch()
            batch.set(
                adminRef,
                mapOf(
                    "uid" to uid,
                    "schoolId" to schoolId,
                    "schoolName" to schoolName,
                    "city" to "Equipe",
                    "state" to "BR",
                    "role" to "staff",
                    "panelPasswordHash" to passwordHash,
                    "joinedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bookmarkRef,
                mapOf(
                    "uid" to uid,
                    "schoolId" to schoolId,
                    "schoolName" to schoolName,
                    "city" to "Equipe",
                    "state" to "BR",
                    "role" to "staff",
                    "joinedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            val schoolSnap = runCatching {
                db.collection("schools").document(schoolId).get().await()
            }.getOrNull()

            Result.success(
                AdminSchoolMembership(
                    id = schoolId,
                    uid = uid,
                    schoolId = schoolId,
                    schoolName = schoolSnap?.getString("name") ?: schoolName,
                    city = schoolSnap?.getString("city") ?: "Equipe",
                    state = schoolSnap?.getString("state") ?: "BR",
                    role = "staff"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setOrChangePanelPassword(
        rawPanelCode: String,
        rawNewPassword: String,
        knownSchool: School? = null
    ): Result<School> {
        val panelCode = rawPanelCode.trim().uppercase()
        val cleanPassword = rawNewPassword.trim()
        var docPath = knownSchool?.let { "schools/${it.id}" } ?: "schoolPanelCodes/$panelCode"
        return try {
            requireUserId()
            require(panelCode.length in 8..32 && panelCode.matches(Regex("^[A-Z0-9\\-]+$"))) {
                "Informe o código de acesso completo do painel (ex.: PNL-8K3M-9Q2P)."
            }
            require(cleanPassword.length in 6..64) {
                "A senha deve ter entre 6 e 64 caracteres."
            }

            val targetSchool: School = if (knownSchool != null) {
                require(panelCode == knownSchool.panelCode) {
                    "Código de acesso incorreto. Informe o código PNL atual desta escola."
                }
                knownSchool
            } else {
                val membership = joinSchoolPanelWithCode(panelCode).getOrElse { error ->
                    return Result.failure(error)
                }
                docPath = "schools/${membership.schoolId}"
                val schoolSnap = db.collection("schools").document(membership.schoolId).get().await()
                val loaded = schoolSnap.toObject(
                    School::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return Result.failure(IllegalStateException("Dados da escola não encontrados."))
                require(panelCode == loaded.panelCode) {
                    "Código de acesso incorreto."
                }
                loaded
            }

            val newHash = hashPanelPassword(cleanPassword)
            val oldHash = targetSchool.panelPasswordHash

            if (oldHash == newHash) {
                return Result.failure(
                    IllegalArgumentException("A nova senha deve ser diferente da senha atual.")
                )
            }

            docPath = "schoolPanelPasswords/$newHash"
            val existingLookup = db.collection("schoolPanelPasswords").document(newHash).get().await()
            if (existingLookup.exists()) {
                val ownerSchoolId = existingLookup.getString("schoolId").orEmpty()
                return if (ownerSchoolId == targetSchool.id) {
                    Result.failure(
                        IllegalArgumentException("Esta já é a senha atual desta escola.")
                    )
                } else {
                    Result.failure(
                        IllegalStateException("Esta senha já está cadastrada em outra escola. Escolha outra senha.")
                    )
                }
            }

            docPath = "schools/${targetSchool.id}"
            val batch = db.batch()
            if (!oldHash.isNullOrBlank()) {
                batch.delete(db.collection("schoolPanelPasswords").document(oldHash))
            }
            batch.set(
                db.collection("schoolPanelPasswords").document(newHash),
                mapOf(
                    "schoolId" to targetSchool.id,
                    "schoolName" to targetSchool.name,
                    "ownerUid" to targetSchool.ownerUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("schools").document(targetSchool.id),
                mapOf(
                    "panelPasswordHash" to newHash,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            Result.success(targetSchool.copy(panelPasswordHash = newHash))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            val fsCode = e.unwrapFirestoreException()?.code
            if (fsCode == FirebaseFirestoreException.Code.ALREADY_EXISTS) {
                Result.failure(
                    IllegalStateException("Esta senha já está cadastrada em outra escola. Escolha outra senha.", e)
                )
            } else {
                Result.failure(e)
            }
        }
    }

    suspend fun rotateStudentCode(school: School): Result<String> {
        val docPath = "schools/${school.id}"
        return try {
            val uid = requireUserId()
            require(school.ownerUid == uid) {
                "Somente quem cadastrou a escola pode rotacionar o código."
            }
            val newCode = generateStudentCode()
            val batch = db.batch()
            batch.delete(db.collection("schoolCodes").document(school.accessCode))
            batch.set(
                db.collection("schoolCodes").document(newCode),
                mapOf(
                    "schoolId" to school.id,
                    "schoolName" to school.name,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("schools").document(school.id),
                mapOf(
                    "accessCode" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun rotatePanelCode(school: School): Result<String> {
        val docPath = "schools/${school.id}"
        return try {
            val uid = requireUserId()
            require(school.ownerUid == uid) {
                "Somente quem cadastrou a escola pode rotacionar o código do painel."
            }
            val newPanelCode = generatePanelCode()
            val batch = db.batch()
            batch.delete(db.collection("schoolPanelCodes").document(school.panelCode))
            batch.set(
                db.collection("schoolPanelCodes").document(newPanelCode),
                mapOf(
                    "schoolId" to school.id,
                    "schoolName" to school.name,
                    "ownerUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("schools").document(school.id),
                mapOf(
                    "panelCode" to newPanelCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(newPanelCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeSchoolReports(schoolId: String): Flow<List<BullyingReport>> {
        val path = "schools/$schoolId/reports"
        return db.collection("schools").document(schoolId)
            .collection("reports")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    BullyingReport::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val fsError = error.unwrapFirestoreException()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun updateReportStatus(
        schoolId: String,
        reportId: String,
        newStatus: ReportStatus
    ): Result<Unit> {
        val docPath = "schools/$schoolId/reports/$reportId"
        return try {
            requireUserId()
            require(schoolId.isNotBlank() && reportId.isNotBlank()) { "Identificador inválido." }
            db.collection("schools").document(schoolId)
                .collection("reports").document(reportId)
                .update(
                    mapOf(
                        "status" to newStatus.raw,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeReport(schoolId: String, reportId: String): Flow<BullyingReport?> {
        val path = "schools/$schoolId/reports/$reportId"
        return db.collection("schools").document(schoolId)
            .collection("reports").document(reportId)
            .snapshots()
            .map { doc ->
                if (doc.exists()) {
                    doc.toObject(
                        BullyingReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else null
            }
            .catch { error ->
                val fsError = error.unwrapFirestoreException()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsError ?: error, OperationType.GET, path)
                }
                throw error
            }
    }

    fun observeReportMessages(schoolId: String, reportId: String): Flow<List<ReportMessage>> {
        val path = "schools/$schoolId/reports/$reportId/messages"
        return db.collection("schools").document(schoolId)
            .collection("reports").document(reportId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ReportMessage::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val fsError = error.unwrapFirestoreException()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun sendReportMessage(
        schoolId: String,
        reportId: String,
        reporterUid: String,
        senderRole: MessageSenderRole,
        text: String
    ): Result<Unit> {
        val cleanText = text.trim()
        val reportRef = db.collection("schools").document(schoolId)
            .collection("reports").document(reportId)
        val msgRef = reportRef.collection("messages").document()
        return try {
            requireUserId()
            require(cleanText.length in 1..1000) {
                "A mensagem deve ter entre 1 e 1000 caracteres."
            }
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "senderRole" to senderRole.raw,
                    "text" to cleanText,
                    "reporterUid" to reporterUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                reportRef,
                mapOf(
                    "lastMessageSenderRole" to senderRole.raw,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    private class FallbackToUserIndexException : Exception()
}
