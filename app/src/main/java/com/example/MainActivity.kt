package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.GeminiAssistantService
import com.example.data.HotelDiscoveryService
import com.example.data.PreferencesStore
import com.example.data.ThemeMode
import com.example.data.TripMateRepository
import com.example.data.configureAppCheck
import com.example.data.signOutUser
import com.example.ui.AppShell
import com.example.ui.LoginScreen
import com.example.ui.SplashScreen
import com.example.ui.theme.TripMateTheme
import com.example.viewmodel.AssistantViewModel
import com.example.viewmodel.MapHotelsViewModel
import com.example.viewmodel.TripMateViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import org.osmdroid.config.Configuration
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE any UI or Firebase calls
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge full-bleed layout
        enableEdgeToEdge()

        // STEP 3: Configure osmdroid tile cache strictly inside app-private storage (no broad permissions)
        val osmBase = File(filesDir, "osmdroid").apply { mkdirs() }
        val osmCache = File(cacheDir, "osmdroid_tiles").apply { mkdirs() }
        Configuration.getInstance().apply {
            userAgentValue = packageName
            osmdroidBasePath = osmBase
            osmdroidTileCache = osmCache
            tileFileSystemCacheMaxBytes = 120L * 1024L * 1024L
        }

        setContent {
            TripMateRoot()
        }
    }
}

@Composable
private fun TripMateRoot() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val preferencesStore = remember(appContext) { PreferencesStore(appContext) }
    val themeMode by preferencesStore.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)

    var showSplash by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val forceDarkStatusIcons = when {
        showSplash || currentUser == null -> false
        else -> null
    }

    TripMateTheme(
        themeMode = themeMode,
        forceDarkStatusBarIcons = forceDarkStatusIcons
    ) {
        val stage = when {
            showSplash -> "splash"
            currentUser == null -> "login"
            else -> "app"
        }

        Crossfade(targetState = stage, label = "appStage") { currentStage ->
            when (currentStage) {
                "splash" -> SplashScreen(
                    onSplashFinished = { showSplash = false }
                )

                "login" -> LoginScreen(
                    onAuthSuccess = { currentUser = Firebase.auth.currentUser }
                )

                else -> {
                    val user = currentUser
                    if (user != null) {
                        val uid = user.uid
                        val credentialManager = remember(context) { CredentialManager.create(context) }
                        val scope = rememberCoroutineScope()

                        key(uid) {
                            val repository = remember(appContext, uid) { TripMateRepository(appContext) }
                            val geminiService = remember { GeminiAssistantService() }
                            val hotelService = remember { HotelDiscoveryService() }

                            val tripMateVm: TripMateViewModel = viewModel(
                                key = "trip_$uid",
                                factory = viewModelFactory {
                                    initializer {
                                        TripMateViewModel(repository, preferencesStore, geminiService, hotelService)
                                    }
                                }
                            )
                            val assistantVm: AssistantViewModel = viewModel(
                                key = "assistant_$uid",
                                factory = viewModelFactory {
                                    initializer {
                                        AssistantViewModel(repository, geminiService)
                                    }
                                }
                            )
                            val mapHotelsVm: MapHotelsViewModel = viewModel(
                                key = "map_$uid",
                                factory = viewModelFactory {
                                    initializer {
                                        MapHotelsViewModel(hotelService, preferencesStore)
                                    }
                                }
                            )

                            AppShell(
                                userDisplayName = user.displayName ?: "Explorer",
                                userEmail = user.email,
                                userPhotoUrl = user.photoUrl?.toString(),
                                tripMateVm = tripMateVm,
                                assistantVm = assistantVm,
                                mapHotelsVm = mapHotelsVm,
                                themeMode = themeMode,
                                onSignOut = {
                                    signOutUser(credentialManager, scope) {
                                        currentUser = null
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
