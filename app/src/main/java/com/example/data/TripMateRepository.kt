package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TripMateRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access Trip Mate data.")

    private fun <T> Flow<T>.handleListenerErrors(uid: String, path: String): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, OperationType.LIST, path)
        }
        throw error
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to (user.displayName?.takeIf { it.isNotBlank() } ?: "Explorer").take(100),
                    "email" to user.email?.take(150),
                    "photoUrl" to user.photoUrl?.toString()?.take(500),
                    "preferredCurrency" to CurrencyCode.INR.name,
                    "themeMode" to ThemeMode.SYSTEM.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenerErrors(uid, path)
        )
    }

    suspend fun updatePreferences(currency: CurrencyCode? = null, themeMode: ThemeMode? = null): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (currency != null) updates["preferredCurrency"] = currency.name
            if (themeMode != null) updates["themeMode"] = themeMode.name
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeTrips(): Flow<List<Trip>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/trips"
        emitAll(
            db.collection("users").document(uid).collection("trips")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Trip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<Trip> { it.activeFlag }.thenByDescending { it.createdAt?.seconds ?: 0L })
                }
                .handleListenerErrors(uid, path)
        )
    }

    suspend fun createTrip(
        title: String,
        destination: String,
        centerLat: Double,
        centerLng: Double,
        startDate: String,
        endDate: String,
        travelersCount: Int,
        totalBudget: Double,
        currency: CurrencyCode,
        coverTheme: CoverTheme,
        summary: String?,
        setActive: Boolean = true
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/trips"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            val cleanDest = destination.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Trip title is required." }
            require(cleanDest.isNotEmpty()) { "Destination is required." }
            val ref = db.collection("users").document(uid).collection("trips").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "destination" to cleanDest,
                "centerLat" to centerLat.coerceIn(-90.0, 90.0),
                "centerLng" to centerLng.coerceIn(-180.0, 180.0),
                "startDate" to startDate.trim().ifBlank { "Flexible" }.take(30),
                "endDate" to endDate.trim().ifBlank { "Flexible" }.take(30),
                "travelersCount" to travelersCount.coerceIn(1, 50),
                "totalBudget" to totalBudget.coerceIn(0.0, 100_000_000.0),
                "currency" to currency.name,
                "coverTheme" to coverTheme.name,
                "activeFlag" to setActive,
                "summary" to summary?.trim()?.take(500)?.ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveGeneratedTrip(
        itinerary: SuggestedItinerary,
        currency: CurrencyCode,
        startDate: String,
        endDate: String,
        travelersCount: Int
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val tripRef = db.collection("users").document(uid).collection("trips").document()
        return try {
            val budgetInCurrency = CurrencyFormatter.convert(itinerary.estimatedBudgetInr, CurrencyCode.INR, currency)
            val batch = db.batch()
            val tripPayload = mapOf(
                "userId" to uid,
                "title" to itinerary.title.trim().ifBlank { "${itinerary.destination} Trip" }.take(100),
                "destination" to itinerary.destination.trim().ifBlank { itinerary.title }.take(100),
                "centerLat" to itinerary.centerLat.coerceIn(-90.0, 90.0),
                "centerLng" to itinerary.centerLng.coerceIn(-180.0, 180.0),
                "startDate" to startDate.trim().ifBlank { "Day 1" }.take(30),
                "endDate" to endDate.trim().ifBlank { "Day ${itinerary.daysCount.coerceAtLeast(1)}" }.take(30),
                "travelersCount" to travelersCount.coerceIn(1, 50),
                "totalBudget" to budgetInCurrency.coerceIn(0.0, 100_000_000.0),
                "currency" to currency.name,
                "coverTheme" to itinerary.coverTheme.name,
                "activeFlag" to true,
                "summary" to itinerary.summary.trim().take(500).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(tripRef, tripPayload)

            itinerary.stops.take(40).forEachIndexed { idx, stop ->
                val stopRef = tripRef.collection("stops").document()
                val costInCurrency = CurrencyFormatter.convert(stop.estimatedCostInr, CurrencyCode.INR, currency)
                val stopPayload = mapOf(
                    "userId" to uid,
                    "tripId" to tripRef.id,
                    "dayNumber" to stop.dayNumber.coerceIn(1, 60),
                    "orderIndex" to idx.coerceIn(0, 500),
                    "title" to stop.title.trim().ifBlank { "Planned Stop" }.take(120),
                    "category" to stop.category.name,
                    "timeSlot" to stop.timeSlot.trim().take(40),
                    "notes" to stop.notes.trim().take(600).ifBlank { null },
                    "estimatedCost" to costInCurrency.coerceIn(0.0, 10_000_000.0),
                    "latitude" to stop.latitude.coerceIn(-90.0, 90.0),
                    "longitude" to stop.longitude.coerceIn(-180.0, 180.0),
                    "completed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(stopRef, stopPayload)
            }
            batch.commit().await()
            Result.success(tripRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, tripRef.path)
            Result.failure(e)
        }
    }

    suspend fun setActiveTrip(tripId: String, allTripIds: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val batch = db.batch()
            val col = db.collection("users").document(uid).collection("trips")
            allTripIds.forEach { id ->
                batch.update(
                    col.document(id),
                    mapOf("activeFlag" to (id == tripId), "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/trips/$tripId")
            Result.failure(e)
        }
    }

    suspend fun updateTripBudget(tripId: String, totalBudget: Double, currency: CurrencyCode): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/trips/$tripId"
        return try {
            db.document(path).update(
                mapOf(
                    "totalBudget" to totalBudget.coerceIn(0.0, 100_000_000.0),
                    "currency" to currency.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTrip(tripId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/trips/$tripId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeStops(tripId: String): Flow<List<ItineraryStop>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/trips/$tripId/stops"
        emitAll(
            db.collection("users").document(uid).collection("trips").document(tripId).collection("stops")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ItineraryStop::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<ItineraryStop> { it.dayNumber }.thenBy { it.orderIndex })
                }
                .handleListenerErrors(uid, path)
        )
    }

    suspend fun addStop(
        tripId: String,
        dayNumber: Int,
        orderIndex: Int,
        title: String,
        category: StopCategory,
        timeSlot: String,
        notes: String?,
        estimatedCost: Double,
        latitude: Double,
        longitude: Double
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/trips/$tripId/stops"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Stop title is required." }
            val ref = db.collection("users").document(uid).collection("trips").document(tripId).collection("stops").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "tripId" to tripId,
                "dayNumber" to dayNumber.coerceIn(1, 60),
                "orderIndex" to orderIndex.coerceIn(0, 500),
                "title" to cleanTitle,
                "category" to category.name,
                "timeSlot" to timeSlot.trim().take(40),
                "notes" to notes?.trim()?.take(600)?.ifBlank { null },
                "estimatedCost" to estimatedCost.coerceIn(0.0, 10_000_000.0),
                "latitude" to latitude.coerceIn(-90.0, 90.0),
                "longitude" to longitude.coerceIn(-180.0, 180.0),
                "completed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStopCompleted(tripId: String, stopId: String, completed: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/trips/$tripId/stops/$stopId"
        return try {
            db.document(path).update(
                mapOf("completed" to completed, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun swapStopOrder(tripId: String, first: ItineraryStop, second: ItineraryStop): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val col = db.collection("users").document(uid).collection("trips").document(tripId).collection("stops")
            val batch = db.batch()
            val now = FieldValue.serverTimestamp()
            batch.update(col.document(first.id), mapOf("orderIndex" to second.orderIndex, "updatedAt" to now))
            batch.update(col.document(second.id), mapOf("orderIndex" to first.orderIndex, "updatedAt" to now))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/trips/$tripId/stops")
            Result.failure(e)
        }
    }

    suspend fun updateStop(
        tripId: String,
        stopId: String,
        dayNumber: Int,
        title: String,
        category: StopCategory,
        timeSlot: String,
        notes: String?,
        estimatedCost: Double
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/trips/$tripId/stops/$stopId"
        return try {
            val updates = mutableMapOf<String, Any>(
                "dayNumber" to dayNumber.coerceIn(1, 60),
                "title" to title.trim().take(120),
                "category" to category.name,
                "timeSlot" to timeSlot.trim().take(40),
                "estimatedCost" to estimatedCost.coerceIn(0.0, 10_000_000.0),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!notes.isNullOrBlank()) updates["notes"] = notes.trim().take(600)
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStop(tripId: String, stopId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/trips/$tripId/stops/$stopId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeExpenses(tripId: String): Flow<List<BudgetExpense>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/trips/$tripId/expenses"
        emitAll(
            db.collection("users").document(uid).collection("trips").document(tripId).collection("expenses")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BudgetExpense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenerErrors(uid, path)
        )
    }

    suspend fun addExpense(
        tripId: String,
        title: String,
        category: ExpenseCategory,
        amount: Double,
        currency: CurrencyCode,
        dateLabel: String
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/trips/$tripId/expenses"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Expense title is required." }
            val ref = db.collection("users").document(uid).collection("trips").document(tripId).collection("expenses").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "tripId" to tripId,
                "title" to cleanTitle,
                "category" to category.name,
                "amount" to amount.coerceIn(0.0, 100_000_000.0),
                "currency" to currency.name,
                "dateLabel" to dateLabel.trim().ifBlank { "Today" }.take(40),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(tripId: String, expenseId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/trips/$tripId/expenses/$expenseId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeSavedPlaces(): Flow<List<SavedPlace>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/saved_places"
        emitAll(
            db.collection("users").document(uid).collection("saved_places")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedPlace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenerErrors(uid, path)
        )
    }

    suspend fun savePlace(place: RecommendedPlace): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeDocId = place.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)
        val path = "users/$uid/saved_places/$safeDocId"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "name" to place.name.take(120),
                "city" to place.city.take(80),
                "category" to place.category.name,
                "rating" to place.rating.coerceIn(0.0, 5.0),
                "description" to place.description.take(500),
                "estimatedCostInr" to place.estimatedCostInr.coerceIn(0.0, 10_000_000.0),
                "latitude" to place.latitude.coerceIn(-90.0, 90.0),
                "longitude" to place.longitude.coerceIn(-180.0, 180.0),
                "coverTheme" to place.coverTheme.name,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeSavedPlace(placeId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeDocId = placeId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)
        val path = "users/$uid/saved_places/$safeDocId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeChatMessages(): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/chat_messages"
        emitAll(
            db.collection("users").document(uid).collection("chat_messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleListenerErrors(uid, path)
        )
    }

    suspend fun addChatMessage(role: String, text: String, suggestedPlanTitle: String? = null): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chat_messages"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("chat_messages").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "role" to if (role == "model") "model" else "user",
                "text" to text.trim().ifBlank { "…" }.take(12000),
                "suggestedPlanTitle" to suggestedPlanTitle?.trim()?.take(120)?.ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markChatMessageTripSaved(messageId: String, tripId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/chat_messages/$messageId"
        return try {
            db.document(path).update("savedTripId", tripId.take(128)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
