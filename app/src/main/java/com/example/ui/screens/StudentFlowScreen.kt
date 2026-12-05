package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.BullyingReport
import com.example.model.LinkedSchool
import com.example.model.MessageSenderRole
import com.example.model.ReportCategory
import com.example.model.ReportLocation
import com.example.model.ReportSeverity
import com.example.model.ReportStatus
import com.example.model.UiState
import com.example.ui.components.CopyableCodeBox
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.SeverityBadge
import com.example.ui.components.StatusBadge
import com.example.ui.components.VozCard
import com.example.ui.components.formatTimestampPt
import com.example.ui.theme.AlataFontFamily
import com.example.viewmodel.StudentFormState
import com.example.viewmodel.StudentViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentFlowScreen(
    viewModel: StudentViewModel,
    onBackToRoleHub: () -> Unit,
    onOpenReportChat: (schoolId: String, reportId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val linkedSchool by viewModel.linkedSchool.collectAsStateWithLifecycle()
    val savedSchools by viewModel.savedSchools.collectAsStateWithLifecycle()
    val isSwitchingSchool by viewModel.isSwitchingSchool.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val reportsState by viewModel.reportsState.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showChangeSchoolDialog by remember { mutableStateOf(false) }

    BackHandler {
        if (selectedTab == 0 && isSwitchingSchool && savedSchools.isNotEmpty()) {
            viewModel.cancelSwitchSchool()
        } else {
            onBackToRoleHub()
        }
    }

    if (showChangeSchoolDialog) {
        AlertDialog(
            onDismissRequest = { showChangeSchoolDialog = false },
            title = { Text(text = stringResource(R.string.change_school_confirm_title)) },
            text = { Text(text = stringResource(R.string.change_school_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showChangeSchoolDialog = false
                        viewModel.requestSwitchSchool()
                    },
                    modifier = Modifier.testTag("confirm_change_school_button")
                ) {
                    Text(text = stringResource(R.string.change_school))
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangeSchoolDialog = false }) {
                    Text(text = "Cancelar")
                }
            }
        )
    }

    formState.submittedReceipt?.let { receipt ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissReceipt() },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = { Text(text = stringResource(R.string.protocol_receipt_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.protocol_receipt_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CopyableCodeBox(
                        label = "Seu protocolo anônimo",
                        code = receipt.protocolCode,
                        testTag = "copy_receipt_protocol_button"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissReceipt()
                        selectedTab = 1
                        onOpenReportChat(receipt.schoolId, receipt.id)
                    },
                    modifier = Modifier.testTag("receipt_open_protocol_button")
                ) {
                    Text("Acompanhar protocolo")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissReceipt() },
                    modifier = Modifier.testTag("receipt_close_button")
                ) {
                    Text("Fechar")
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
                        onClick = onBackToRoleHub,
                        modifier = Modifier.testTag("student_back_hub_button")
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
                            text = "Espaço do Aluno",
                            style = MaterialTheme.typography.titleLarge
                        )
                        if (linkedSchool != null) {
                            Text(
                                text = linkedSchool!!.schoolName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                windowInsets = WindowInsets.navigationBars
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.AddComment,
                            contentDescription = null
                        )
                    },
                    label = { Text(text = stringResource(R.string.tab_new_report)) },
                    modifier = Modifier.testTag("student_tab_new_report")
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null
                        )
                    },
                    label = { Text(text = stringResource(R.string.tab_my_protocols)) },
                    modifier = Modifier.testTag("student_tab_protocols")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (selectedTab == 0) {
                if (linkedSchool == null) {
                    LinkSchoolStep(
                        formState = formState,
                        savedSchools = savedSchools,
                        canCancelSwitch = isSwitchingSchool && savedSchools.isNotEmpty(),
                        onCodeChange = viewModel::updateCodeInput,
                        onSubmitCode = viewModel::validateAndLinkSchool,
                        onSelectSavedSchool = viewModel::selectSavedSchool,
                        onRemoveSavedSchool = viewModel::removeSavedSchool,
                        onCancelSwitch = viewModel::cancelSwitchSchool
                    )
                } else {
                    NewReportForm(
                        linkedSchool = linkedSchool!!,
                        formState = formState,
                        onRequestChangeSchool = { showChangeSchoolDialog = true },
                        onCategorySelect = viewModel::updateCategory,
                        onSeveritySelect = viewModel::updateSeverity,
                        onLocationSelect = viewModel::updateLocation,
                        onPeriodChange = viewModel::updateIncidentPeriod,
                        onDescriptionChange = viewModel::updateDescription,
                        onSubmit = viewModel::submitReport
                    )
                }
            } else {
                MyProtocolsTab(
                    reportsState = reportsState,
                    searchQuery = formState.searchProtocol,
                    statusFilter = formState.statusFilter,
                    onSearchChange = viewModel::updateProtocolSearch,
                    onStatusFilterChange = viewModel::updateStatusFilter,
                    onOpenReport = onOpenReportChat
                )
            }
        }
    }
}

