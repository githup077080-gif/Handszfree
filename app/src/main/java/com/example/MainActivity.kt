package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.audio.MicrophoneLabEngine
import com.example.audio.PrecisionAudioEngine
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOut
import com.example.bluetooth.BluetoothManager
import com.example.data.cloud.FirebaseRuntime
import com.example.data.cloud.HendzfreeCloudRepository
import com.example.data.local.HendzfreeDatabase
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.prefs.UserSettings
import com.example.ui.HendzfreeViewModel
import com.example.ui.components.GlassBackdrop
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppThemeMode
import com.example.ui.i18n.LocalHeisStrings
import com.example.ui.i18n.rememberHeisStrings
import com.example.ui.screens.AiIdentificationScreen
import com.example.ui.screens.BluetoothHubScreen
import com.example.ui.screens.DiagnosticLabScreen
import com.example.ui.screens.FrequencyStudioScreen
import com.example.ui.screens.OnboardingAuthScreen
import com.example.ui.theme.HendzfreeTheme
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

const val ROUTE_HUB = "hub"
const val ROUTE_IDENTIFY = "identify"
const val ROUTE_LAB = "lab"
const val ROUTE_STUDIO = "studio"

private const val LOCAL_FALLBACK_UID = "local_device_user"

private data class HeisNavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val appContext = applicationContext
            val prefsRepo = remember { UserPreferencesRepository(appContext) }
            val dao = remember { HendzfreeDatabase.getInstance(appContext).dao() }
            val bluetoothManager = remember { BluetoothManager(appContext, dao) }
            val audioEngine = remember { PrecisionAudioEngine() }
            val micLabEngine = remember { MicrophoneLabEngine(appContext) }

            val firebaseAvailable = remember { FirebaseRuntime.isAvailable(appContext) }
            val firebaseAuth = remember(firebaseAvailable) { FirebaseRuntime.getAuthOrNull(appContext) }
            val firestoreDb = remember(firebaseAvailable) { FirebaseRuntime.getFirestoreOrNull(appContext) }
            val cloudRepo = remember(firestoreDb, firebaseAuth) {
                if (firestoreDb != null && firebaseAuth != null) {
                    HendzfreeCloudRepository(firestoreDb, firebaseAuth)
                } else {
                    null
                }
            }

            val settings by prefsRepo.settings.collectAsStateWithLifecycle(initialValue = UserSettings())
            val isDark = settings.themeMode == AppThemeMode.DARK
            val strings = rememberHeisStrings(settings.language)
            val rootScope = rememberCoroutineScope()
            val activityContext = LocalContext.current
            val credentialManager = remember(activityContext) { CredentialManager.create(activityContext) }

            var currentUser by remember(firebaseAuth) { mutableStateOf(firebaseAuth?.currentUser) }
            var localOfflineMode by remember { mutableStateOf(false) }

            DisposableEffect(firebaseAuth) {
                if (firebaseAuth == null) {
                    onDispose { }
                } else {
                    val listener = FirebaseAuth.AuthStateListener { auth ->
                        currentUser = auth.currentUser
                    }
                    firebaseAuth.addAuthStateListener(listener)
                    onDispose { firebaseAuth.removeAuthStateListener(listener) }
                }
            }

            LaunchedEffect(firebaseAuth) {
                if (firebaseAuth != null) {
                    attemptAutoSignIn(
                        context = activityContext,
                        credentialManager = credentialManager,
                        onAuthSuccess = { currentUser = firebaseAuth.currentUser },
                        onUnauthenticated = {},
                        scope = rootScope
                    )
                }
            }

            CompositionLocalProvider(
                LocalLayoutDirection provides settings.language.layoutDirection,
                LocalHeisStrings provides strings
            ) {
                HendzfreeTheme(darkTheme = isDark, language = settings.language) {
                    GlassBackdrop(darkTheme = isDark) {
                        val user = currentUser
                        if (user == null && !(localOfflineMode && !firebaseAvailable)) {
                            OnboardingAuthScreen(
                                language = settings.language,
                                themeMode = settings.themeMode,
                                onToggleLanguage = {
                                    rootScope.launch {
                                        val next = if (settings.language == AppLanguage.EN) AppLanguage.FA else AppLanguage.EN
                                        prefsRepo.setLanguage(next)
                                    }
                                },
                                onToggleTheme = {
                                    rootScope.launch {
                                        val next = if (settings.themeMode == AppThemeMode.DARK) AppThemeMode.LIGHT else AppThemeMode.DARK
                                        prefsRepo.setThemeMode(next)
                                    }
                                },
                                onAuthSuccess = {
                                    currentUser = firebaseAuth?.currentUser
                                },
                                firebaseAvailable = firebaseAvailable,
                                onContinueLocalOnly = if (!firebaseAvailable) {
                                    { localOfflineMode = true }
                                } else {
                                    null
                                }
                            )
                        } else {
                            val sessionKey = user?.uid ?: LOCAL_FALLBACK_UID
                            key(sessionKey) {
                                val viewModel: HendzfreeViewModel = viewModel(
                                    key = sessionKey,
                                    factory = viewModelFactory {
                                        initializer {
                                            HendzfreeViewModel(
                                                currentUserId = sessionKey,
                                                dao = dao,
                                                cloudRepo = cloudRepo,
                                                bluetoothManager = bluetoothManager,
                                                audioEngine = audioEngine,
                                                micLabEngine = micLabEngine,
                                                prefsRepo = prefsRepo
                                            )
                                        }
                                    }
                                )
                                HendzfreeMainShell(
                                    viewModel = viewModel,
                                    bluetoothManager = bluetoothManager,
                                    micLabEngine = micLabEngine,
                                    settings = settings,
                                    onSignOut = {
                                        if (user != null) {
                                            signOut(
                                                context = appContext,
                                                credentialManager = credentialManager,
                                                scope = rootScope
                                            )
                                        } else {
                                            localOfflineMode = false
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HendzfreeMainShell(
    viewModel: HendzfreeViewModel,
    bluetoothManager: BluetoothManager,
    micLabEngine: MicrophoneLabEngine,
    settings: UserSettings,
    onSignOut: () -> Unit
) {
    val s = LocalHeisStrings.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val syncError by viewModel.cloudSyncError.collectAsStateWithLifecycle()

    val destinations = remember(s) {
        listOf(
            HeisNavDestination(ROUTE_HUB, s.navHub, Icons.Default.BluetoothAudio),
            HeisNavDestination(ROUTE_IDENTIFY, s.navIdentify, Icons.Default.AutoAwesome),
            HeisNavDestination(ROUTE_LAB, s.navLab, Icons.Default.Science),
            HeisNavDestination(ROUTE_STUDIO, s.navStudio, Icons.Default.Equalizer)
        )
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    tonalElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = s.appTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = s.appTagline,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                AssistChip(
                                    onClick = { viewModel.toggleLanguage() },
                                    modifier = Modifier.testTag("header_language_toggle"),
                                    label = { Text(s.switchLang, style = MaterialTheme.typography.labelSmall) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                )
                                IconButton(
                                    onClick = { viewModel.toggleTheme() },
                                    modifier = Modifier.testTag("header_theme_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (settings.themeMode == AppThemeMode.DARK) Icons.Default.LightMode else Icons.Default.DarkMode,
                                        contentDescription = s.switchTheme
                                    )
                                }
                                IconButton(
                                    onClick = onSignOut,
                                    modifier = Modifier.testTag("header_sign_out_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = s.signOut
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = !syncError.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = syncError.orEmpty(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { viewModel.dismissSyncError() }) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Dismiss",
                                            tint = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("nav_item_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("nav_item_${dest.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_HUB,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    composable(ROUTE_HUB) {
                        BluetoothHubScreen(
                            viewModel = viewModel,
                            bluetoothManager = bluetoothManager,
                            onNavigateIdentify = { navigateTo(ROUTE_IDENTIFY) },
                            onNavigateLab = { navigateTo(ROUTE_LAB) }
                        )
                    }
                    composable(ROUTE_IDENTIFY) {
                        AiIdentificationScreen(
                            viewModel = viewModel,
                            language = settings.language
                        )
                    }
                    composable(ROUTE_LAB) {
                        DiagnosticLabScreen(
                            viewModel = viewModel,
                            micLabEngine = micLabEngine
                        )
                    }
                    composable(ROUTE_STUDIO) {
                        FrequencyStudioScreen(
                            viewModel = viewModel,
                            language = settings.language
                        )
                    }
                }
            }
        }
    }
}
