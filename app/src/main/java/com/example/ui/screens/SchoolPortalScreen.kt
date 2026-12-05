package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.AdminSchoolMembership
import com.example.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PanelPasswordDialog
import com.example.ui.components.VozCard
import com.example.viewmodel.SchoolViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SchoolPortalScreen(
    viewModel: SchoolViewModel,
    onBackToRoleHub: () -> Unit,
    onOpenSchoolDashboard: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val adminSchoolsState by viewModel.adminSchoolsState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showCreateSchoolOptions by rememberSaveable { mutableStateOf(false) }
    var showAccessOptions by rememberSaveable { mutableStateOf(true) }
    var hasInitializedAccessCollapse by rememberSaveable { mutableStateOf(false) }
    var usePasswordLogin by rememberSaveable { mutableStateOf(false) }
    var showPasswordSetupDialog by rememberSaveable { mutableStateOf(false) }
    var showLoginPassword by remember { mutableStateOf(false) }
    val cityUfBringIntoView = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(adminSchoolsState) {
        val state = adminSchoolsState
        if (state is UiState.Success && state.data.isNotEmpty() && !hasInitializedAccessCollapse) {
            hasInitializedAccessCollapse = true
            showAccessOptions = false
        }
    }

    BackHandler(onBack = onBackToRoleHub)

    if (showPasswordSetupDialog) {
        PanelPasswordDialog(
            school = null,
            isBusy = uiState.isBusy,
            errorMessage = uiState.passwordDialogError,
            onClearError = viewModel::clearPasswordDialogError,
            onSave = { code, newPw, confirmPw ->
                viewModel.savePanelPassword(
                    rawPanelCode = code,
                    newPassword = newPw,
                    confirmPassword = confirmPw,
                    knownSchool = null
                ) { updatedSchool, _ ->
                    showPasswordSetupDialog = false
                    onOpenSchoolDashboard(updatedSchool.id)
                }
            },
            onDismiss = {
                viewModel.clearPasswordDialogError()
                showPasswordSetupDialog = false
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
                        modifier = Modifier.testTag("school_portal_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                title = {
                    Text(
                        text = "Painel da Escola",
                        style = MaterialTheme.typography.titleLarge
                    )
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
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                if (uiState.errorMessage != null) {
                    ErrorBanner(message = uiState.errorMessage!!)
                }

                // 1. Minhas Escolas
                val hasLinkedSchools = (adminSchoolsState as? UiState.Success)?.data?.isNotEmpty() == true
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Minhas Escolas",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (hasLinkedSchools) {
                        Text(
                            text = "Vinculadas à sua conta Google · toque para abrir sem digitar código ou senha",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                when (val state = adminSchoolsState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> {
                        ErrorBanner(message = state.message)
                    }
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            EmptyStateCard(
                                title = "Nenhuma escola vinculada",
                                body = "Entre com o código do painel recebido da direção ou cadastre uma nova instituição abaixo.",
                                icon = Icons.Outlined.School
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                state.data.forEach { membership ->
                                    AdminSchoolCard(
                                        membership = membership,
                                        onClick = {
                                            viewModel.selectSchool(membership.schoolId)
                                            onOpenSchoolDashboard(membership.schoolId)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Acessar painel com código único ou senha (ocultável quando já há escolas vinculadas)
                VozCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { showAccessOptions = !showAccessOptions },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (usePasswordLogin) Icons.Outlined.Lock else Icons.Outlined.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (hasLinkedSchools) {
                                    "Acessar outra escola"
                                } else {
                                    "Acessar painel da escola"
                                },
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        TextButton(
                            onClick = { showAccessOptions = !showAccessOptions },
                            modifier = Modifier.testTag("toggle_access_panel_button")
                        ) {
                            Text(if (showAccessOptions) "Ocultar" else "Mostrar")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = if (showAccessOptions) {
                                    Icons.Outlined.ExpandLess
                                } else {
                                    Icons.Outlined.ExpandMore
                                },
                                contentDescription = if (showAccessOptions) {
                                    "Ocultar opções de acesso"
                                } else {
                                    "Mostrar opções de acesso"
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = showAccessOptions) {
                        Column {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Faz parte da coordenação ou psicologia? Entre com o Código do Painel (PNL-...) ou com a senha cadastrada pela instituição.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SegmentedButton(
                                    selected = !usePasswordLogin,
                                    onClick = { usePasswordLogin = false },
                                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                    modifier = Modifier.testTag("access_mode_code_tab")
                                ) {
                                    Text("Código (PNL)", maxLines = 1)
                                }
                                SegmentedButton(
                                    selected = usePasswordLogin,
                                    onClick = { usePasswordLogin = true },
                                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                    modifier = Modifier.testTag("access_mode_password_tab")
                                ) {
                                    Text("Senha", maxLines = 1)
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            if (!usePasswordLogin) {
                                OutlinedTextField(
                                    value = uiState.panelCodeInput,
                                    onValueChange = viewModel::updatePanelCodeInput,
                                    label = { Text("Código do painel") },
                                    placeholder = { Text("PNL-XXXX-XXXX") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Characters,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            viewModel.joinWithPanelCode(onJoined = onOpenSchoolDashboard)
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("panel_code_input")
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = { viewModel.joinWithPanelCode(onJoined = onOpenSchoolDashboard) },
                                    enabled = !uiState.isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("join_panel_button")
                                ) {
                                    Text("Entrar com código")
                                }
                            } else {
                                OutlinedTextField(
                                    value = uiState.panelPasswordInput,
                                    onValueChange = viewModel::updatePanelPasswordInput,
                                    label = { Text("Senha do painel") },
                                    placeholder = { Text("Digite a senha da escola") },
                                    singleLine = true,
                                    visualTransformation = if (showLoginPassword) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            viewModel.joinWithPanelPassword(onJoined = onOpenSchoolDashboard)
                                        }
                                    ),
                                    trailingIcon = {
                                        IconButton(onClick = { showLoginPassword = !showLoginPassword }) {
                                            Icon(
                                                imageVector = if (showLoginPassword) {
                                                    Icons.Outlined.VisibilityOff
                                                } else {
                                                    Icons.Outlined.Visibility
                                                },
                                                contentDescription = if (showLoginPassword) "Ocultar senha" else "Mostrar senha"
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("panel_password_input")
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = { viewModel.joinWithPanelPassword(onJoined = onOpenSchoolDashboard) },
                                    enabled = !uiState.isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("join_panel_with_password_button")
                                ) {
                                    Text("Entrar com senha")
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            TextButton(
                                onClick = {
                                    viewModel.clearPasswordDialogError()
                                    showPasswordSetupDialog = true
                                },
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("portal_manage_password_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cadastrar ou alterar senha com código PNL")
                            }
                        }
                    }
                }

                // 3. Cadastrar nova escola (com opção de ocultar/mostrar)
                VozCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { showCreateSchoolOptions = !showCreateSchoolOptions },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddBusiness,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Cadastrar nova escola",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        TextButton(
                            onClick = { showCreateSchoolOptions = !showCreateSchoolOptions },
                            modifier = Modifier.testTag("toggle_create_school_button")
                        ) {
                            Text(if (showCreateSchoolOptions) "Ocultar" else "Mostrar")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = if (showCreateSchoolOptions) {
                                    Icons.Outlined.ExpandLess
                                } else {
                                    Icons.Outlined.ExpandMore
                                },
                                contentDescription = if (showCreateSchoolOptions) {
                                    "Ocultar opções de cadastro"
                                } else {
                                    "Mostrar opções de cadastro"
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = showCreateSchoolOptions) {
                        Column {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Ao cadastrar, o app gera automaticamente o código de convite dos alunos e o código exclusivo da equipe.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = uiState.newSchoolName,
                                onValueChange = viewModel::updateNewSchoolName,
                                label = { Text("Nome da instituição") },
                                placeholder = { Text("Ex.: Escola Estadual Horizonte") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("new_school_name_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(cityUfBringIntoView),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = uiState.newSchoolCity,
                                    onValueChange = viewModel::updateNewSchoolCity,
                                    label = { Text("Cidade") },
                                    placeholder = { Text("Ex.: Campinas") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    modifier = Modifier
                                        .weight(1f)
                                        .onFocusChanged { focusState ->
                                            if (focusState.isFocused) {
                                                coroutineScope.launch {
                                                    delay(220)
                                                    cityUfBringIntoView.bringIntoView()
                                                }
                                            }
                                        }
                                        .testTag("new_school_city_input")
                                )
                                OutlinedTextField(
                                    value = uiState.newSchoolState,
                                    onValueChange = viewModel::updateNewSchoolState,
                                    label = { Text("UF") },
                                    placeholder = { Text("SP") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Characters,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            viewModel.createSchool(onCreated = onOpenSchoolDashboard)
                                        }
                                    ),
                                    modifier = Modifier
                                        .width(92.dp)
                                        .onFocusChanged { focusState ->
                                            if (focusState.isFocused) {
                                                coroutineScope.launch {
                                                    delay(220)
                                                    cityUfBringIntoView.bringIntoView()
                                                }
                                            }
                                        }
                                        .testTag("new_school_state_input")
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = { viewModel.createSchool(onCreated = onOpenSchoolDashboard) },
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("create_school_button")
                            ) {
                                if (uiState.isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text("Cadastrar escola e gerar códigos")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun AdminSchoolCard(
    membership: AdminSchoolMembership,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_school_card_${membership.schoolId}")
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = membership.schoolName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (membership.role == "owner") {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        }
                    ) {
                        Text(
                            text = if (membership.role == "owner") "Gestor Principal" else "Equipe",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = "${membership.city} · ${membership.state}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = "Abrir painel",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
