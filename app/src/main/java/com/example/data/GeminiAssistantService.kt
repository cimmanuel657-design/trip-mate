package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val AI_TAG = "TripMateAI"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiAssistantService {

    private val chatSystemInstruction = content {
        text(
            "You are Trip Mate, a friendly, practical AI travel planner and voice assistant. " +
                "Help users choose destinations, best places to visit, local food, transport, safety tips, " +
                "hotel area suggestions, and realistic budgets. Default currency is Indian Rupees (INR / ₹) " +
                "unless the user specifies another currency. Keep replies concise, well-structured, and easy " +
                "to scan or listen to aloud. Avoid excessive markdown symbols."
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = chatSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val itinerarySchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short trip title, e.g. 3-Day Goa Coastal Escape"),
            "destination" to Schema.string(description = "City and country/state name"),
            "centerLat" to Schema.double(description = "Approximate latitude of destination center"),
            "centerLng" to Schema.double(description = "Approximate longitude of destination center"),
            "daysCount" to Schema.integer(description = "Number of days in itinerary (1 to 10)"),
            "estimatedBudgetInr" to Schema.double(description = "Total estimated budget in Indian Rupees INR"),
            "coverTheme" to Schema.enumeration(
                values = listOf("COAST", "HERITAGE", "MOUNTAIN"),
                description = "Visual theme best matching the destination"
            ),
            "summary" to Schema.string(description = "1-2 sentence overview of the trip"),
            "stops" to Schema.array(
                description = "Ordered itinerary stops across all days (max 24 stops)",
                items = Schema.obj(
                    properties = mapOf(
                        "dayNumber" to Schema.integer(description = "1-based day index"),
                        "title" to Schema.string(description = "Name of place, meal, stay, or activity"),
                        "category" to Schema.enumeration(
                            values = listOf("ATTRACTION", "FOOD", "STAY", "TRANSIT", "ACTIVITY")
                        ),
                        "timeSlot" to Schema.string(description = "24h or short time like 09:30 AM"),
                        "notes" to Schema.string(description = "Concise practical tip for this stop"),
                        "estimatedCostInr" to Schema.double(description = "Estimated cost in INR"),
                        "latitude" to Schema.double(description = "Latitude of this place"),
                        "longitude" to Schema.double(description = "Longitude of this place")
                    )
                )
            )
        )
    )

    private fun createItineraryModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "You are Trip Mate itinerary architect. Produce realistic geographic coordinates, " +
                        "practical daily pacing, and realistic Indian Rupee (INR) cost estimates. " +
                        "Include 3 to 5 stops per day."
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = itinerarySchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryItineraryModel by lazy {
        createItineraryModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackItineraryModel by lazy {
        createItineraryModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out; falling back to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(AI_TAG, "Primary model hit transient error; falling back to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatReply(
        historyMessages: List<ChatMessage>,
        userPrompt: String,
        activeTripContext: String?,
        currency: CurrencyCode,
        onChunk: (String) -> Unit
    ): Result<String> {
        return try {
            val history: List<Content> = historyMessages.takeLast(12).map { msg ->
                content(if (msg.role == "model") "model" else "user") {
                    text(msg.text)
                }
            }
            val contextualPrompt = buildString {
                if (!activeTripContext.isNullOrBlank()) {
                    append("[User active trip context: ").append(activeTripContext).append("] ")
                }
                append("[Preferred display currency: ").append(currency.name).append(" (").append(currency.symbol.trim()).append(")] ")
                append(userPrompt.trim())
            }
            val fullText = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                val chat = model.startChat(history = history)
                val buffer = StringBuilder()
                chat.sendMessageStream(contextualPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onChunk(buffer.toString())
                    }
                }
                buffer.toString()
            }
            if (fullText.isBlank()) {
                Result.failure(IllegalStateException("Trip Mate returned an empty reply. Please try again."))
            } else {
                Result.success(fullText)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Chat timed out after fallback", e)
            Result.failure(IllegalStateException("Assistant timed out. Please check connection and retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Chat generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateStructuredItinerary(prompt: String): Result<SuggestedItinerary> {
        return try {
            val jsonRaw = runWithFallback(primaryItineraryModel, fallbackItineraryModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(
                    "Build a practical, accurate travel itinerary for: $prompt"
                ).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }
            if (jsonRaw.isBlank()) {
                return Result.failure(IllegalStateException("Assistant returned an empty itinerary."))
            }
            Result.success(parseItinerary(jsonRaw))
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Itinerary generation timed out", e)
            Result.failure(IllegalStateException("Itinerary generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Itinerary generation failed", e)
            Result.failure(e)
        }
    }

    private fun parseItinerary(rawJson: String): SuggestedItinerary {
        val obj = JSONObject(rawJson)
        val stopsArr = obj.optJSONArray("stops")
        val stops = if (stopsArr != null) {
            (0 until stopsArr.length()).mapNotNull { i ->
                val s = stopsArr.optJSONObject(i) ?: return@mapNotNull null
                SuggestedStop(
                    dayNumber = s.optInt("dayNumber", 1).coerceIn(1, 30),
                    title = s.optString("title", "Stop").take(120),
                    category = StopCategory.safeParse(s.optString("category")),
                    timeSlot = s.optString("timeSlot", "10:00 AM").take(40),
                    notes = s.optString("notes", "").take(500),
                    estimatedCostInr = s.optDouble("estimatedCostInr", 0.0).coerceAtLeast(0.0),
                    latitude = s.optDouble("latitude", obj.optDouble("centerLat", 15.2993)),
                    longitude = s.optDouble("longitude", obj.optDouble("centerLng", 74.1240))
                )
            }
        } else {
            emptyList()
        }

        return SuggestedItinerary(
            title = obj.optString("title", "Trip Mate Itinerary").take(100),
            destination = obj.optString("destination", "India").take(100),
            centerLat = obj.optDouble("centerLat", 15.2993),
            centerLng = obj.optDouble("centerLng", 74.1240),
            daysCount = obj.optInt("daysCount", 3).coerceIn(1, 14),
            estimatedBudgetInr = obj.optDouble("estimatedBudgetInr", 20000.0).coerceAtLeast(0.0),
            coverTheme = CoverTheme.safeParse(obj.optString("coverTheme")),
            summary = obj.optString("summary", "Curated day-by-day plan by Trip Mate.").take(500),
            stops = stops
        )
    }

    fun looksLikeItineraryRequest(text: String): Boolean {
        val lower = text.lowercase()
        val keywords = listOf("plan a ", "itinerary", "trip to ", "day trip", "days in ", "day ", "weekend getaway", "schedule for")
        return keywords.any { it in lower } && (lower.contains("day") || lower.contains("itinerary") || lower.contains("plan"))
    }
}
