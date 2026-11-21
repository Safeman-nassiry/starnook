package com.starnook.app.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.starnook.app.data.seed.SeedDataLoader
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.ThemeMode
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.components.PersonalScoreBadge
import com.starnook.app.ui.components.PlaceArtworkBanner
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import kotlin.math.hypot

private const val PLACES_SOURCE_ID = "starnook-places-source"
private const val PLACES_LAYER_ID = "starnook-places-layer"

private enum class MapFilter(val label: String) {
    ALL("All"),
    WANT_TO_TRY("Want to Try"),
    VISITED("Visited"),
}

@Composable
fun MapScreen(
    state: StarNookUiState,
    onOpenPlace: (String) -> Unit,
    onToggleSave: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val darkTheme = when (state.preferences.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    var mapFilter by remember { mutableStateOf(MapFilter.ALL) }
    var selectedCity by remember { mutableStateOf(state.preferences.homeCity) }
    var selectedPlaceId by remember { mutableStateOf<String?>(null) }
    var mapLoadFailed by remember { mutableStateOf(false) }
    var retryCounter by remember { mutableIntStateOf(0) }
    var locationDeniedHint by remember { mutableStateOf(false) }

    val visitedPlaceIds = remember(state.visits) { state.visits.map { it.placeId }.toSet() }
    val filteredPlaces = remember(state.places, mapFilter, state.savedPlaceIds, visitedPlaceIds) {
        when (mapFilter) {
            MapFilter.ALL -> state.places
            MapFilter.WANT_TO_TRY -> state.places.filter { it.id in state.savedPlaceIds }
            MapFilter.VISITED -> state.places.filter { it.id in visitedPlaceIds }
        }
    }

    var mapInstance by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            locationDeniedHint = false
            centerOnApproximateLocation(context, mapInstance)
        } else {
            locationDeniedHint = true
        }
    }

    val mapView = remember {
        MapView(context).apply { onCreate(null) }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Load or reload MapLibre style when theme or retry changes
    val styleUrl = if (darkTheme) {
        "https://tiles.openfreemap.org/styles/dark"
    } else {
        "https://tiles.openfreemap.org/styles/bright"
    }

    LaunchedEffect(styleUrl, retryCounter) {
        mapLoadFailed = false
        mapView.addOnDidFailLoadingMapListener {
            mapLoadFailed = true
        }
        mapView.getMapAsync { map ->
            mapInstance = map
            map.uiSettings.isLogoEnabled = false
            map.uiSettings.isAttributionEnabled = false
            val cityPreset = SeedDataLoader.moroccoCities.firstOrNull {
                it.name.equals(selectedCity, ignoreCase = true)
            } ?: SeedDataLoader.moroccoCities.first()
            map.moveCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(cityPreset.latitude, cityPreset.longitude),
                    12.5,
                ),
            )
            map.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
                loadedStyle = style
                syncPlacesLayer(style, filteredPlaces, state.savedPlaceIds, visitedPlaceIds)
            }
            map.addOnMapClickListener { clickedLatLng ->
                val nearest = findNearestPlace(clickedLatLng, filteredPlaces)
                if (nearest != null) {
                    selectedPlaceId = nearest.id
                    true
                } else {
                    selectedPlaceId = null
                    false
                }
            }
        }
    }

    LaunchedEffect(loadedStyle, filteredPlaces, state.savedPlaceIds, visitedPlaceIds) {
        loadedStyle?.let { style ->
            syncPlacesLayer(style, filteredPlaces, state.savedPlaceIds, visitedPlaceIds)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (mapLoadFailed) {
            // Graceful offline fallback list
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(top = 112.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.CloudOff, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Map tiles unavailable offline", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Browse your filtered places below or retry when connected.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { retryCounter++ }) {
                            Text("Retry")
                        }
                    }
                }
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filteredPlaces, key = { it.id }) { place ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenPlace(place.id) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PlaceArtworkBanner(
                                    place = place,
                                    userPhotoPath = null,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(place.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${place.category.displayName} · ${place.locationLabel()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            AndroidView(
                factory = { mapView },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Top filter & city chips overlay
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = 10.dp),
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(MapFilter.entries) { filter ->
                    FilterChip(
                        selected = mapFilter == filter,
                        onClick = {
                            mapFilter = filter
                            selectedPlaceId = null
                        },
                        label = { Text(filter.label) },
                    )
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(SeedDataLoader.moroccoCities) { city ->
                    FilterChip(
                        selected = selectedCity.equals(city.name, ignoreCase = true),
                        onClick = {
                            selectedCity = city.name
                            mapInstance?.animateCamera(
                                CameraUpdateFactory.newLatLngZoom(
                                    LatLng(city.latitude, city.longitude),
                                    12.5,
                                ),
                            )
                        },
                        label = { Text(city.name) },
                    )
                }
            }

            if (locationDeniedHint) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Location off — pick any city chip above to explore.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { locationDeniedHint = false }) {
                            Text("OK")
                        }
                    }
                }
            }
        }

        // Bottom overlay: OSM Attribution + Location FAB + Selected Place preview card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                ) {
                    Text(
                        text = "© OpenStreetMap contributors · OpenFreeMap",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                if (!mapLoadFailed) {
                    SmallFloatingActionButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                centerOnApproximateLocation(context, mapInstance)
                            } else {
                                permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            }
                        },
                    ) {
                        Icon(Icons.Outlined.MyLocation, contentDescription = "Center on approximate location")
                    }
                }
            }

            val selectedPlace = selectedPlaceId?.let { state.placesById[it] }
            if (selectedPlace != null) {
                val placeState = state.stateFor(selectedPlace)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onOpenPlace(selectedPlace.id) },
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlaceArtworkBanner(
                            place = selectedPlace,
                            userPhotoPath = placeState.primaryPhotoPath,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(selectedPlace.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${selectedPlace.category.displayName} · ${selectedPlace.locationLabel()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                placeState.latestVisit?.personalScore?.let {
                                    PersonalScoreBadge(score = it, tier = placeState.latestVisit.tier)
                                }
                                Text(
                                    "Tap to open details",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        IconButton(onClick = { onToggleSave(selectedPlace.id) }) {
                            Icon(
                                imageVector = if (placeState.isWantToTry) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Toggle Want to Try",
                                tint = if (placeState.isWantToTry) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun syncPlacesLayer(
    style: Style,
    places: List<Place>,
    savedIds: Set<String>,
    visitedIds: Set<String>,
) {
    val featuresJson = places.joinToString(separator = ",") { place ->
        val pinColor = when {
            place.id in visitedIds -> "#3E6B52"
            place.id in savedIds -> "#C85A32"
            else -> "#D98A2B"
        }
        """{"type":"Feature","geometry":{"type":"Point","coordinates":[${place.longitude},${place.latitude}]},"properties":{"id":"${place.id}","color":"$pinColor"}}"""
    }
    val geoJson = """{"type":"FeatureCollection","features":[$featuresJson]}"""

    val existingSource = style.getSourceAs<GeoJsonSource>(PLACES_SOURCE_ID)
    if (existingSource != null) {
        existingSource.setGeoJson(geoJson)
    } else {
        style.addSource(GeoJsonSource(PLACES_SOURCE_ID, geoJson))
    }

    if (style.getLayer(PLACES_LAYER_ID) == null) {
        val layer = CircleLayer(PLACES_LAYER_ID, PLACES_SOURCE_ID).withProperties(
            PropertyFactory.circleRadius(8f),
            PropertyFactory.circleColor(Expression.get("color")),
            PropertyFactory.circleStrokeWidth(2f),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
        )
        style.addLayer(layer)
    }
}

private fun findNearestPlace(clicked: LatLng, places: List<Place>): Place? {
    val thresholdDegrees = 0.008 // ~800m tap snap radius
    return places
        .map { it to hypot(it.latitude - clicked.latitude, it.longitude - clicked.longitude) }
        .filter { it.second <= thresholdDegrees }
        .minByOrNull { it.second }
        ?.first
}

@SuppressLint("MissingPermission")
private fun centerOnApproximateLocation(context: Context, map: MapLibreMap?) {
    if (map == null) return
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
    val loc = runCatching {
        lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            ?: lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
    }.getOrNull() ?: return

    map.animateCamera(
        CameraUpdateFactory.newLatLngZoom(LatLng(loc.latitude, loc.longitude), 13.0),
    )
}