@Composable
private fun LinkSchoolStep(
    formState: StudentFormState,
    savedSchools: List<LinkedSchool>,
    canCancelSwitch: Boolean,
    onCodeChange: (String) -> Unit,
    onSubmitCode: () -> Unit,
    onSelectSavedSchool: (LinkedSchool) -> Unit,
    onRemoveSavedSchool: (String) -> Unit,
    onCancelSwitch: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (savedSchools.isNotEmpty()) {
            VozCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Escolas salvas na conta Google",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Toque em uma escola para continuar sem precisar digitar o código novamente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    savedSchools.forEach { school ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onSelectSavedSchool(school) }
                                .testTag("saved_student_school_${school.schoolId}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = school.schoolName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Código ${school.accessCode}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveSavedSchool(school.schoolId) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("remove_saved_school_${school.schoolId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Remover vínculo de ${school.schoolName}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                if (canCancelSwitch) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = onCancelSwitch,
                        modifier = Modifier
                            .align(Alignment.End)
                            .testTag("cancel_switch_school_button")
                    ) {
                        Text("Voltar para escola atual")
                    }
                }
            }
        }

        VozCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.School,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = if (savedSchools.isEmpty()) {
                        stringResource(R.string.student_link_title)
                    } else {
                        "Vincular outra escola"
                    },
                    style = MaterialTheme.typography.headlineSmall
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.student_link_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = formState.codeInput,
                onValueChange = onCodeChange,
                label = { Text(stringResource(R.string.student_code_label)) },
                placeholder = { Text(stringResource(R.string.student_code_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onSubmitCode() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_code_input")
            )
            if (formState.linkError != null) {
                Spacer(modifier = Modifier.height(10.dp))
                ErrorBanner(message = formState.linkError)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onSubmitCode,
                enabled = !formState.isLinkingSchool,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("link_school_button")
            ) {
                if (formState.isLinkingSchool) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(text = stringResource(R.string.validate_code))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewReportForm(
    linkedSchool: LinkedSchool,
    formState: StudentFormState,
    onRequestChangeSchool: () -> Unit,
    onCategorySelect: (ReportCategory) -> Unit,
    onSeveritySelect: (ReportSeverity) -> Unit,
    onLocationSelect: (ReportLocation) -> Unit,
    onPeriodChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val showUrgentSupport =
        formState.severity == ReportSeverity.URGENTE || formState.category == ReportCategory.AMEACA

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = linkedSchool.schoolName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Salva na conta Google · Código ${linkedSchool.accessCode}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OutlinedButton(
                    onClick = onRequestChangeSchool,
                    modifier = Modifier.testTag("change_school_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = stringResource(R.string.change_school))
                }
            }
        }

        AnimatedVisibility(visible = showUrgentSupport) {
            VozCard(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.urgent_helpline_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = stringResource(R.string.urgent_helpline_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        VozCard {
            Text(
                text = "O que aconteceu?",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ReportCategory.entries.forEach { category ->
                    FilterChip(
                        selected = formState.category == category,
                        onClick = { onCategorySelect(category) },
                        label = { Text(category.labelPt) },
                        modifier = Modifier.testTag("category_chip_${category.raw}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Nível de urgência",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ReportSeverity.entries.forEach { severity ->
                    FilterChip(
                        selected = formState.severity == severity,
                        onClick = { onSeveritySelect(severity) },
                        label = { Text(severity.labelPt) },
                        modifier = Modifier.testTag("severity_chip_${severity.raw}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Onde ocorreu?",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ReportLocation.entries.forEach { location ->
                    FilterChip(
                        selected = formState.location == location,
                        onClick = { onLocationSelect(location) },
                        label = { Text(location.labelPt) },
                        modifier = Modifier.testTag("location_chip_${location.raw}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = formState.incidentPeriod,
                onValueChange = onPeriodChange,
                label = { Text("Quando aconteceu?") },
                placeholder = { Text("Ex.: Hoje, no intervalo da manhã") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("incident_period_input")
            )

            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = formState.description,
                onValueChange = onDescriptionChange,
                label = { Text("Descreva a situação") },
                placeholder = { Text("Conte o que aconteceu, com frequência e quem precisa de apoio...") },
                minLines = 4,
                maxLines = 8,
                supportingText = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Mínimo 20 caracteres",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "${formState.description.length}/2000",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("report_description_input")
            )

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.anonymity_reminder),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (formState.submitError != null) {
                Spacer(modifier = Modifier.height(12.dp))
                ErrorBanner(message = formState.submitError)
            }

            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onSubmit,
                enabled = !formState.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_report_button")
            ) {
                if (formState.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(text = stringResource(R.string.submit_report))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MyProtocolsTab(
    reportsState: UiState<List<BullyingReport>>,
    searchQuery: String,
    statusFilter: ReportStatus?,
    onSearchChange: (String) -> Unit,
    onStatusFilterChange: (ReportStatus?) -> Unit,
    onOpenReport: (schoolId: String, reportId: String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Buscar por protocolo (ex.: PRT-)") },
                leadingIcon = {
                    Icon(imageVector = Icons.Outlined.Search, contentDescription = null)
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("protocol_search_input")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { onStatusFilterChange(null) },
                    label = { Text("Todos") }
                )
                ReportStatus.entries.forEach { status ->
                    FilterChip(
                        selected = statusFilter == status,
                        onClick = {
                            onStatusFilterChange(if (statusFilter == status) null else status)
                        },
                        label = { Text(status.labelPt) }
                    )
                }
            }
        }

        when (reportsState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.padding(20.dp)) {
                    ErrorBanner(message = reportsState.message)
                }
            }
            is UiState.Success -> {
                val filtered = remember(reportsState.data, searchQuery, statusFilter) {
                    val q = searchQuery.trim().uppercase()
                    reportsState.data.filter { report ->
                        val matchesQuery = q.isEmpty() ||
                            report.protocolCode.uppercase().contains(q) ||
                            report.schoolName.uppercase().contains(q)
                        val matchesStatus = statusFilter == null || report.statusEnum == statusFilter
                        matchesQuery && matchesStatus
                    }
                }

                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.padding(20.dp)) {
                        EmptyStateCard(
                            title = stringResource(R.string.empty_protocols_title),
                            body = stringResource(R.string.empty_protocols_body),
                            icon = Icons.Outlined.ConfirmationNumber
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { report ->
                            StudentProtocolCard(
                                report = report,
                                onClick = { onOpenReport(report.schoolId, report.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentProtocolCard(
    report: BullyingReport,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_report_card_${report.id}")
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
                text = report.schoolName,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "${report.categoryEnum.labelPt} · ${report.locationEnum.labelPt}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = report.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SeverityBadge(severity = report.severityEnum)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (report.lastSenderEnum == MessageSenderRole.ESCOLA) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Resposta da escola",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Chat,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = formatTimestampPt(report.updatedAt ?: report.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
