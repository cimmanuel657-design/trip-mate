package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CurrencyCode(val symbol: String, val label: String, val ratePerInr: Double) {
    INR("₹", "Indian Rupee", 1.0),
    USD("$", "US Dollar", 0.0119),
    EUR("€", "Euro", 0.0110),
    GBP("£", "British Pound", 0.0094),
    AED("AED ", "UAE Dirham", 0.0437),
    SGD("S$", "Singapore Dollar", 0.0160),
    JPY("¥", "Japanese Yen", 1.82),
    THB("฿", "Thai Baht", 0.41);

    companion object {
        fun safeParse(raw: String?): CurrencyCode =
            entries.firstOrNull { it.name == raw } ?: INR
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun safeParse(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class CoverTheme(val label: String) {
    COAST("Coast"),
    HERITAGE("Heritage"),
    MOUNTAIN("Mountain");

    companion object {
        fun safeParse(raw: String?): CoverTheme =
            entries.firstOrNull { it.name == raw } ?: COAST
    }
}

enum class StopCategory(val label: String) {
    ATTRACTION("Place"),
    FOOD("Food"),
    STAY("Stay"),
    TRANSIT("Transit"),
    ACTIVITY("Activity");

    companion object {
        fun safeParse(raw: String?): StopCategory =
            entries.firstOrNull { it.name == raw } ?: ATTRACTION
    }
}

enum class ExpenseCategory(val label: String) {
    STAY("Stay"),
    FOOD("Food"),
    TRANSPORT("Transport"),
    ACTIVITIES("Activities"),
    SHOPPING("Shopping"),
    OTHER("Other");

    companion object {
        fun safeParse(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class PlaceCategory(val label: String) {
    ATTRACTION("Attraction"),
    FOOD("Food"),
    STAY("Stay"),
    ACTIVITY("Activity"),
    NATURE("Nature"),
    HERITAGE("Heritage");

    companion object {
        fun safeParse(raw: String?): PlaceCategory =
            entries.firstOrNull { it.name == raw } ?: ATTRACTION
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val preferredCurrency: String = CurrencyCode.INR.name,
    val themeMode: String = ThemeMode.SYSTEM.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Trip(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val destination: String = "",
    val centerLat: Double = 15.2993,
    val centerLng: Double = 74.1240,
    val startDate: String = "",
    val endDate: String = "",
    val travelersCount: Long = 1L,
    val totalBudget: Double = 0.0,
    val currency: String = CurrencyCode.INR.name,
    val coverTheme: String = CoverTheme.COAST.name,
    val activeFlag: Boolean = false,
    val summary: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ItineraryStop(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tripId: String = "",
    val dayNumber: Long = 1L,
    val orderIndex: Long = 0L,
    val title: String = "",
    val category: String = StopCategory.ATTRACTION.name,
    val timeSlot: String = "10:00",
    val notes: String? = null,
    val estimatedCost: Double = 0.0,
    val latitude: Double = 15.2993,
    val longitude: Double = 74.1240,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BudgetExpense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tripId: String = "",
    val title: String = "",
    val category: String = ExpenseCategory.OTHER.name,
    val amount: Double = 0.0,
    val currency: String = CurrencyCode.INR.name,
    val dateLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedPlace(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val city: String = "",
    val category: String = PlaceCategory.ATTRACTION.name,
    val rating: Double = 4.5,
    val description: String = "",
    val estimatedCostInr: Double = 0.0,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val coverTheme: String = CoverTheme.COAST.name,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val suggestedPlanTitle: String? = null,
    val savedTripId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class RecommendedPlace(
    val id: String,
    val name: String,
    val city: String,
    val state: String,
    val category: PlaceCategory,
    val rating: Double,
    val description: String,
    val bestSeason: String,
    val estimatedCostInr: Double,
    val latitude: Double,
    val longitude: Double,
    val coverTheme: CoverTheme,
    val sampleHighlights: List<String>
)

data class NearbyHotel(
    val id: String,
    val name: String,
    val typeLabel: String,
    val city: String,
    val distanceKm: Double,
    val estimatedNightlyInr: Double,
    val rating: Double,
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val source: String
)

data class BookingPlatformLink(
    val name: String,
    val url: String,
    val tag: String
)

data class OfflineMapPack(
    val id: String,
    val regionName: String,
    val tripId: String?,
    val north: Double,
    val south: Double,
    val east: Double,
    val west: Double,
    val minZoom: Int,
    val maxZoom: Int,
    val cachedTileCount: Int,
    val estimatedSizeMb: Double,
    val downloadedAtLabel: String
)

data class SuggestedStop(
    val dayNumber: Int,
    val title: String,
    val category: StopCategory,
    val timeSlot: String,
    val notes: String,
    val estimatedCostInr: Double,
    val latitude: Double,
    val longitude: Double
)

data class SuggestedItinerary(
    val title: String,
    val destination: String,
    val centerLat: Double,
    val centerLng: Double,
    val daysCount: Int,
    val estimatedBudgetInr: Double,
    val coverTheme: CoverTheme,
    val summary: String,
    val stops: List<SuggestedStop>
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(val text: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}
