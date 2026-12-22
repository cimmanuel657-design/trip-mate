package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CurrencyCode
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.viewmodel.AssistantViewModel
import com.example.viewmodel.MapHotelsViewModel
import com.example.viewmodel.TripMateViewModel

enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    TRIPS("Trips", Icons.Rounded.Luggage, Icons.Outlined.Luggage, "nav_trips"),
    MAP("Map", Icons.Rounded.Map, Icons.Outlined.Map, "nav_map"),
    ASSISTANT("AI", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_assistant"),
    PROFILE("Profile", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
}

@Composable
fun AppShell(
    userDisplayName: String,
    userEmail: String?,
    userPhotoUrl: String?,
    tripMateVm: TripMateViewModel,
    assistantVm: AssistantViewModel,
    mapHotelsVm: MapHotelsViewModel,
    themeMode: ThemeMode,
    onSignOut: () -> Unit
) {
    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var mapInitialSubTab by remember { mutableIntStateOf(0) }
    var pendingAiPrompt by remember { mutableStateOf<String?>(null) }
    var autoStartVoice by remember { mutableStateOf(false) }
    var showCreateTripDialog by remember { mutableStateOf(false) }
    var showAiPlanDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    val tripsState by tripMateVm.tripsState.collectAsStateWithLifecycle()
    val activeTripId by tripMateVm.activeTripId.collectAsStateWithLifecycle()
    val stopsState by tripMateVm.stopsState.collectAsStateWithLifecycle()
    val expensesState by tripMateVm.expensesState.collectAsStateWithLifecycle()
    val savedPlacesState by tripMateVm.savedPlacesState.collectAsStateWithLifecycle()
    val displayCurrency by tripMateVm.preferredCurrency.collectAsStateWithLifecycle()
    val voiceAutoSpeak by tripMateVm.voiceAutoSpeak.collectAsStateWithLifecycle()
    val isGeneratingPlan by tripMateVm.isGeneratingPlan.collectAsStateWithLifecycle()
    val pendingAiPlan by tripMateVm.pendingAiPlan.collectAsStateWithLifecycle()

    val chatState by assistantVm.messagesState.collectAsStateWithLifecycle()
    val aiStreamState by assistantVm.streamState.collectAsStateWithLifecycle()
    val isBuildingPlan by assistantVm.isBuildingPlan.collectAsStateWithLifecycle()
    val chatSuggestedPlan by assistantVm.latestSuggestedPlan.collectAsStateWithLifecycle()

    val offlineOnlyMap by mapHotelsVm.offlineOnlyMap.collectAsStateWithLifecycle()
    val offlinePacks by mapHotelsVm.offlineMapPacks.collectAsStateWithLifecycle()
    val hotelsState by mapHotelsVm.hotelsState.collectAsStateWithLifecycle()
    val hasSearchedHotels by mapHotelsVm.hasSearchedHotels.collectAsStateWithLifecycle()
    val isCachingMap by mapHotelsVm.isCachingMap.collectAsStateWithLifecycle()
    val mapCacheStatus by mapHotelsVm.mapCacheStatus.collectAsStateWithLifecycle()

    val trips = (tripsState as? UiState.Success)?.data.orEmpty()
    val activeTrip = remember(trips, activeTripId) {
        trips.firstOrNull { it.id == activeTripId } ?: trips.firstOrNull()
    }
    val stops = (stopsState as? UiState.Success)?.data.orEmpty()
    val expenses = (expensesState as? UiState.Success)?.data.orEmpty()
    val savedPlaces = (savedPlacesState as? UiState.Success)?.data.orEmpty()
    val chatMessages = (chatState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(Unit) {
        tripMateVm.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (currentTab != MainTab.HOME) {
        BackHandler { currentTab = MainTab.HOME }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (tab == MainTab.MAP) mapInitialSubTab = 0
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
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
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab == MainTab.MAP) mapInitialSubTab = 0
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTab) {
                        MainTab.HOME -> HomeScreen(
                            userName = userDisplayName,
                            activeTrip = activeTrip,
                            stops = stops,
                            expenses = expenses,
                            savedPlaces = savedPlaces,
                            displayCurrency = displayCurrency,
                            offlinePacksCount = offlinePacks.size,
                            onCurrencyChanged = { tripMateVm.setPreferredCurrency(it) },
                            onOpenAiAssistant = { prefill ->
                                pendingAiPrompt = prefill
                                autoStartVoice = false
                                currentTab = MainTab.ASSISTANT
                            },
                            onOpenVoiceAssistant = {
                                pendingAiPrompt = null
                                autoStartVoice = true
                                currentTab = MainTab.ASSISTANT
                            },
                            onOpenTripsTab = { currentTab = MainTab.TRIPS },
                            onOpenMapTab = {
                                mapInitialSubTab = 0
                                currentTab = MainTab.MAP
                            },
                            onOpenHotelsTab = {
                                mapInitialSubTab = 1
                                currentTab = MainTab.MAP
                            },
                            onOpenCreateTrip = { showCreateTripDialog = true },
                            onOpenAiPlanModal = { showAiPlanDialog = true },
                            onToggleSavePlace = { place, saved ->
                                tripMateVm.toggleSavePlace(place, saved)
                            },
                            onQuickAddTripFromPlace = { place ->
                                tripMateVm.addDestinationQuickTrip(place, displayCurrency)
                                currentTab = MainTab.TRIPS
                            }
                        )

                        MainTab.TRIPS -> TripsScreen(
                            trips = trips,
                            activeTrip = activeTrip,
                            stops = stops,
                            expenses = expenses,
                            displayCurrency = displayCurrency,
                            onSelectTrip = { tripMateVm.selectTrip(it) },
                            onSetActiveTrip = { tripMateVm.setActiveTrip(it, trips) },
                            onOpenCreateTrip = { showCreateTripDialog = true },
                            onOpenAiPlanModal = { showAiPlanDialog = true },
                            onDeleteTrip = { tripMateVm.deleteTrip(it) },
                            onAddStop = { day, title, cat, timeSlot, notes, cost ->
                                activeTrip?.let { trip ->
                                    val count = stops.count { it.dayNumber.toInt() == day }
                                    val offset = (count * 0.004)
                                    tripMateVm.addStop(
                                        trip, day, count, title, cat, timeSlot, notes, cost,
                                        trip.centerLat + offset, trip.centerLng + offset
                                    )
                                }
                            },
                            onUpdateStop = { stopId, day, title, cat, timeSlot, notes, cost ->
                                activeTrip?.let { trip ->
                                    tripMateVm.updateStop(trip.id, stopId, day, title, cat, timeSlot, notes, cost)
                                }
                            },
                            onToggleStopDone = { stop ->
                                activeTrip?.let { tripMateVm.toggleStopCompleted(it.id, stop) }
                            },
                            onMoveStop = { list, idx, dir ->
                                activeTrip?.let { tripMateVm.moveStop(it.id, list, idx, dir) }
                            },
                            onDeleteStop = { stopId ->
                                activeTrip?.let { tripMateVm.deleteStop(it.id, stopId) }
                            },
                            onAddExpense = { title, cat, amount, dateLabel ->
                                activeTrip?.let {
                                    tripMateVm.addExpense(it.id, title, cat, amount, displayCurrency, dateLabel)
                                }
                            },
                            onDeleteExpense = { expId ->
                                activeTrip?.let { tripMateVm.deleteExpense(it.id, expId) }
                            },
                            onUpdateTripBudget = { amount, cur ->
                                activeTrip?.let { tripMateVm.updateTripBudget(it.id, amount, cur) }
                            },
                            onCurrencyChanged = { tripMateVm.setPreferredCurrency(it) }
                        )

                        MainTab.MAP -> MapHotelsScreen(
                            activeTrip = activeTrip,
                            stops = stops,
                            displayCurrency = displayCurrency,
                            offlineOnlyMap = offlineOnlyMap,
                            isCachingMap = isCachingMap,
                            mapCacheStatus = mapCacheStatus,
                            hotelsState = hotelsState,
                            hasSearchedHotels = hasSearchedHotels,
                            initialSubTab = mapInitialSubTab,
                            onOfflineOnlyChanged = { mapHotelsVm.setOfflineOnly(it) },
                            onStartCachingRegion = { name, tripId, n, s, e, w, count ->
                                mapHotelsVm.recordOfflinePack(name, tripId, n, s, e, w, 11, 14, count)
                            },
                            onCachingProgress = { caching, msg ->
                                mapHotelsVm.setCachingState(caching, msg)
                            },
                            onSearchHotels = { lat, lng, label ->
                                mapHotelsVm.searchHotelsNear(lat, lng, label)
                            },
                            onNotify = { tripMateVm.notifyMessage(it) }
                        )

                        MainTab.ASSISTANT -> AssistantScreen(
                            messages = chatMessages,
                            streamState = aiStreamState,
                            isBuildingPlan = isBuildingPlan,
                            pendingPlanPair = chatSuggestedPlan,
                            activeTripContext = activeTrip?.let { "${it.title} (${it.destination})" },
                            displayCurrency = displayCurrency,
                            voiceAutoSpeak = voiceAutoSpeak,
                            prefilledPrompt = pendingAiPrompt,
                            autoStartVoice = autoStartVoice,
                            onConsumePrefill = {
                                pendingAiPrompt = null
                                autoStartVoice = false
                            },
                            onToggleAutoSpeak = { tripMateVm.setVoiceAutoSpeak(it) },
                            onSendMessage = { prompt, fromVoice, onSpeak ->
                                assistantVm.sendMessage(
                                    userPrompt = prompt,
                                    activeTripContext = activeTrip?.let { "${it.title} in ${it.destination}" },
                                    currency = displayCurrency,
                                    fromVoice = fromVoice,
                                    onSpeakReply = onSpeak
                                )
                            },
                            onGeneratePlanDirectly = { prompt, onSpeak ->
                                assistantVm.generatePlanDirectly(prompt, onSpeak)
                            },
                            onSaveSuggestedPlan = { plan ->
                                tripMateVm.saveSuggestedItinerary(plan, displayCurrency) { tripId ->
                                    assistantVm.markPlanSaved(tripId)
                                    currentTab = MainTab.TRIPS
                                }
                            },
                            onDismissPlanPreview = { assistantVm.clearPlanPreview() },
                            onDismissError = { assistantVm.dismissError() },
                            onNotify = { tripMateVm.notifyMessage(it) }
                        )

                        MainTab.PROFILE -> ProfileScreen(
                            displayName = userDisplayName,
                            email = userEmail,
                            photoUrl = userPhotoUrl,
                            themeMode = themeMode,
                            displayCurrency = displayCurrency,
                            voiceAutoSpeak = voiceAutoSpeak,
                            offlinePacks = offlinePacks,
                            savedPlaces = savedPlaces,
                            onThemeModeChanged = { tripMateVm.setThemeMode(it) },
                            onCurrencyChanged = { tripMateVm.setPreferredCurrency(it) },
                            onVoiceAutoSpeakChanged = { tripMateVm.setVoiceAutoSpeak(it) },
                            onRemoveMapPack = { mapHotelsVm.removeOfflinePack(it) },
                            onClearAllMapPacks = { mapHotelsVm.clearAllOfflinePacks() },
                            onRemoveSavedPlace = { tripMateVm.removeSavedPlaceById(it) },
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }

    if (showCreateTripDialog) {
        CreateTripDialog(
            defaultCurrency = displayCurrency,
            onDismiss = { showCreateTripDialog = false },
            onCreate = { title, dest, start, end, travelers, budget, theme, summary ->
                tripMateVm.createManualTrip(
                    title, dest, start, end, travelers, budget, displayCurrency, theme, summary
                ) {
                    showCreateTripDialog = false
                    currentTab = MainTab.TRIPS
                }
            }
        )
    }

    if (showAiPlanDialog) {
        AiPlanPromptDialog(
            isGenerating = isGeneratingPlan,
            onDismiss = { showAiPlanDialog = false },
            onGenerate = { prompt ->
                tripMateVm.generateAiTripPreview(prompt)
            }
        )
    }

    pendingAiPlan?.let { plan ->
        SuggestedItineraryDialog(
            plan = plan,
            displayCurrency = displayCurrency,
            onDismiss = { tripMateVm.dismissPendingAiPlan() },
            onSave = {
                showAiPlanDialog = false
                tripMateVm.saveSuggestedItinerary(plan, displayCurrency) {
                    currentTab = MainTab.TRIPS
                }
            }
        )
    }
}
