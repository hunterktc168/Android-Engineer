package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.example.data.PipelineRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.PipelineHomeScreen
import com.example.ui.screens.ProjectDetailRoute
import com.example.ui.theme.GateLineTheme
import com.example.ui.viewmodel.PipelineViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_PIPELINE = "pipeline"
private const val ROUTE_PROJECT_PATTERN = "project/{projectId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GateLineTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { })
    } else {
        key(user.uid) {
            AuthenticatedGateLineApp(currentUser = user)
        }
    }
}

@Composable
private fun AuthenticatedGateLineApp(currentUser: FirebaseUser) {
    val navController = rememberNavController()
    val pipelineViewModel: PipelineViewModel = viewModel(
        key = currentUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                PipelineViewModel(
                    repository = PipelineRepository(db),
                    currentUserId = currentUser.uid
                )
            }
        }
    )

    NavHost(
        navController = navController,
        startDestination = ROUTE_PIPELINE
    ) {
        composable(ROUTE_PIPELINE) {
            PipelineHomeScreen(
                currentUser = currentUser,
                viewModel = pipelineViewModel,
                onOpenProject = { projectId ->
                    navController.navigate("project/$projectId")
                }
            )
        }
        composable(
            route = ROUTE_PROJECT_PATTERN,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType })
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getString("projectId").orEmpty()
            ProjectDetailRoute(
                projectId = projectId,
                currentUserId = currentUser.uid,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
