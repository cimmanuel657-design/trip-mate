package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiStreamState
import com.example.data.ChatMessage
import com.example.data.CurrencyCode
import com.example.data.GeminiAssistantService
import com.example.data.SuggestedItinerary
import com.example.data.TripMateRepository
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AssistantViewModel(
    private val repository: TripMateRepository,
    private val geminiService: GeminiAssistantService
) : ViewModel() {

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = repository.observeChatMessages()
        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(root.localizedMessage ?: "Failed to load chat history."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _streamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val streamState: StateFlow<AiStreamState> = _streamState.asStateFlow()

    private val _latestSuggestedPlan = MutableStateFlow<Pair<String?, SuggestedItinerary>?>(null)
    val latestSuggestedPlan: StateFlow<Pair<String?, SuggestedItinerary>?> = _latestSuggestedPlan.asStateFlow()

    private val _isBuildingPlan = MutableStateFlow(false)
    val isBuildingPlan: StateFlow<Boolean> = _isBuildingPlan.asStateFlow()

    private val _lastSpokenReply = MutableStateFlow<String?>(null)
    val lastSpokenReply: StateFlow<String?> = _lastSpokenReply.asStateFlow()

    fun sendMessage(
        userPrompt: String,
        activeTripContext: String?,
        currency: CurrencyCode,
        fromVoice: Boolean = false,
        onSpeakReply: (String) -> Unit = {}
    ) {
        val trimmed = userPrompt.trim()
        if (trimmed.isEmpty() || _streamState.value is AiStreamState.Loading || _streamState.value is AiStreamState.Streaming) {
            return
        }

        val currentHistory = (messagesState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            _streamState.value = AiStreamState.Loading
            repository.addChatMessage(role = "user", text = trimmed)

            val chatResult = geminiService.streamChatReply(
                historyMessages = currentHistory,
                userPrompt = trimmed,
                activeTripContext = activeTripContext,
                currency = currency,
                onChunk = { accumulated ->
                    _streamState.value = AiStreamState.Streaming(accumulated)
                }
            )

            chatResult.onSuccess { reply ->
                var planTitle: String? = null
                var generatedPlan: SuggestedItinerary? = null
                if (geminiService.looksLikeItineraryRequest(trimmed)) {
                    _isBuildingPlan.value = true
                    geminiService.generateStructuredItinerary(trimmed).onSuccess { plan ->
                        planTitle = plan.title
                        generatedPlan = plan
                    }
                    _isBuildingPlan.value = false
                }
                val savedMsgId = repository.addChatMessage(
                    role = "model",
                    text = reply,
                    suggestedPlanTitle = planTitle
                ).getOrNull()
                if (generatedPlan != null) {
                    _latestSuggestedPlan.value = savedMsgId to generatedPlan
                }
                _streamState.value = AiStreamState.Idle
                if (fromVoice) {
                    _lastSpokenReply.value = reply
                    onSpeakReply(reply)
                }
            }.onFailure { err ->
                _streamState.value = AiStreamState.Error(
                    err.localizedMessage ?: "Unable to reach Trip Mate AI. Please check your connection."
                )
            }
        }
    }

    fun generatePlanDirectly(prompt: String, onSpeakReply: (String) -> Unit = {}) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            _isBuildingPlan.value = true
            _streamState.value = AiStreamState.Loading
            repository.addChatMessage("user", "Create itinerary: $trimmed")
            geminiService.generateStructuredItinerary(trimmed)
                .onSuccess { plan ->
                    val summary = "Built \"${plan.title}\" — ${plan.daysCount} days with ${plan.stops.size} curated stops. Review the card below and tap Save Trip to add it to your Trips and Offline Map."
                    val msgId = repository.addChatMessage("model", summary, suggestedPlanTitle = plan.title).getOrNull()
                    _latestSuggestedPlan.value = msgId to plan
                    _streamState.value = AiStreamState.Idle
                    onSpeakReply(summary)
                }
                .onFailure { err ->
                    _streamState.value = AiStreamState.Error(
                        err.localizedMessage ?: "Failed to build structured itinerary."
                    )
                }
            _isBuildingPlan.value = false
        }
    }

    fun markPlanSaved(tripId: String) {
        val msgId = _latestSuggestedPlan.value?.first
        _latestSuggestedPlan.value = null
        if (!msgId.isNullOrBlank()) {
            viewModelScope.launch {
                repository.markChatMessageTripSaved(msgId, tripId)
            }
        }
    }

    fun clearPlanPreview() {
        _latestSuggestedPlan.value = null
    }

    fun dismissError() {
        _streamState.value = AiStreamState.Idle
    }
}
