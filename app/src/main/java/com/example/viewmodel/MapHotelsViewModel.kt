package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.HotelDiscoveryService
import com.example.data.NearbyHotel
import com.example.data.OfflineMapPack
import com.example.data.PreferencesStore
import com.example.data.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MapHotelsViewModel(
    private val hotelService: HotelDiscoveryService,
    private val preferencesStore: PreferencesStore
) : ViewModel() {

    private val _hotelsState = MutableStateFlow<UiState<List<NearbyHotel>>>(UiState.Success(emptyList()))
    val hotelsState: StateFlow<UiState<List<NearbyHotel>>> = _hotelsState.asStateFlow()

    private val _hasSearchedHotels = MutableStateFlow(false)
    val hasSearchedHotels: StateFlow<Boolean> = _hasSearchedHotels.asStateFlow()

    private val _mapCacheStatus = MutableStateFlow<String?>(null)
    val mapCacheStatus: StateFlow<String?> = _mapCacheStatus.asStateFlow()

    private val _isCachingMap = MutableStateFlow(false)
    val isCachingMap: StateFlow<Boolean> = _isCachingMap.asStateFlow()

    val offlineOnlyMap: StateFlow<Boolean> = preferencesStore.offlineOnlyMap
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val offlineMapPacks: StateFlow<List<OfflineMapPack>> = preferencesStore.offlineMapPacks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun setOfflineOnly(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setOfflineOnlyMap(enabled)
        }
    }

    fun searchHotelsNear(lat: Double, lng: Double, cityLabel: String) {
        viewModelScope.launch {
            _hasSearchedHotels.value = true
            _hotelsState.value = UiState.Loading
            hotelService.findNearbyHotels(lat, lng, cityLabel)
                .onSuccess { hotels ->
                    _hotelsState.value = UiState.Success(hotels)
                }
                .onFailure { err ->
                    _hotelsState.value = UiState.Error(
                        err.localizedMessage ?: "Unable to fetch nearby hotels. Check internet connection."
                    )
                }
        }
    }

    fun setCachingState(caching: Boolean, message: String?) {
        _isCachingMap.value = caching
        _mapCacheStatus.value = message
    }

    fun recordOfflinePack(
        regionName: String,
        tripId: String?,
        north: Double,
        south: Double,
        east: Double,
        west: Double,
        minZoom: Int,
        maxZoom: Int,
        tileCount: Int
    ) {
        viewModelScope.launch {
            val stamp = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date())
            val sizeMb = ((tileCount * 18.0) / 1024.0).coerceAtLeast(0.2)
            val pack = OfflineMapPack(
                id = "${regionName.lowercase().replace(Regex("[^a-z0-9]"), "_")}_${minZoom}_$maxZoom",
                regionName = regionName,
                tripId = tripId,
                north = north,
                south = south,
                east = east,
                west = west,
                minZoom = minZoom,
                maxZoom = maxZoom,
                cachedTileCount = tileCount,
                estimatedSizeMb = sizeMb,
                downloadedAtLabel = stamp
            )
            preferencesStore.saveMapPack(pack)
            _isCachingMap.value = false
            _mapCacheStatus.value = "Saved $tileCount tiles for $regionName offline!"
        }
    }

    fun removeOfflinePack(packId: String) {
        viewModelScope.launch {
            preferencesStore.removeMapPack(packId)
        }
    }

    fun clearAllOfflinePacks() {
        viewModelScope.launch {
            preferencesStore.clearAllMapPacks()
            _mapCacheStatus.value = "Offline map cache cleared."
        }
    }

    fun clearCacheStatus() {
        _mapCacheStatus.value = null
    }
}
