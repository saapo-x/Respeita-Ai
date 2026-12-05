package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.SchoolReportRepository
import com.example.data.StudentPreferences
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ReportChatScreen
import com.example.ui.screens.RoleHubScreen
import com.example.ui.screens.SchoolDashboardScreen
import com.example.ui.screens.SchoolPortalScreen
import com.example.ui.screens.StudentFlowScreen
import com.example.ui.theme.VozSeguraTheme
import com.example.viewmodel.ReportChatViewModel
import com.example.viewmodel.SchoolViewModel
import com.example.viewmodel.StudentViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_ROLE_HUB = "role_hub"
private const val ROUTE_STUDENT = "student_flow"
private const val ROUTE_SCHOOL_PORTAL = "school_portal"
private const val ROUTE_SCHOOL_DASHBOARD = "school_dashboard/{schoolId}"
private const val ROUTE_REPORT_CHAT = "report_chat/{schoolId}/{reportId}/{isSchoolMode}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VozSeguraTheme {
                VozSeguraAppRoot()
            }
        }
    }
}

@Composable
fun VozSeguraAppRoot() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { /* AuthStateListener updates automatically */ })
    } else {
        key(user.uid) {
            AuthenticatedAppContent(currentUserId = user.uid)
        }
    }
}

@Composable
private fun AuthenticatedAppContent(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()

    val studentViewModel: StudentViewModel = viewModel(
        key = "student_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                StudentViewModel(
                    repository = SchoolReportRepository(db),
                    preferences = StudentPreferences(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val schoolViewModel: SchoolViewModel = viewModel(
        key = "school_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                SchoolViewModel(
                    repository = SchoolReportRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    NavHost(
        navController = navController,
        startDestination = ROUTE_ROLE_HUB
    ) {
        composable(ROUTE_ROLE_HUB) {
            RoleHubScreen(
                onSelectStudent = { navController.navigate(ROUTE_STUDENT) },
                onSelectSchoolPanel = { navController.navigate(ROUTE_SCHOOL_PORTAL) },
                onSignOut = { signOutUser(credentialManager, scope) }
            )
        }

        composable(ROUTE_STUDENT) {
            StudentFlowScreen(
                viewModel = studentViewModel,
                onBackToRoleHub = { navController.popBackStack() },
                onOpenReportChat = { schoolId, reportId ->
                    navController.navigate("report_chat/$schoolId/$reportId/false")
                }
            )
        }

        composable(ROUTE_SCHOOL_PORTAL) {
            SchoolPortalScreen(
                viewModel = schoolViewModel,
                onBackToRoleHub = { navController.popBackStack() },
                onOpenSchoolDashboard = { schoolId ->
                    navController.navigate("school_dashboard/$schoolId")
                }
            )
        }

        composable(
            route = ROUTE_SCHOOL_DASHBOARD,
            arguments = listOf(navArgument("schoolId") { type = NavType.StringType })
        ) { backStackEntry ->
            val schoolId = backStackEntry.arguments?.getString("schoolId").orEmpty()
            SchoolDashboardScreen(
                schoolId = schoolId,
                viewModel = schoolViewModel,
                onBack = {
                    schoolViewModel.clearSelectedSchool()
                    navController.popBackStack()
                },
                onOpenReportChat = { targetSchoolId, reportId ->
                    navController.navigate("report_chat/$targetSchoolId/$reportId/true")
                }
            )
        }

        composable(
            route = ROUTE_REPORT_CHAT,
            arguments = listOf(
                navArgument("schoolId") { type = NavType.StringType },
                navArgument("reportId") { type = NavType.StringType },
                navArgument("isSchoolMode") { type = NavType.BoolType }
            )
        ) { backStackEntry ->
            val schoolId = backStackEntry.arguments?.getString("schoolId").orEmpty()
            val reportId = backStackEntry.arguments?.getString("reportId").orEmpty()
            val isSchoolMode = backStackEntry.arguments?.getBoolean("isSchoolMode") ?: false

            val chatViewModel: ReportChatViewModel = viewModel(
                key = "chat_${currentUserId}_${schoolId}_$reportId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                        ReportChatViewModel(
                            repository = SchoolReportRepository(db),
                            schoolId = schoolId,
                            reportId = reportId
                        )
                    }
                }
            )

            ReportChatScreen(
                viewModel = chatViewModel,
                isSchoolMode = isSchoolMode,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
