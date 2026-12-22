package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BudgetExpense
import com.example.data.CatalogData
import com.example.data.CoverTheme
import com.example.data.CurrencyCode
import com.example.data.ExpenseCategory
import com.example.data.GeminiAssistantService
import com.example.data.HotelDiscoveryService
import com.example.data.ItineraryStop
import com.example.data.PreferencesStore
import com.example.data.RecommendedPlace
import com.example.data.SavedPlace
import com.example.data.StopCategory
import com.example.data.SuggestedItinerary
import com.example.data.SuggestedStop
import com.example.data.ThemeMode
import com.example.data.Trip
import com.example.data.TripMateRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class TripMateViewModel(
    private val repository: TripMateRepository,
    private val preferencesStore: PreferencesStore,
    private val geminiService: GeminiAssistantService,
    private val hotelService: HotelDiscoveryService
) : ViewModel() {

    private val _selectedTripId = MutableStateFlow<String?>(null)
    val selectedTripId: StateFlow<String?> = _selectedTripId.asStateFlow()

    private val _isGeneratingPlan = MutableStateFlow(false)
    val isGeneratingPlan: StateFlow<Boolean> = _isGeneratingPlan.asStateFlow()

    private val _pendingAiPlan = MutableStateFlow<SuggestedItinerary?>(null)
    val pendingAiPlan: StateFlow<SuggestedItinerary?> = _pendingAiPlan.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private fun <T> Flow<T>.toUiState(errorFallback: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(UiState.Error(root.localizedMessage ?: errorFallback))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile().toUiState("Unable to load profile.")

    val tripsState: StateFlow<UiState<List<Trip>>> =
        repository.observeTrips().toUiState("Unable to load trips.")

    val savedPlacesState: StateFlow<UiState<List<SavedPlace>>> =
        repository.observeSavedPlaces().toUiState("Unable to load saved places.")

    val activeTripId: StateFlow<String?> = tripsState
        .map { state ->
            val trips = (state as? UiState.Success)?.data.orEmpty()
            val explicit = _selectedTripId.value
            when {
                explicit != null && trips.any { it.id == explicit } -> explicit
                trips.any { it.activeFlag } -> trips.first { it.activeFlag }.id
                else -> trips.firstOrNull()?.id
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val stopsState: StateFlow<UiState<List<ItineraryStop>>> = activeTripId
        .flatMapLatest { tripId ->
            if (tripId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeStops(tripId)
        }
        .toUiState("Unable to load itinerary stops.")

    val expensesState: StateFlow<UiState<List<BudgetExpense>>> = activeTripId
        .flatMapLatest { tripId ->
            if (tripId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeExpenses(tripId)
        }
        .toUiState("Unable to load expenses.")

    val themeMode: StateFlow<ThemeMode> = preferencesStore.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ThemeMode.SYSTEM)

    val preferredCurrency: StateFlow<CurrencyCode> = preferencesStore.preferredCurrency
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CurrencyCode.INR)

    val voiceAutoSpeak: StateFlow<Boolean> = preferencesStore.voiceAutoSpeak
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                repository.ensureUserProfile(user)
            }
        }
    }

    fun selectTrip(tripId: String) {
        _selectedTripId.value = tripId
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesStore.setThemeMode(mode)
            repository.updatePreferences(themeMode = mode)
        }
    }

    fun setPreferredCurrency(currency: CurrencyCode) {
        viewModelScope.launch {
            preferencesStore.setPreferredCurrency(currency)
            repository.updatePreferences(currency = currency)
            _snackbarEvents.tryEmit("Currency switched to ${currency.name} (${currency.symbol.trim()})")
        }
    }

    fun setVoiceAutoSpeak(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setVoiceAutoSpeak(enabled)
        }
    }

    fun createManualTrip(
        title: String,
        destination: String,
        startDate: String,
        endDate: String,
        travelersCount: Int,
        totalBudget: Double,
        currency: CurrencyCode,
        coverTheme: CoverTheme,
        summary: String?,
        onCreated: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val matchedCatalog = CatalogData.curatedDestinations.firstOrNull {
                destination.contains(it.city, ignoreCase = true) || title.contains(it.city, ignoreCase = true)
            }
            var lat = matchedCatalog?.latitude ?: 20.5937
            var lng = matchedCatalog?.longitude ?: 78.9629
            if (matchedCatalog == null) {
                hotelService.geocodeDestination(destination).onSuccess { geo ->
                    lat = geo.latitude
                    lng = geo.longitude
                }
            }
            val result = repository.createTrip(
                title = title,
                destination = destination,
                centerLat = lat,
                centerLng = lng,
                startDate = startDate,
                endDate = endDate,
                travelersCount = travelersCount,
                totalBudget = totalBudget,
                currency = currency,
                coverTheme = coverTheme,
                summary = summary,
                setActive = true
            )
            result.onSuccess { id ->
                _selectedTripId.value = id
                _snackbarEvents.tryEmit("Trip \"$title\" created!")
                onCreated()
            }.onFailure {
                _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to create trip.")
            }
        }
    }

    fun setActiveTrip(tripId: String, allTrips: List<Trip>) {
        _selectedTripId.value = tripId
        viewModelScope.launch {
            repository.setActiveTrip(tripId, allTrips.map { it.id }).onFailure {
                _snackbarEvents.tryEmit(it.localizedMessage ?: "Could not set active trip.")
            }
        }
    }

    fun updateTripBudget(tripId: String, newBudget: Double, currency: CurrencyCode) {
        viewModelScope.launch {
            repository.updateTripBudget(tripId, newBudget, currency)
                .onSuccess { _snackbarEvents.tryEmit("Budget updated.") }
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to update budget.") }
        }
    }

    fun deleteTrip(tripId: String) {
        viewModelScope.launch {
            repository.deleteTrip(tripId)
                .onSuccess {
                    if (_selectedTripId.value == tripId) _selectedTripId.value = null
                    _snackbarEvents.tryEmit("Trip deleted.")
                }
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to delete trip.") }
        }
    }

    fun addStop(
        trip: Trip,
        dayNumber: Int,
        currentStopCountForDay: Int,
        title: String,
        category: StopCategory,
        timeSlot: String,
        notes: String?,
        estimatedCost: Double,
        lat: Double = trip.centerLat,
        lng: Double = trip.centerLng
    ) {
        viewModelScope.launch {
            repository.addStop(
                tripId = trip.id,
                dayNumber = dayNumber,
                orderIndex = currentStopCountForDay,
                title = title,
                category = category,
                timeSlot = timeSlot,
                notes = notes,
                estimatedCost = estimatedCost,
                latitude = lat,
                longitude = lng
            ).onSuccess {
                _snackbarEvents.tryEmit("Added \"$title\" to Day $dayNumber")
            }.onFailure {
                _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to add stop.")
            }
        }
    }

    fun updateStop(
        tripId: String,
        stopId: String,
        dayNumber: Int,
        title: String,
        category: StopCategory,
        timeSlot: String,
        notes: String?,
        estimatedCost: Double
    ) {
        viewModelScope.launch {
            repository.updateStop(tripId, stopId, dayNumber, title, category, timeSlot, notes, estimatedCost)
                .onSuccess { _snackbarEvents.tryEmit("Stop updated.") }
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to update stop.") }
        }
    }

    fun toggleStopCompleted(tripId: String, stop: ItineraryStop) {
        viewModelScope.launch {
            repository.toggleStopCompleted(tripId, stop.id, !stop.completed)
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to update status.") }
        }
    }

    fun moveStop(tripId: String, stopsInDay: List<ItineraryStop>, index: Int, direction: Int) {
        val targetIndex = index + direction
        if (targetIndex !in stopsInDay.indices) return
        viewModelScope.launch {
            repository.swapStopOrder(tripId, stopsInDay[index], stopsInDay[targetIndex])
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to reorder stop.") }
        }
    }

    fun deleteStop(tripId: String, stopId: String) {
        viewModelScope.launch {
            repository.deleteStop(tripId, stopId)
                .onSuccess { _snackbarEvents.tryEmit("Stop removed.") }
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to delete stop.") }
        }
    }

    fun addExpense(
        tripId: String,
        title: String,
        category: ExpenseCategory,
        amount: Double,
        currency: CurrencyCode,
        dateLabel: String
    ) {
        viewModelScope.launch {
            repository.addExpense(tripId, title, category, amount, currency, dateLabel)
                .onSuccess { _snackbarEvents.tryEmit("Logged expense \"$title\".") }
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to log expense.") }
        }
    }

    fun deleteExpense(tripId: String, expenseId: String) {
        viewModelScope.launch {
            repository.deleteExpense(tripId, expenseId)
                .onSuccess { _snackbarEvents.tryEmit("Expense removed.") }
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to delete expense.") }
        }
    }

    fun toggleSavePlace(place: RecommendedPlace, currentlySaved: Boolean) {
        viewModelScope.launch {
            val res = if (currentlySaved) repository.removeSavedPlace(place.id)
            else repository.savePlace(place)
            res.onSuccess {
                _snackbarEvents.tryEmit(if (currentlySaved) "Removed from saved places." else "Saved ${place.name}!")
            }.onFailure {
                _snackbarEvents.tryEmit(it.localizedMessage ?: "Could not update saved places.")
            }
        }
    }

    fun removeSavedPlaceById(placeId: String) {
        viewModelScope.launch {
            repository.removeSavedPlace(placeId)
                .onSuccess { _snackbarEvents.tryEmit("Removed saved place.") }
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Could not remove place.") }
        }
    }

    fun generateAiTripPreview(prompt: String) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _isGeneratingPlan.value = true
            geminiService.generateStructuredItinerary(prompt)
                .onSuccess { plan ->
                    _pendingAiPlan.value = plan
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Could not generate itinerary.")
                }
            _isGeneratingPlan.value = false
        }
    }

    fun dismissPendingAiPlan() {
        _pendingAiPlan.value = null
    }

    fun saveSuggestedItinerary(
        itinerary: SuggestedItinerary,
        currency: CurrencyCode = preferredCurrency.value,
        startDate: String = "Day 1",
        endDate: String = "Day ${itinerary.daysCount}",
        travelersCount: Int = 2,
        onSaved: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveGeneratedTrip(itinerary, currency, startDate, endDate, travelersCount)
                .onSuccess { tripId ->
                    _selectedTripId.value = tripId
                    _pendingAiPlan.value = null
                    _snackbarEvents.tryEmit("Saved \"${itinerary.title}\" with ${itinerary.stops.size} stops!")
                    onSaved(tripId)
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to save itinerary.")
                }
        }
    }

    fun addDestinationQuickTrip(place: RecommendedPlace, currency: CurrencyCode) {
        val itinerary = SuggestedItinerary(
            title = "${place.city} Escape",
            destination = "${place.city}, ${place.state}",
            centerLat = place.latitude,
            centerLng = place.longitude,
            daysCount = 2,
            estimatedBudgetInr = place.estimatedCostInr,
            coverTheme = place.coverTheme,
            summary = place.description,
            stops = place.sampleHighlights.mapIndexed { idx, highlight ->
                val day = (idx / 2) + 1
                val offset = (idx - 1) * 0.008
                SuggestedStop(
                    dayNumber = day,
                    title = highlight,
                    category = if (highlight.contains("Cafe", true) || highlight.contains("Lunch", true) || highlight.contains("Seafood", true) || highlight.contains("Bakery", true)) {
                        StopCategory.FOOD
                    } else {
                        StopCategory.ATTRACTION
                    },
                    timeSlot = if (idx % 2 == 0) "10:00 AM" else "04:00 PM",
                    notes = place.description,
                    estimatedCostInr = (place.estimatedCostInr / (place.sampleHighlights.size + 2)).coerceAtLeast(300.0),
                    latitude = place.latitude + offset,
                    longitude = place.longitude + offset
                )
            }
        )
        saveSuggestedItinerary(itinerary, currency = currency)
    }

    fun notifyMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }
}
