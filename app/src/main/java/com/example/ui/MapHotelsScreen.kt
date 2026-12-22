package com.example.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.CatalogData
import com.example.data.CurrencyCode
import com.example.data.ItineraryStop
import com.example.data.NearbyHotel
import com.example.data.Trip
import com.example.data.UiState
import com.example.ui.theme.PositiveTeal
import com.google.android.gms.location.LocationServices
import org.osmdroid.tileprovider.cachemanager.CacheManager
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

@SuppressLint("MissingPermission")
@Composable
fun MapHotelsScreen(
    activeTrip: Trip?,
    stops: List<ItineraryStop>,
    displayCurrency: CurrencyCode,
    offlineOnlyMap: Boolean,
    isCachingMap: Boolean,
    mapCacheStatus: String?,
    hotelsState: UiState<List<NearbyHotel>>,
    hasSearchedHotels: Boolean,
    initialSubTab: Int = 0,
    onOfflineOnlyChanged: (Boolean) -> Unit,
    onStartCachingRegion: (
        regionName: String,
        tripId: String?,
        north: Double,
        south: Double,
        east: Double,
        west: Double,
        tileCount: Int
    ) -> Unit,
    onCachingProgress: (Boolean, String?) -> Unit,
    onSearchHotels: (lat: Double, lng: Double, cityLabel: String) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var subTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab) }
    var selectedDayFilter by remember { mutableStateOf<Int?>(null) }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var userLocation by remember { mutableStateOf<GeoPoint?>(null) }
    var cacheProgress by remember { mutableStateOf(0f) }

    val centerLat = userLocation?.latitude ?: activeTrip?.centerLat ?: 15.2993
    val centerLng = userLocation?.longitude ?: activeTrip?.centerLng ?: 74.1240
    val cityLabel = activeTrip?.destination ?: if (userLocation != null) "Current Area" else "Goa, India"

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            try {
                val client = LocationServices.getFusedLocationProviderClient(context)
                client.lastLocation.addOnSuccessListener { loc ->
                    if (loc != null) {
                        val point = GeoPoint(loc.latitude, loc.longitude)
                        userLocation = point
                        mapViewRef?.controller?.animateTo(point, 13.5, 600L)
                        onSearchHotels(loc.latitude, loc.longitude, "Near You")
                    } else {
                        onNotify("GPS fix unavailable yet. Showing $cityLabel.")
                    }
                }.addOnFailureListener {
                    onNotify("Unable to read location. Showing $cityLabel.")
                }
            } catch (_: SecurityException) {
                onNotify("Location permission required for GPS.")
            }
        } else {
            onNotify("Location denied. Using trip destination center instead.")
        }
    }

    fun requestMyLocation() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            try {
                LocationServices.getFusedLocationProviderClient(context).lastLocation
                    .addOnSuccessListener { loc ->
                        if (loc != null) {
                            val point = GeoPoint(loc.latitude, loc.longitude)
                            userLocation = point
                            mapViewRef?.controller?.animateTo(point, 13.5, 600L)
                            onSearchHotels(loc.latitude, loc.longitude, "Near You")
                        } else {
                            onNotify("GPS location unavailable. Centered on $cityLabel.")
                        }
                    }
            } catch (_: SecurityException) {
                onNotify("Location permission not granted.")
            }
        } else {
            locationLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    fun openExternalUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        } catch (_: Exception) {
            onNotify("No browser available to open booking link.")
        }
    }

    fun cacheVisibleRegionOffline() {
        val map = mapViewRef ?: return
        val box = map.boundingBox
        val minZoom = 11
        val maxZoom = 14
        try {
            val cacheManager = CacheManager(map)
            val estimate = cacheManager.possibleTilesInArea(box, minZoom, maxZoom)
            if (estimate > 600) {
                onNotify("Zoom in slightly to keep offline pack compact ($estimate tiles).")
                return
            }
            onCachingProgress(true, "Caching $estimate map tiles for $cityLabel…")
            cacheProgress = 0.05f
            cacheManager.downloadAreaAsync(
                context,
                box,
                minZoom,
                maxZoom,
                object : CacheManager.CacheManagerCallback {
                    override fun onTaskComplete() {
                        cacheProgress = 1f
                        onStartCachingRegion(
                            cityLabel,
                            activeTrip?.id,
                            box.latNorth,
                            box.latSouth,
                            box.lonEast,
                            box.lonWest,
                            estimate.coerceAtLeast(1)
                        )
                    }

                    override fun updateProgress(progress: Int, currentZoomLevel: Int, zoomMin: Int, zoomMax: Int) {
                        val total = estimate.coerceAtLeast(1).toFloat()
                        cacheProgress = (progress / total).coerceIn(0.05f, 0.99f)
                    }

                    override fun downloadStarted() {
                        onCachingProgress(true, "Downloading offline tiles for $cityLabel…")
                    }

                    override fun setPossibleTilesInArea(total: Int) { }

                    override fun onTaskFailed(errors: Int) {
                        onCachingProgress(false, "Cached partial region ($errors tiles skipped).")
                    }
                }
            )
        } catch (e: Exception) {
            onCachingProgress(false, "Offline caching failed: ${e.localizedMessage ?: "error"}")
        }
    }

    val filteredStops = remember(stops, selectedDayFilter) {
        if (selectedDayFilter == null) stops else stops.filter { it.dayNumber.toInt() == selectedDayFilter }
    }
    val hotels = (hotelsState as? UiState.Success)?.data.orEmpty()
    val availableDays = remember(stops) { stops.map { it.dayNumber.toInt() }.distinct().sorted() }

    LaunchedEffect(subTab, activeTrip?.id) {
        if (subTab == 1 && !hasSearchedHotels) {
            onSearchHotels(centerLat, centerLng, cityLabel)
        }
    }

    DisposableEffect(lifecycleOwner, mapViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> mapViewRef?.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("map_hotels_screen")
    ) {
        // Header with Offline Switch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Map & Hotels", style = MaterialTheme.typography.headlineLarge)
                Text(
                    text = cityLabel,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (offlineOnlyMap) Icons.Rounded.CloudOff else Icons.Rounded.CloudDone,
                    contentDescription = null,
                    tint = if (offlineOnlyMap) MaterialTheme.colorScheme.secondary else PositiveTeal,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Offline", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.width(6.dp))
                Switch(
                    checked = offlineOnlyMap,
                    onCheckedChange = onOfflineOnlyChanged,
                    modifier = Modifier.testTag("offline_map_switch")
                )
            }
        }

        PrimaryTabRow(selectedTabIndex = subTab) {
            Tab(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                text = { Text("Offline Map") },
                icon = { Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                text = { Text("Nearby Hotels") },
                icon = { Icon(Icons.Rounded.Hotel, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }

        if (subTab == 0) {
            // Day Filter + Cache Action Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = selectedDayFilter == null,
                    onClick = { selectedDayFilter = null },
                    label = { Text("All Pins (${stops.size})") }
                )
                availableDays.forEach { day ->
                    FilterChip(
                        selected = selectedDayFilter == day,
                        onClick = { selectedDayFilter = day },
                        label = { Text("Day $day") }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                AndroidView(
                    factory = { ctx ->
                        MapView(ctx).apply {
                            setTileSource(TileSourceFactory.MAPNIK)
                            setMultiTouchControls(true)
                            setUseDataConnection(!offlineOnlyMap)
                            controller.setZoom(12.2)
                            controller.setCenter(GeoPoint(centerLat, centerLng))
                            mapViewRef = this
                        }
                    },
                    update = { map ->
                        map.setUseDataConnection(!offlineOnlyMap)
                        map.overlays.clear()

                        // Route polyline across filtered stops
                        if (filteredStops.size >= 2) {
                            val line = Polyline().apply {
                                outlinePaint.color = AndroidColor.parseColor("#0B4F6C")
                                outlinePaint.strokeWidth = 7f
                                setPoints(filteredStops.map { GeoPoint(it.latitude, it.longitude) })
                            }
                            map.overlays.add(line)
                        }

                        // Trip stop pins
                        filteredStops.forEachIndexed { idx, stop ->
                            val marker = Marker(map).apply {
                                position = GeoPoint(stop.latitude, stop.longitude)
                                title = "Day ${stop.dayNumber} · ${stop.title}"
                                snippet = "${stop.timeSlot} — ${stop.notes.orEmpty()}"
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            }
                            map.overlays.add(marker)
                        }

                        // Hotel pins
                        hotels.take(8).forEach { hotel ->
                            val marker = Marker(map).apply {
                                position = GeoPoint(hotel.latitude, hotel.longitude)
                                title = "Hotel: ${hotel.name}"
                                snippet = "${hotel.typeLabel} · ${hotel.address}"
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            }
                            map.overlays.add(marker)
                        }

                        // User GPS marker
                        userLocation?.let { loc ->
                            val me = Marker(map).apply {
                                position = loc
                                title = "You are here"
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            }
                            map.overlays.add(me)
                        }

                        map.invalidate()
                    },
                    modifier = Modifier.fillMaxSize().testTag("osm_map_view")
                )

                // Floating action controls on top-right
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 4.dp
                    ) {
                        IconButton(onClick = { requestMyLocation() }) {
                            Icon(
                                Icons.Rounded.MyLocation,
                                contentDescription = "Use my location",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 4.dp
                    ) {
                        IconButton(onClick = {
                            val target = if (filteredStops.isNotEmpty()) {
                                GeoPoint(filteredStops.first().latitude, filteredStops.first().longitude)
                            } else {
                                GeoPoint(centerLat, centerLng)
                            }
                            mapViewRef?.controller?.animateTo(target, 12.5, 500L)
                        }) {
                            Icon(
                                Icons.Rounded.Map,
                                contentDescription = "Center on trip",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                // Bottom offline cache control card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (offlineOnlyMap) "Offline Cache Mode Active" else "Save Map Area Offline",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = mapCacheStatus ?: "Viewed tiles cache automatically. Tap to pre-save this region.",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    maxLines = 2
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { cacheVisibleRegionOffline() },
                                enabled = !isCachingMap && !offlineOnlyMap,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("cache_map_offline_button")
                            ) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isCachingMap) "Saving…" else "Save")
                            }
                        }
                        if (isCachingMap) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { cacheProgress },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }
        } else {
            // Nearby Hotels & Booking Platforms List
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { requestMyLocation() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hotels_use_gps_button")
                        ) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Near Me")
                        }
                        OutlinedButton(
                            onClick = { onSearchHotels(centerLat, centerLng, cityLabel) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hotels_refresh_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Refresh Area")
                        }
                    }
                }

                // Direct city booking platform chips
                item {
                    Text(
                        text = "Compare Stays in $cityLabel",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CatalogData.cityBookingLinks(cityLabel).forEach { link ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable { openExternalUrl(link.url) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "${link.name} · ${link.tag}",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        Icons.Rounded.OpenInNew,
                                        contentDescription = "Open ${link.name}",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                when (hotelsState) {
                    is UiState.Loading -> item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator()
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Finding nearest hotels around $cityLabel…", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    is UiState.Error -> item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = hotelsState.message,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "You can still compare live rates directly using the booking platforms above.",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                    )
                                )
                            }
                        }
                    }
                    is UiState.Success -> {
                        if (hotelsState.data.isEmpty()) {
                            item {
                                EmptyStateView(
                                    icon = Icons.Rounded.Hotel,
                                    title = "No hotels loaded yet",
                                    subtitle = "Tap Near Me or Refresh Area to discover accommodations near $cityLabel.",
                                    actionLabel = "Search Hotels",
                                    onAction = { onSearchHotels(centerLat, centerLng, cityLabel) }
                                )
                            }
                        } else {
                            items(hotelsState.data, key = { it.id }) { hotel ->
                                HotelBookingCard(
                                    hotel = hotel,
                                    displayCurrency = displayCurrency,
                                    onOpenUrl = { openExternalUrl(it) },
                                    onPinOnMap = {
                                        subTab = 0
                                        mapViewRef?.controller?.animateTo(
                                            GeoPoint(hotel.latitude, hotel.longitude),
                                            15.0,
                                            500L
                                        )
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
