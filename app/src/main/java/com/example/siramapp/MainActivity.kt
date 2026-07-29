package com.example.siramapp

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.siramapp.data.AnalyticsRun
import com.example.siramapp.data.FirebaseService
import com.example.siramapp.data.DocumentAnalysisException
import com.example.siramapp.data.SelectedDocument
import com.example.siramapp.data.AnalysisFailureDetails
import com.example.siramapp.data.UserProfile
import com.example.siramapp.data.SyncedDataset
import com.example.siramapp.data.SyncedReport
import com.example.siramapp.data.UsageRecord
import com.example.siramapp.ui.screens.AnalyzeScreen
import com.example.siramapp.ui.screens.DashboardScreen
import com.example.siramapp.ui.screens.InsightsScreen
import com.example.siramapp.ui.screens.LoginScreen
import com.example.siramapp.ui.screens.OnboardingScreen
import com.example.siramapp.ui.screens.ProcessingScreen
import com.example.siramapp.ui.screens.ProfileScreen
import com.example.siramapp.ui.screens.ReportHubScreen
import com.example.siramapp.ui.theme.SiramAppTheme
import kotlinx.coroutines.launch

private enum class Screen {
    Onboarding,
    Login,
    Dashboard,
    Analyze,
    Processing,
    Insights,
    ReportHub,
    Profile
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            SiramAppTheme {
                val context = LocalContext.current
                val firebaseService = remember { FirebaseService() }
                val coroutineScope = rememberCoroutineScope()
                var authenticatedUid by remember {
                    mutableStateOf(firebaseService.getCurrentUser()?.uid)
                }

                var currentScreen by remember {
                    mutableStateOf(
                        if (firebaseService.getCurrentUser() == null) Screen.Onboarding
                        else Screen.Dashboard
                    )
                }
                var recentRuns by remember { mutableStateOf<List<AnalyticsRun>>(emptyList()) }
                var datasets by remember { mutableStateOf<List<SyncedDataset>>(emptyList()) }
                var reports by remember { mutableStateOf<List<SyncedReport>>(emptyList()) }
                var usage by remember { mutableStateOf<List<UsageRecord>>(emptyList()) }
                var profile by remember { mutableStateOf(UserProfile()) }
                var pendingDocument by remember { mutableStateOf<SelectedDocument?>(null) }
                var activeAnalyte by remember { mutableStateOf("") }
                var analysisFailure by remember { mutableStateOf<AnalysisFailureDetails?>(null) }

                DisposableEffect(Unit) {
                    val listener = firebaseService.addAuthStateListener { uid ->
                        authenticatedUid = uid
                        if (uid == null) {
                            recentRuns = emptyList()
                            datasets = emptyList()
                            reports = emptyList()
                            usage = emptyList()
                            profile = UserProfile()
                        }
                    }
                    onDispose { firebaseService.removeAuthStateListener(listener) }
                }

                DisposableEffect(authenticatedUid) {
                    val registrations = if (authenticatedUid != null) {
                        val showSyncError: (String) -> Unit = {
                            if (it.contains("denied access", ignoreCase = true) ||
                                it.contains("PERMISSION_DENIED", ignoreCase = true)
                            ) {
                                Log.w("BiasLabFirebase", "Optional Firebase source unavailable: $it")
                            } else {
                                Toast.makeText(context, it, Toast.LENGTH_LONG).show()
                            }
                        }
                        listOf(
                            firebaseService.listenToAnalyses(
                            onChanged = { runs, hasPendingWrites ->
                                recentRuns = runs
                                if (hasPendingWrites) {
                                    Toast.makeText(
                                        context,
                                        "Changes saved offline; synchronization pending.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onError = showSyncError
                            ),
                            firebaseService.listenToDatasets(
                                onChanged = { datasets = it },
                                onError = showSyncError
                            ),
                            firebaseService.listenToUsage(
                                onChanged = { usage = it },
                                onError = showSyncError
                            ),
                            firebaseService.listenToReports(
                                onChanged = { reports = it },
                                onError = showSyncError
                            ),
                            firebaseService.listenToUserProfile(
                                onChanged = { updated ->
                                    profile = updated.copy(emailAlerts = profile.emailAlerts)
                                },
                                onError = showSyncError
                            ),
                            firebaseService.listenToPreferences(
                                onChanged = { enabled ->
                                    profile = profile.copy(emailAlerts = enabled)
                                },
                                onError = showSyncError
                            )
                        )
                    } else {
                        emptyList()
                    }
                    onDispose { registrations.forEach { it.remove() } }
                }

                fun refreshRuns() {
                    coroutineScope.launch {
                        firebaseService.getAnalyticsRuns()
                            .onSuccess { recentRuns = it }
                            .onFailure {
                                Toast.makeText(
                                    context,
                                    "Could not refresh analysis: ${it.localizedMessage}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                    }
                }

                fun selectTab(tabIndex: Int) {
                    currentScreen = when (tabIndex) {
                        0 -> Screen.Dashboard
                        1 -> Screen.Analyze
                        2 -> Screen.Insights
                        3 -> Screen.ReportHub
                        else -> Screen.Profile
                    }
                }

                LaunchedEffect(currentScreen) {
                    if (firebaseService.getCurrentUser() != null &&
                        currentScreen in listOf(
                            Screen.Dashboard,
                            Screen.Analyze,
                            Screen.Insights,
                            Screen.ReportHub,
                            Screen.Profile
                        )
                    ) {
                        firebaseService.getUserProfile()
                            .onSuccess { profile = it }
                    }
                }

                AnimatedContent(
                    targetState = currentScreen,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        fadeIn(tween(250)) togetherWith fadeOut(tween(250))
                    },
                    label = "screen_transition"
                ) { targetScreen ->
                        when (targetScreen) {
                            Screen.Onboarding -> OnboardingScreen(
                                onGetStarted = { currentScreen = Screen.Login }
                            )

                            Screen.Login -> LoginScreen(
                                onLoginSuccess = { currentScreen = Screen.Dashboard }
                            )

                            Screen.Dashboard -> DashboardScreen(
                                runs = recentRuns,
                                displayName = profile.fullName,
                                onAddRunClicked = { currentScreen = Screen.Analyze },
                                onTabSelected = ::selectTab
                            )

                            Screen.Analyze -> AnalyzeScreen(
                                datasets = datasets,
                                onAnalyzeClicked = { document, analyte ->
                                    pendingDocument = document
                                    activeAnalyte = analyte
                                    currentScreen = Screen.Processing
                                },
                                onTabSelected = ::selectTab
                            )

                            Screen.Processing -> {
                                val document = pendingDocument
                                if (document == null) {
                                    LaunchedEffect(Unit) {
                                        currentScreen = Screen.Analyze
                                    }
                                } else {
                                    ProcessingScreen(
                                        document = document,
                                        analyteName = activeAnalyte,
                                        organization = profile.organization,
                                        onAnalysisReady = { run ->
                                            recentRuns = listOf(run) +
                                                recentRuns.filterNot { it.id == run.id }
                                        },
                                        onFailure = {
                                            val failure = it as? DocumentAnalysisException
                                            analysisFailure = failure?.details
                                                ?: AnalysisFailureDetails(
                                                    userMessage = it.localizedMessage
                                                        ?: "The analysis failed.",
                                                    technicalDetails =
                                                        "exception=${it::class.java.name}\n" +
                                                            "message=${it.message.orEmpty()}"
                                                )
                                            pendingDocument = null
                                            currentScreen = Screen.Analyze
                                        },
                                        onScanAnother = {
                                            pendingDocument = null
                                            currentScreen = Screen.Analyze
                                        }
                                    )
                                }
                            }

                            Screen.Insights -> InsightsScreen(
                                runs = recentRuns,
                                onRefresh = ::refreshRuns,
                                onTabSelected = ::selectTab
                            )

                            Screen.ReportHub -> ReportHubScreen(
                                runs = recentRuns,
                                reports = reports,
                                onTabSelected = ::selectTab
                            )

                            Screen.Profile -> ProfileScreen(
                                initialProfile = profile,
                                onProfileSaved = { profile = it },
                                onTabSelected = ::selectTab,
                                onLogout = {
                                    recentRuns = emptyList()
                                    datasets = emptyList()
                                    reports = emptyList()
                                    usage = emptyList()
                                    profile = UserProfile()
                                    currentScreen = Screen.Login
                                }
                            )
                        }
                }

                analysisFailure?.let { failure ->
                    AlertDialog(
                        onDismissRequest = { analysisFailure = null },
                        title = { Text("Analysis failed") },
                        text = {
                            SelectionContainer {
                                Text(
                                    text = "${failure.userMessage}\n\n" +
                                        "Technical details\n${failure.technicalDetails}",
                                    modifier = Modifier.verticalScroll(rememberScrollState())
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { analysisFailure = null }) {
                                Text("Close")
                            }
                        }
                    )
                }
            }
        }
    }
}
