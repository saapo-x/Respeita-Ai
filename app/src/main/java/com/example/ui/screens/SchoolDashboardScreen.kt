package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.BullyingReport
import com.example.model.MessageSenderRole
import com.example.model.ReportSeverity
import com.example.model.ReportStatus
import com.example.model.School
import com.example.model.UiState
import com.example.ui.components.CopyableCodeBox
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PanelPasswordDialog
import com.example.ui.components.SeverityBadge
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatCompactTimestampPt
import com.example.ui.theme.AlataFontFamily
import com.example.viewmodel.SchoolViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SchoolDashboardScreen(
    schoolId: String,
    viewModel: SchoolViewModel,
    onBack: () -> Unit,
    onOpenReportChat: (schoolId: String, reportId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(schoolId) {
        viewModel.selectSchool(schoolId)
    }

    BackHandler(onBack = onBack)

    val schoolState by viewModel.selectedSchoolState.collectAsStateWithLifecycle()
    val reportsState by viewModel.schoolReportsState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showCodesDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var rotateTarget by remember { mutableStateOf<RotateTarget?>(null) }

    val loadedSchool = (schoolState as? UiState.Success)?.data
    val context = LocalContext.current

    if (showCodesDialog && loadedSchool != null) {
        SchoolCodesDialog(
            school = loadedSchool,
            isOwner = loadedSchool.ownerUid == viewModel.currentUserId,
            isBusy = uiState.isBusy,
            feedbackMessage = uiState.feedbackMessage,
            onShareStudentCode = {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Canal Anônimo Respeita aí! (${loadedSchool.name})\nUse o código de acesso para enviar relatos com sigilo: ${loadedSchool.accessCode}"
                    )
                }
                context.startActivity(Intent.createChooser(shareIntent, "Compartilhar código dos alunos"))
            },
            onSharePanelCode = {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Código do Painel Escolar (${loadedSchool.name}): ${loadedSchool.panelCode}"
                    )
                }
                context.startActivity(Intent.createChooser(shareIntent, "Compartilhar código do painel"))
            },
            onRequestRotateStudent = { rotateTarget = RotateTarget.STUDENT },
            onRequestRotatePanel = { rotateTarget = RotateTarget.PANEL },
            onRequestManagePassword = {
                viewModel.clearPasswordDialogError()
                showPasswordDialog = true
            },
            onDismiss = {
                viewModel.clearFeedback()
                showCodesDialog = false
            }
        )
    }

    if (showPasswordDialog && loadedSchool != null) {
        PanelPasswordDialog(
            school = loadedSchool,
            isBusy = uiState.isBusy,
            errorMessage = uiState.passwordDialogError,
            onClearError = viewModel::clearPasswordDialogError,
            onSave = { code, newPw, confirmPw ->
                viewModel.savePanelPassword(
                    rawPanelCode = code,
                    newPassword = newPw,
                    confirmPassword = confirmPw,
                    knownSchool = loadedSchool
                ) { _, _ ->
                    showPasswordDialog = false
                }
            },
            onDismiss = {
                viewModel.clearPasswordDialogError()
                showPasswordDialog = false
            }
        )
    }

    if (rotateTarget != null && loadedSchool != null) {
        val isStudent = rotateTarget == RotateTarget.STUDENT
        AlertDialog(
            onDismissRequest = { rotateTarget = null },
            title = {
                Text(
                    if (isStudent) "Gerar novo código dos alunos?" else "Gerar novo código do painel?"
                )
            },
            text = {
                Text(
                    if (isStudent) {
                        "O código atual (${loadedSchool.accessCode}) será desativado imediatamente. Denúncias já enviadas permanecem preservadas."
                    } else {
                        "O código atual do painel (${loadedSchool.panelCode}) deixará de funcionar para novos membros da equipe."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isStudent) {
                            viewModel.rotateStudentCode(loadedSchool)
                        } else {
                            viewModel.rotatePanelCode(loadedSchool)
                        }
                        rotateTarget = null
                    },
                    modifier = Modifier.testTag("confirm_rotate_code_button")
                ) {
                    Text("Gerar novo")
                }
            },
            dismissButton = {
                TextButton(onClick = { rotateTarget = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("dashboard_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = loadedSchool?.name ?: "Painel Escolar",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (loadedSchool != null) {
                            Text(
                                text = "${loadedSchool.city} · ${loadedSchool.state}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (loadedSchool != null) {
                        TextButton(
                            onClick = { showCodesDialog = true },
                            modifier = Modifier.testTag("school_codes_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.QrCode2,
                                contentDescription = "Códigos da escola",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Códigos")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
                if (uiState.errorMessage != null) {
                    Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                        ErrorBanner(message = uiState.errorMessage!!)
                    }
                }

                when (val rState = reportsState) {
                    is UiState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> {
                        Box(modifier = Modifier.padding(20.dp)) {
                            ErrorBanner(message = rState.message)
                        }
                    }
                    is UiState.Success -> {
                        val allReports = rState.data
                        val newCount = allReports.count { it.statusEnum == ReportStatus.RECEBIDA }
                        val analysisCount = allReports.count { it.statusEnum == ReportStatus.EM_ANALISE }
                        val urgentCount = allReports.count {
                            it.severityEnum == ReportSeverity.URGENTE && it.statusEnum != ReportStatus.RESOLVIDA
                        }
                        val resolvedCount = allReports.count { it.statusEnum == ReportStatus.RESOLVIDA }

                        val filteredReports = remember(allReports, uiState.statusFilter, uiState.severityFilter) {
                            allReports.filter { report ->
                                val matchesStatus = uiState.statusFilter == null || report.statusEnum == uiState.statusFilter
                                val matchesSeverity = uiState.severityFilter == null || report.severityEnum == uiState.severityFilter
                                matchesStatus && matchesSeverity
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (loadedSchool != null) {
                                item(key = "invite_banner") {
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { showCodesDialog = true }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(
                                                    text = "Código para os estudantes",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = loadedSchool.accessCode,
                                                    fontFamily = AlataFontFamily,
                                                    style = MaterialTheme.typography.titleLarge,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Text(
                                                text = "Gerenciar códigos",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }

                            item(key = "summary_counters") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SummaryCounterTile("Novas", newCount, Modifier.weight(1f))
                                    SummaryCounterTile("Em análise", analysisCount, Modifier.weight(1f))
                                    SummaryCounterTile("Urgentes", urgentCount, Modifier.weight(1f))
                                    SummaryCounterTile("Resolvidas", resolvedCount, Modifier.weight(1f))
                                }
                            }

                            item(key = "filters") {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        FilterChip(
                                            selected = uiState.statusFilter == null && uiState.severityFilter == null,
                                            onClick = {
                                                viewModel.updateStatusFilter(null)
                                                viewModel.updateSeverityFilter(null)
                                            },
                                            label = { Text("Todas (${allReports.size})") }
                                        )
                                        ReportStatus.entries.forEach { status ->
                                            FilterChip(
                                                selected = uiState.statusFilter == status,
                                                onClick = {
                                                    viewModel.updateStatusFilter(
                                                        if (uiState.statusFilter == status) null else status
                                                    )
                                                },
                                                label = { Text(status.labelPt) }
                                            )
                                        }
                                        FilterChip(
                                            selected = uiState.severityFilter == ReportSeverity.URGENTE,
                                            onClick = {
                                                viewModel.updateSeverityFilter(
                                                    if (uiState.severityFilter == ReportSeverity.URGENTE) null else ReportSeverity.URGENTE
                                                )
                                            },
                                            label = { Text("Somente Urgentes") }
                                        )
                                    }
                                }
                            }

                            if (filteredReports.isEmpty()) {
                                item(key = "empty") {
                                    EmptyStateCard(
                                        title = stringResource(R.string.empty_school_reports_title),
                                        body = stringResource(R.string.empty_school_reports_body)
                                    )
                                }
                            } else {
                                items(filteredReports, key = { it.id }) { report ->
                                    SchoolReportCard(
                                        report = report,
                                        onClick = { onOpenReportChat(report.schoolId, report.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class RotateTarget { STUDENT, PANEL }

@Composable
private fun SummaryCounterTile(
    label: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                fontFamily = AlataFontFamily,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SchoolReportCard(
    report: BullyingReport,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("school_report_card_${report.id}")
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = report.protocolCode,
                    fontFamily = AlataFontFamily,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                StatusBadge(status = report.statusEnum)
            }

            Text(
                text = "${report.categoryEnum.labelPt} · ${report.locationEnum.labelPt} · ${report.incidentPeriod}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = report.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SeverityBadge(
                    severity = report.severityEnum,
                    compact = true,
                    modifier = Modifier.defaultMinSize(minWidth = 76.dp, minHeight = 28.dp)
                )

                if (report.lastSenderEnum == MessageSenderRole.ALUNO) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.defaultMinSize(minWidth = 96.dp, minHeight = 28.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Nova Mensagem",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.defaultMinSize(minWidth = 104.dp, minHeight = 28.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Chat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = formatCompactTimestampPt(report.updatedAt ?: report.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SchoolCodesDialog(
    school: School,
    isOwner: Boolean,
    isBusy: Boolean,
    feedbackMessage: String?,
    onShareStudentCode: () -> Unit,
    onSharePanelCode: () -> Unit,
    onRequestRotateStudent: () -> Unit,
    onRequestRotatePanel: () -> Unit,
    onRequestManagePassword: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Códigos da Instituição") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (feedbackMessage != null) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = feedbackMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                CopyableCodeBox(
                    label = "Código de acesso dos alunos",
                    code = school.accessCode,
                    testTag = "copy_student_code_button"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CodeActionButton(
                        label = "Compartilhar",
                        icon = Icons.Outlined.Share,
                        onClick = onShareStudentCode,
                        modifier = Modifier.weight(1f)
                    )
                    if (isOwner) {
                        CodeActionButton(
                            label = "Gerar",
                            icon = Icons.Outlined.Refresh,
                            enabled = !isBusy,
                            onClick = onRequestRotateStudent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("rotate_student_code_button")
                        )
                    }
                }

                HorizontalDivider()

                CopyableCodeBox(
                    label = "Código exclusivo do painel (Equipe)",
                    code = school.panelCode,
                    testTag = "copy_panel_code_button"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CodeActionButton(
                        label = "Compartilhar",
                        icon = Icons.Outlined.Share,
                        onClick = onSharePanelCode,
                        modifier = Modifier.weight(1f)
                    )
                    if (isOwner) {
                        CodeActionButton(
                            label = "Gerar",
                            icon = Icons.Outlined.Refresh,
                            enabled = !isBusy,
                            onClick = onRequestRotatePanel,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("rotate_panel_code_button")
                        )
                    }
                }

                HorizontalDivider()

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Senha de acesso ao painel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (school.hasPanelPassword) {
                            "Senha ativa. O painel também pode ser acessado usando a senha cadastrada."
                        } else {
                            "Nenhuma senha cadastrada. Cadastre uma senha exclusiva usando o código PNL."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CodeActionButton(
                        label = if (school.hasPanelPassword) "Alterar senha" else "Cadastrar senha",
                        icon = Icons.Outlined.Lock,
                        enabled = !isBusy,
                        onClick = onRequestManagePassword,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_panel_password_dialog_button")
                    )
                }

                if (!isOwner) {
                    Text(
                        text = "Somente quem cadastrou a escola pode gerar novos códigos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}

@Composable
private fun CodeActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        modifier = modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
