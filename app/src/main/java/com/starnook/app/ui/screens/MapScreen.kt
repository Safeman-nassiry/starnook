package com.starnook.app.ui.screens

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.starnook.app.BuildConfig
import com.starnook.app.R
import com.starnook.app.data.remote.GlobalCatalogPinStub
import com.starnook.app.data.seed.SeedDataLoader
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.domain.model.ThemeMode
import com.starnook.app.ui.MapViewportState
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.components.PersonalScoreBadge
import com.starnook.app.ui.components.PlaceArtworkBanner
import com.starnook.app.ui.components.prefetchPlacePhotos
import com.starnook.app.ui.i18n.localizedCategoryLabel
import com.starnook.app.ui.location.LocationHelper
import com.starnook.app.ui.location.rememberLifecycleAwareMapView
import com.starnook.app.ui.theme.BrandBrunswick
import com.starnook.app.ui.theme.BrandEmerald
import com.starnook.app.ui.theme.BrandPolar
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.HeatmapLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.VectorSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import kotlin.math.hypot

private const val GLOBAL_COUNTRY_HUBS_SOURCE_ID = "starnook-country-hubs-source"
private const val GLOBAL_COUNTRY_HUBS_GLOW_LAYER_ID = "starnook-country-hubs-glow-layer"
private const val GLOBAL_COUNTRY_HUBS_CIRCLE_LAYER_ID = "starnook-country-hubs-circle-layer"
private const val GLOBAL_COUNTRY_HUBS_LABEL_LAYER_ID = "starnook-country-hubs-label-layer"
private const val GLOBAL_PMTILES_SOURCE_ID = "starnook-global-pmtiles-source"
private const val GLOBAL_PMTILES_SOURCE_LAYER = "places"
private const val GLOBAL_PMTILES_HEATMAP_LAYER_ID = "starnook-global-pmtiles-heatmap-layer"
private const val GLOBAL_PMTILES_DOT_GLOW_LAYER_ID = "starnook-global-pmtiles-dot-glow-layer"
private const val GLOBAL_PMTILES_DOTS_LAYER_ID = "starnook-global-pmtiles-dots-layer"
private const val GLOBAL_PMTILES_PINS_LAYER_ID = "starnook-global-pmtiles-pins-layer"
private const val PLACES_SOURCE_ID = "starnook-places-source"
private const val SAVED_PLACES_SOURCE_ID = "starnook-saved-places-source"
private const val HEATMAP_SOURCE_ID = "starnook-heatmap-source"
private const val HEATMAP_LAYER_ID = "starnook-heatmap-layer"
private const val CLUSTERS_LAYER_ID = "starnook-clusters-layer"
private const val CLUSTER_COUNT_LAYER_ID = "starnook-cluster-count-layer"
private const val PLACES_LAYER_ID = "starnook-places-layer"
private const val SAVED_PLACES_LAYER_ID = "starnook-saved-places-layer"
private const val USER_LOCATION_SOURCE_ID = "starnook-user-location-source"
private const val USER_LOCATION_HALO_LAYER_ID = "starnook-user-location-halo-layer"
private const val USER_LOCATION_DOT_LAYER_ID = "starnook-user-location-dot-layer"

private enum class MapFilter(val labelRes: Int) {
    ALL(R.string.map_filter_all),
    WANT_TO_TRY(R.string.map_filter_want),
    VISITED(R.string.map_filter_visited),
}

private data class MapCityQuickJump(val name: String, val latitude: Double, val longitude: Double)

private val GLOBAL_MAP_CITIES = listOf(
    MapCityQuickJump("New York", 40.7233, -74.0030),
    MapCityQuickJump("Paris", 48.8566, 2.3522),
    MapCityQuickJump("London", 51.5136, -0.1365),
    MapCityQuickJump("Dubai", 25.1972, 55.2744),
    MapCityQuickJump("Riyadh", 24.6905, 46.6853),
    MapCityQuickJump("Istanbul", 40.9903, 29.0292),
    MapCityQuickJump("Rome", 41.9028, 12.4964),
    MapCityQuickJump("Berlin", 52.5200, 13.4050),
    MapCityQuickJump("Madrid", 40.4168, -3.7038),
    MapCityQuickJump("São Paulo", -23.5505, -46.6333),
)

@Composable
fun MapScreen(
    state: StarNookUiState,
    savedViewport: MapViewportState? = null,
    onSaveViewport: (MapViewportState) -> Unit = {},
    onOpenPlace: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onSyncLiveCity: (cityName: String, autoOnlyIfSparse: Boolean) -> Unit = { _, _ -> },
    onSyncLiveArea: (lat: Double, lng: Double, cityHint: String) -> Unit = { _, _, _ -> },
    onSelectGlobalCatalogPin: (GlobalCatalogPinStub) -> Unit = {},
    onSyncGlobalCatalogBounds: (south: Double, north: Double, west: Double, east: Double) -> Unit = { _, _, _, _ -> },
    onEnrichPlace: (String) -> Unit = {},
    onDismissSyncMessage: () -> Unit = {},
) {
    val context = LocalContext.current
    val displayDensity = context.resources.displayMetrics.density
    val darkTheme = when (state.preferences.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    var mapFilter by remember {
        val restored = MapFilter.entries.firstOrNull { it.name == savedViewport?.filterName } ?: MapFilter.ALL
        mutableStateOf(restored)
    }
    var selectedCity by remember { mutableStateOf(savedViewport?.selectedCity ?: state.preferences.homeCity) }
    var selectedPlaceId by remember { mutableStateOf<String?>(savedViewport?.selectedPlaceId) }
    var tappedGlobalStub by remember { mutableStateOf<GlobalCatalogPinStub?>(null) }
    var hasAutoSyncedGps by remember { mutableStateOf(savedViewport != null) }

    LaunchedEffect(selectedPlaceId) {
        val id = selectedPlaceId ?: return@LaunchedEffect
        onEnrichPlace(id)
        // Immediately prefetch full hero image so tapping into PlaceDetail renders instantaneously
        val place = state.placesById[id]
        val heroUrl = place?.let { state.stateFor(it).primaryPhotoPath }
        if (heroUrl != null) {
            prefetchPlacePhotos(context, listOf(heroUrl), thumbnailMode = false)
        }
    }

    val quickJumpCities = remember {
        (SeedDataLoader.moroccoCities.map { MapCityQuickJump(it.name, it.latitude, it.longitude) } + GLOBAL_MAP_CITIES)
            .distinctBy { it.name.lowercase() }
    }
    var showHeatmap by remember(state.preferences.labsMapHeatmapPreview) {
        mutableStateOf(state.preferences.labsMapHeatmapPreview)
    }
    var mapLoadFailed by remember { mutableStateOf(false) }
    var retryCounter by remember { mutableIntStateOf(0) }
    var locationDeniedHint by remember { mutableStateOf(false) }
    var showLocationRationale by remember { mutableStateOf(false) }
    var gpsDisabledHint by remember { mutableStateOf(false) }
    var retryLocationOnResume by remember { mutableStateOf(false) }
    var locatingInProgress by remember { mutableStateOf(false) }
    var userLocation by remember { mutableStateOf<LatLng?>(null) }

    var cameraMovedByUser by remember { mutableStateOf(false) }
    var currentVisibleBounds by remember { mutableStateOf<LatLngBounds?>(null) }
    var currentCameraCenter by remember { mutableStateOf<LatLng?>(null) }
    var searchedAreaBounds by remember { mutableStateOf<LatLngBounds?>(null) }
    var showAreaTray by remember { mutableStateOf(false) }

    val visitedPlaceIds = remember(state.visits) { state.visits.map { it.placeId }.toSet() }
    val commentsCountByPlaceId = remember(state.comments) {
        state.comments.groupingBy { it.placeId }.eachCount()
    }
    val filteredPlaces = remember(state.places, mapFilter, state.savedPlaceIds, visitedPlaceIds, state.preferences.hiddenPlaceIds) {
        val visible = state.places.filter { it.id !in state.preferences.hiddenPlaceIds }
        when (mapFilter) {
            MapFilter.ALL -> visible
            MapFilter.WANT_TO_TRY -> visible.filter { it.id in state.savedPlaceIds }
            MapFilter.VISITED -> visible.filter { it.id in visitedPlaceIds }
        }
    }

    val areaPlaces = remember(filteredPlaces, searchedAreaBounds, userLocation, currentCameraCenter) {
        val bounds = searchedAreaBounds ?: return@remember emptyList()
        val referencePoint = userLocation ?: currentCameraCenter ?: bounds.center
        filteredPlaces
            .filter { place ->
                bounds.contains(LatLng(place.latitude, place.longitude))
            }
            .sortedBy { place ->
                LocationHelper.distanceKm(
                    referencePoint.latitude,
                    referencePoint.longitude,
                    place.latitude,
                    place.longitude,
                )
            }
    }

    var mapInstance by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }

    fun triggerLocateUser(centerCamera: Boolean) {
        if (!LocationHelper.hasAnyLocationPermission(context)) return
        if (!LocationHelper.isDeviceLocationEnabled(context)) {
            gpsDisabledHint = true
            return
        }
        gpsDisabledHint = false
        locatingInProgress = true

        LocationHelper.fetchCachedOrLiveLocation(
            context = context,
            onCached = { cached ->
                val latLng = LatLng(cached.latitude, cached.longitude)
                userLocation = latLng
                loadedStyle?.let { syncUserLocationLayer(it, latLng) }
                if (centerCamera) {
                    mapInstance?.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15.2))
                }
            },
            onLive = { fresh ->
                locatingInProgress = false
                val latLng = LatLng(fresh.latitude, fresh.longitude)
                userLocation = latLng
                loadedStyle?.let { syncUserLocationLayer(it, latLng) }
                if (centerCamera) {
                    mapInstance?.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15.6))
                }
                if (!hasAutoSyncedGps) {
                    hasAutoSyncedGps = true
                    onSyncLiveArea(latLng.latitude, latLng.longitude, selectedCity)
                }
            },
            onGpsDisabled = {
                locatingInProgress = false
                gpsDisabledHint = true
            },
            onTimeout = {
                locatingInProgress = false
            },
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            locationDeniedHint = false
            triggerLocateUser(centerCamera = true)
        } else {
            locationDeniedHint = true
        }
    }

    val mapView = rememberLifecycleAwareMapView(context) {
        if (retryLocationOnResume) {
            retryLocationOnResume = false
            triggerLocateUser(centerCamera = true)
        }
    }

    val styleUrl = LocationHelper.openFreeMapStyleUrl(darkTheme)
    val pmTilesUrl = remember {
        val cdn = BuildConfig.CATALOG_CDN_URL.trim().trimEnd('/')
        if (cdn.startsWith("https://", ignoreCase = true)) "pmtiles://$cdn/maps/places.pmtiles?v=1" else null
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
            val initialLatLng: LatLng
            val initialZoom: Double
            if (savedViewport != null) {
                initialLatLng = LatLng(savedViewport.latitude, savedViewport.longitude)
                initialZoom = savedViewport.zoom
            } else if (userLocation != null) {
                initialLatLng = userLocation!!
                initialZoom = 15.2
            } else {
                val cityPreset = SeedDataLoader.moroccoCities.firstOrNull {
                    it.name.equals(selectedCity, ignoreCase = true)
                } ?: SeedDataLoader.moroccoCities.first()
                initialLatLng = LatLng(cityPreset.latitude, cityPreset.longitude)
                initialZoom = 12.5
            }
            map.moveCamera(
                CameraUpdateFactory.newLatLngZoom(initialLatLng, initialZoom),
            )
            map.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
                loadedStyle = style
                MapMarkerIconFactory.ensureRegistered(style, displayDensity)
                if (pmTilesUrl != null) {
                    syncGlobalPmTilesLayer(
                        style = style,
                        pmTilesUrl = pmTilesUrl,
                        showCatalogPins = mapFilter == MapFilter.ALL,
                        showHeatmap = showHeatmap,
                        density = displayDensity,
                    )
                }
                syncPlacesLayers(
                    style = style,
                    places = filteredPlaces,
                    savedIds = state.savedPlaceIds,
                    visitedIds = visitedPlaceIds,
                    selectedPlaceId = selectedPlaceId,
                    commentsCountByPlaceId = commentsCountByPlaceId,
                    showHeatmap = showHeatmap,
                    density = displayDensity,
                    pmTilesActive = pmTilesUrl != null,
                    showAllCatalog = mapFilter == MapFilter.ALL,
                )
                syncUserLocationLayer(style, userLocation)
                currentVisibleBounds = map.projection.visibleRegion.latLngBounds
                currentCameraCenter = map.cameraPosition.target
                if (LocationHelper.hasAnyLocationPermission(context)) {
                    // Never yank camera away if the user is returning to a saved viewport position
                    triggerLocateUser(centerCamera = savedViewport == null && userLocation == null)
                }
            }

            map.addOnCameraMoveStartedListener { reason ->
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                    cameraMovedByUser = true
                }
            }
            map.addOnCameraIdleListener {
                val bounds = map.projection.visibleRegion.latLngBounds
                val target = map.cameraPosition.target
                currentVisibleBounds = bounds
                currentCameraCenter = target
                if (target != null) {
                    onSaveViewport(
                        MapViewportState(
                            latitude = target.latitude,
                            longitude = target.longitude,
                            zoom = map.cameraPosition.zoom,
                            selectedCity = selectedCity,
                            filterName = mapFilter.name,
                            selectedPlaceId = selectedPlaceId,
                        ),
                    )
                }
            }

            map.addOnMapClickListener { clickedLatLng ->
                val screenPoint = map.projection.toScreenLocation(clickedLatLng)
                // Always prioritize visible Saved pins, then regular category pins, then clusters
                val pinHit = map.queryRenderedFeatures(screenPoint, SAVED_PLACES_LAYER_ID, PLACES_LAYER_ID)
                    .firstOrNull()
                    ?.getStringProperty("id")
                if (pinHit != null) {
                    selectedPlaceId = pinHit
                    map.cameraPosition.target?.let { target ->
                        onSaveViewport(
                            MapViewportState(
                                latitude = target.latitude,
                                longitude = target.longitude,
                                zoom = map.cameraPosition.zoom,
                                selectedCity = selectedCity,
                                filterName = mapFilter.name,
                                selectedPlaceId = pinHit,
                            ),
                        )
                    }
                    return@addOnMapClickListener true
                }

                val clusterHit = map.queryRenderedFeatures(screenPoint, CLUSTERS_LAYER_ID).firstOrNull()
                if (clusterHit != null) {
                    val nextZoom = (map.cameraPosition.zoom + 2.2).coerceAtMost(17.5)
                    map.animateCamera(CameraUpdateFactory.newLatLngZoom(clickedLatLng, nextZoom))
                    selectedPlaceId = null
                    return@addOnMapClickListener true
                }

                // Check world-view country hub badges (z < 4.5) -> zoom smoothly into that country
                val countryHubHit = map.queryRenderedFeatures(screenPoint, GLOBAL_COUNTRY_HUBS_CIRCLE_LAYER_ID)
                    .firstOrNull()
                if (countryHubHit != null) {
                    val hubPt = countryHubHit.geometry() as? Point
                    val targetLatLng = if (hubPt != null) LatLng(hubPt.latitude(), hubPt.longitude()) else clickedLatLng
                    map.animateCamera(CameraUpdateFactory.newLatLngZoom(targetLatLng, 6.2))
                    selectedPlaceId = null
                    return@addOnMapClickListener true
                }

                // Check native 5.05M-place PMTiles vector layers (pins first, then overview dots)
                val globalFeature = map.queryRenderedFeatures(
                    screenPoint,
                    GLOBAL_PMTILES_PINS_LAYER_ID,
                    GLOBAL_PMTILES_DOTS_LAYER_ID,
                ).firstOrNull()
                val globalStub = globalFeature?.let { extractGlobalCatalogPinStub(it, clickedLatLng) }
                if (globalStub != null) {
                    tappedGlobalStub = globalStub
                    onSelectGlobalCatalogPin(globalStub)
                    selectedPlaceId = globalStub.id
                    map.cameraPosition.target?.let { target ->
                        onSaveViewport(
                            MapViewportState(
                                latitude = target.latitude,
                                longitude = target.longitude,
                                zoom = map.cameraPosition.zoom,
                                selectedCity = selectedCity,
                                filterName = mapFilter.name,
                                selectedPlaceId = globalStub.id,
                            ),
                        )
                    }
                    return@addOnMapClickListener true
                }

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

    // Proactively prefetch fast thumbnails for visible photo-bearing venues whenever camera settles
    LaunchedEffect(currentVisibleBounds, filteredPlaces) {
        val bounds = currentVisibleBounds ?: return@LaunchedEffect
        val visiblePhotoUrls = filteredPlaces.asSequence()
            .filter { bounds.contains(LatLng(it.latitude, it.longitude)) }
            .mapNotNull { state.stateFor(it).primaryPhotoPath }
            .take(14)
            .toList()
        if (visiblePhotoUrls.isNotEmpty()) {
            prefetchPlacePhotos(context, visiblePhotoUrls, thumbnailMode = true)
        }
    }

    LaunchedEffect(
        loadedStyle,
        filteredPlaces,
        mapFilter,
        state.savedPlaceIds,
        visitedPlaceIds,
        selectedPlaceId,
        commentsCountByPlaceId,
        showHeatmap,
        userLocation,
    ) {
        loadedStyle?.let { style ->
            if (pmTilesUrl != null) {
                syncGlobalPmTilesLayer(
                    style = style,
                    pmTilesUrl = pmTilesUrl,
                    showCatalogPins = mapFilter == MapFilter.ALL,
                    showHeatmap = showHeatmap,
                    density = displayDensity,
                )
            }
            syncPlacesLayers(
                style = style,
                places = filteredPlaces,
                savedIds = state.savedPlaceIds,
                visitedIds = visitedPlaceIds,
                selectedPlaceId = selectedPlaceId,
                commentsCountByPlaceId = commentsCountByPlaceId,
                showHeatmap = showHeatmap,
                density = displayDensity,
                pmTilesActive = pmTilesUrl != null,
                showAllCatalog = mapFilter == MapFilter.ALL,
            )
            syncUserLocationLayer(style, userLocation)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (mapLoadFailed) {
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
                            Text(stringResource(R.string.map_offline_title), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.map_offline_msg),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { retryCounter++ }) {
                            Text(stringResource(R.string.map_retry))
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
                                    userPhotoPath = place.photoPaths.firstOrNull(),
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(place.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${place.localizedCategoryLabel()} · ${place.locationLabel()}",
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

        // Top filter & city chips + Search this area pill + live location banners
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = 10.dp),
        ) {
            val mapChipColors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                labelColor = MaterialTheme.colorScheme.onSurface,
                iconColor = MaterialTheme.colorScheme.onSurface,
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
            )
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
                        colors = mapChipColors,
                        label = { Text(stringResource(filter.labelRes)) },
                    )
                }
                item {
                    FilterChip(
                        selected = showHeatmap,
                        onClick = { showHeatmap = !showHeatmap },
                        colors = mapChipColors,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Whatshot,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(stringResource(R.string.map_heatmap)) },
                    )
                }
                item {
                    FilterChip(
                        selected = state.isSyncingLivePlaces,
                        enabled = !state.isSyncingLivePlaces,
                        colors = mapChipColors,
                        onClick = {
                            val center = mapInstance?.cameraPosition?.target
                                ?: SeedDataLoader.moroccoCities.firstOrNull {
                                    it.name.equals(selectedCity, ignoreCase = true)
                                }?.let { LatLng(it.latitude, it.longitude) }
                                ?: LatLng(34.0209, -6.8416)
                            onSyncLiveArea(center.latitude, center.longitude, selectedCity)
                        },
                        leadingIcon = {
                            if (state.isSyncingLivePlaces) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        },
                        label = {
                            Text(
                                if (state.isSyncingLivePlaces) {
                                    stringResource(R.string.syncing_live_spots)
                                } else {
                                    stringResource(R.string.sync_live_spots)
                                },
                            )
                        },
                    )
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(quickJumpCities) { city ->
                    FilterChip(
                        selected = selectedCity.equals(city.name, ignoreCase = true),
                        colors = mapChipColors,
                        onClick = {
                            selectedCity = city.name
                            selectedPlaceId = null
                            cameraMovedByUser = false
                            showAreaTray = false
                            searchedAreaBounds = null
                            mapInstance?.animateCamera(
                                CameraUpdateFactory.newLatLngZoom(
                                    LatLng(city.latitude, city.longitude),
                                    13.0,
                                ),
                            )
                            onSyncLiveArea(city.latitude, city.longitude, city.name)
                        },
                        label = { Text(city.name) },
                    )
                }
            }

            val syncMsg = state.liveSyncMessage
            if (!syncMsg.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { onDismissSyncMessage() },
                ) {
                    Text(
                        text = syncMsg,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = !mapLoadFailed && cameraMovedByUser && currentVisibleBounds != null,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 4.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 5.dp,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            val bounds = mapInstance?.projection?.visibleRegion?.latLngBounds
                                ?: currentVisibleBounds
                            searchedAreaBounds = bounds
                            if (bounds != null) {
                                onSyncGlobalCatalogBounds(
                                    bounds.latitudeSouth,
                                    bounds.latitudeNorth,
                                    bounds.longitudeWest,
                                    bounds.longitudeEast,
                                )
                            }
                            showAreaTray = true
                            cameraMovedByUser = false
                            selectedPlaceId = null
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = BrandEmerald,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.map_search_area),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            if (gpsDisabledHint) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.LocationOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.map_gps_off_title), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.map_gps_off_msg),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                retryLocationOnResume = true
                                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(stringResource(R.string.map_enable))
                        }
                        IconButton(
                            onClick = { gpsDisabledHint = false },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cd_dismiss_area),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            } else if (locationDeniedHint) {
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
                            text = stringResource(R.string.map_location_permission_hint),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { locationDeniedHint = false },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cd_dismiss_area),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Bottom overlay: OSM Attribution + Location FAB + Selected Place OR Area Results Carousel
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
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (userLocation != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.GpsFixed,
                                    contentDescription = null,
                                    tint = BrandEmerald,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.map_live_pin),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    ) {
                        Text(
                            text = "© OpenStreetMap · Overture Maps · OpenFreeMap",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                if (!mapLoadFailed) {
                    SmallFloatingActionButton(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = if (userLocation != null) BrandEmerald else MaterialTheme.colorScheme.onSurface,
                        onClick = {
                            if (LocationHelper.hasAnyLocationPermission(context)) {
                                triggerLocateUser(centerCamera = true)
                            } else {
                                showLocationRationale = true
                            }
                        },
                    ) {
                        Icon(
                            imageVector = if (locatingInProgress) Icons.Outlined.GpsFixed else Icons.Outlined.MyLocation,
                            contentDescription = stringResource(R.string.cd_center_location),
                        )
                    }
                }
            }

            val selectedPlace = selectedPlaceId?.let { id ->
                state.placesById[id] ?: tappedGlobalStub?.takeIf { it.id == id }?.toPlaceholderPlace()
            }
            if (selectedPlace != null) {
                val placeState = state.stateFor(selectedPlace)
                val distLabel = userLocation?.let { loc ->
                    LocationHelper.formatDistanceLabel(
                        LocationHelper.distanceKm(loc.latitude, loc.longitude, selectedPlace.latitude, selectedPlace.longitude),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            mapInstance?.cameraPosition?.let { cam ->
                                cam.target?.let { t ->
                                    onSaveViewport(
                                        MapViewportState(
                                            latitude = t.latitude,
                                            longitude = t.longitude,
                                            zoom = cam.zoom,
                                            selectedCity = selectedCity,
                                            filterName = mapFilter.name,
                                            selectedPlaceId = selectedPlace.id,
                                        ),
                                    )
                                }
                            }
                            onOpenPlace(selectedPlace.id)
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlaceArtworkBanner(
                            place = selectedPlace,
                            userPhotoPath = placeState.primaryPhotoPath,
                            thumbnailMode = true,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(selectedPlace.name, style = MaterialTheme.typography.titleMedium)
                            val selectedCategoryLabel = selectedPlace.localizedCategoryLabel()
                            Text(
                                text = buildString {
                                    append("$selectedCategoryLabel · ${selectedPlace.locationLabel()}")
                                    if (distLabel != null) append(" · $distLabel")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                placeState.latestVisit?.personalScore?.let {
                                    PersonalScoreBadge(score = it, tier = placeState.latestVisit.tier)
                                } ?: selectedPlace.communityRating?.let { rating ->
                                    Text(
                                        text = "★ $rating" + (selectedPlace.communityReviewCount?.let { " ($it)" } ?: ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Text(
                                    stringResource(R.string.map_tap_details),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        IconButton(onClick = { onToggleSave(selectedPlace.id) }) {
                            Icon(
                                imageVector = if (placeState.isWantToTry) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = stringResource(R.string.cd_toggle_want),
                                tint = if (placeState.isWantToTry) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else if (showAreaTray && searchedAreaBounds != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(vertical = 10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (areaPlaces.isEmpty()) {
                                    stringResource(R.string.map_no_spots_area)
                                } else {
                                    pluralStringResource(R.plurals.map_spots_in_area, areaPlaces.size, areaPlaces.size)
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            )
                            IconButton(
                                onClick = {
                                    showAreaTray = false
                                    searchedAreaBounds = null
                                },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_dismiss_area), modifier = Modifier.size(18.dp))
                            }
                        }
                        if (areaPlaces.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(areaPlaces.take(15), key = { it.id }) { place ->
                                    val pState = state.stateFor(place)
                                    val refPoint = userLocation ?: currentCameraCenter
                                    val distText = refPoint?.let { ref ->
                                        LocationHelper.formatDistanceLabel(
                                            LocationHelper.distanceKm(ref.latitude, ref.longitude, place.latitude, place.longitude),
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier
                                            .width(225.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                selectedPlaceId = place.id
                                                mapInstance?.animateCamera(
                                                    CameraUpdateFactory.newLatLngZoom(
                                                        LatLng(place.latitude, place.longitude),
                                                        15.2,
                                                    ),
                                                )
                                            },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            PlaceArtworkBanner(
                                                place = place,
                                                userPhotoPath = pState.primaryPhotoPath,
                                                thumbnailMode = true,
                                                modifier = Modifier
                                                    .size(54.dp)
                                                    .clip(RoundedCornerShape(10.dp)),
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = place.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = place.localizedCategoryLabel(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = buildString {
                                                        place.communityRating?.let { append("★ $it") }
                                                        if (distText != null) {
                                                            if (isNotEmpty()) append(" · ")
                                                            append(distText)
                                                        }
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = BrandBrunswick,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLocationRationale) {
        AlertDialog(
            onDismissRequest = { showLocationRationale = false },
            title = { Text(stringResource(R.string.perm_location_title)) },
            text = { Text(stringResource(R.string.perm_location_msg)) },
            confirmButton = {
                Button(
                    onClick = {
                        showLocationRationale = false
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    },
                ) {
                    Text(stringResource(R.string.perm_location_allow))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLocationRationale = false }) {
                    Text(stringResource(R.string.perm_location_later))
                }
            },
        )
    }
}

private fun syncPlacesLayers(
    style: Style,
    places: List<Place>,
    savedIds: Set<String>,
    visitedIds: Set<String>,
    selectedPlaceId: String?,
    commentsCountByPlaceId: Map<String, Int>,
    showHeatmap: Boolean,
    density: Float,
    pmTilesActive: Boolean = false,
    showAllCatalog: Boolean = true,
) {
    MapMarkerIconFactory.ensureRegistered(style, density)

    val allFeatures = ArrayList<Feature>(places.size)
    val savedOrSelectedFeatures = ArrayList<Feature>()

    for (place in places) {
        val isSelected = place.id == selectedPlaceId
        val isSaved = place.id in savedIds
        val isVisited = place.id in visitedIds
        val iconId = MapMarkerIconFactory.iconIdFor(
            category = place.category,
            isSaved = isSaved,
            isVisited = isVisited,
            isSelected = isSelected,
        )
        val sortKey = when {
            isSelected -> 300.0
            isSaved -> 200.0
            isVisited -> 100.0
            else -> 10.0
        }
        val ratingWeight = (place.communityRating ?: 3.6) / 5.0
        val activityBoost = (if (isVisited) 0.35 else 0.0) +
            (if (isSaved) 0.2 else 0.0) +
            ((commentsCountByPlaceId[place.id] ?: 0) * 0.05)
        val heatWeight = (ratingWeight + activityBoost).coerceIn(0.2, 2.0)

        val feature = Feature.fromGeometry(Point.fromLngLat(place.longitude, place.latitude)).apply {
            addStringProperty("id", place.id)
            addStringProperty("iconId", iconId)
            addNumberProperty("sortKey", sortKey)
            addNumberProperty("selected", if (isSelected) 1 else 0)
            addNumberProperty("weight", heatWeight)
        }
        allFeatures += feature
        if (isSaved || isSelected) {
            savedOrSelectedFeatures += feature
        }
    }
    val featureCollection = FeatureCollection.fromFeatures(allFeatures)
    val savedCollection = FeatureCollection.fromFeatures(savedOrSelectedFeatures)

    // 1. Unclustered source for HeatmapLayer
    val existingHeatSource = style.getSourceAs<GeoJsonSource>(HEATMAP_SOURCE_ID)
    if (existingHeatSource != null) {
        existingHeatSource.setGeoJson(featureCollection)
    } else {
        style.addSource(GeoJsonSource(HEATMAP_SOURCE_ID, featureCollection))
    }

    val existingHeatLayer = style.getLayerAs<HeatmapLayer>(HEATMAP_LAYER_ID)
    val heatVisibility = if (showHeatmap) Property.VISIBLE else Property.NONE
    if (existingHeatLayer == null) {
        val heatLayer = HeatmapLayer(HEATMAP_LAYER_ID, HEATMAP_SOURCE_ID).withProperties(
            PropertyFactory.heatmapWeight(Expression.get("weight")),
            PropertyFactory.heatmapIntensity(
                Expression.interpolate(
                    Expression.linear(),
                    Expression.zoom(),
                    Expression.stop(9, 0.8f),
                    Expression.stop(15, 1.8f),
                ),
            ),
            PropertyFactory.heatmapRadius(
                Expression.interpolate(
                    Expression.linear(),
                    Expression.zoom(),
                    Expression.stop(9, 18f),
                    Expression.stop(15, 34f),
                ),
            ),
            PropertyFactory.heatmapOpacity(0.75f),
            PropertyFactory.heatmapColor(
                Expression.interpolate(
                    Expression.linear(),
                    Expression.heatmapDensity(),
                    Expression.stop(0.0, Expression.rgba(6, 214, 160, 0.0)),
                    Expression.stop(0.25, Expression.rgba(6, 214, 160, 0.48)),
                    Expression.stop(0.55, Expression.rgba(255, 201, 77, 0.72)),
                    Expression.stop(0.85, Expression.rgba(255, 122, 69, 0.85)),
                    Expression.stop(1.0, Expression.rgba(230, 57, 70, 0.95)),
                ),
            ),
            PropertyFactory.visibility(heatVisibility),
        )
        style.addLayer(heatLayer)
    } else {
        existingHeatLayer.setProperties(PropertyFactory.visibility(heatVisibility))
    }

    // 2. Clustered source + layers for pins & clusters
    val existingPlacesSource = style.getSourceAs<GeoJsonSource>(PLACES_SOURCE_ID)
    if (existingPlacesSource != null) {
        existingPlacesSource.setGeoJson(featureCollection)
    } else {
        val clusterOptions = GeoJsonOptions()
            .withCluster(true)
            .withClusterRadius(46)
            .withClusterMaxZoom(13)
        style.addSource(GeoJsonSource(PLACES_SOURCE_ID, featureCollection, clusterOptions))
    }

    val clusterMinZoom = if (pmTilesActive && showAllCatalog) 4.6f else 0f
    val existingClusters = style.getLayerAs<CircleLayer>(CLUSTERS_LAYER_ID)
    if (existingClusters == null) {
        val clustersLayer = CircleLayer(CLUSTERS_LAYER_ID, PLACES_SOURCE_ID)
            .withFilter(Expression.has("point_count"))
            .withProperties(
                PropertyFactory.circleColor(
                    Expression.step(
                        Expression.get("point_count"),
                        Expression.rgb(6, 214, 160),
                        Expression.stop(10, Expression.rgb(19, 94, 79)),
                        Expression.stop(25, Expression.rgb(12, 65, 55)),
                    ),
                ),
                PropertyFactory.circleRadius(
                    Expression.step(
                        Expression.get("point_count"),
                        17f,
                        Expression.stop(10, 21f),
                        Expression.stop(25, 25f),
                    ),
                ),
                PropertyFactory.circleStrokeWidth(2.5f),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
            ).apply {
                minZoom = clusterMinZoom
            }
        style.addLayer(clustersLayer)
    } else {
        existingClusters.minZoom = clusterMinZoom
    }

    val existingCountLayer = style.getLayerAs<SymbolLayer>(CLUSTER_COUNT_LAYER_ID)
    if (existingCountLayer == null) {
        val countLayer = SymbolLayer(CLUSTER_COUNT_LAYER_ID, PLACES_SOURCE_ID)
            .withFilter(Expression.has("point_count"))
            .withProperties(
                PropertyFactory.textField(Expression.get("point_count_abbreviated")),
                PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
                PropertyFactory.textSize(14f),
                PropertyFactory.textColor("#FFFFFF"),
                PropertyFactory.textHaloColor("#0C4137"),
                PropertyFactory.textHaloWidth(1.2f),
                PropertyFactory.textIgnorePlacement(true),
                PropertyFactory.textAllowOverlap(true),
            ).apply {
                minZoom = clusterMinZoom
            }
        style.addLayer(countLayer)
    } else {
        existingCountLayer.minZoom = clusterMinZoom
    }

    // 3. Modern category teardrop SymbolLayer for unclustered venues (true 1:1 dp via bitmap.density)
    val pinIconScale = 1.0f
    if (style.getLayer(PLACES_LAYER_ID) == null) {
        val unclusteredLayer = SymbolLayer(PLACES_LAYER_ID, PLACES_SOURCE_ID)
            .withFilter(Expression.not(Expression.has("point_count")))
            .withProperties(
                PropertyFactory.iconImage(Expression.get("iconId")),
                PropertyFactory.iconSize(pinIconScale),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.symbolSortKey(Expression.get("sortKey")),
            )
        style.addLayer(unclusteredLayer)
    }

    // 4. Dedicated unclustered Saved & Selected layer ABOVE clusters so saved places are ALWAYS visible on the map
    val existingSavedSource = style.getSourceAs<GeoJsonSource>(SAVED_PLACES_SOURCE_ID)
    if (existingSavedSource != null) {
        existingSavedSource.setGeoJson(savedCollection)
    } else {
        style.addSource(GeoJsonSource(SAVED_PLACES_SOURCE_ID, savedCollection))
    }

    if (style.getLayer(SAVED_PLACES_LAYER_ID) == null) {
        val savedLayer = SymbolLayer(SAVED_PLACES_LAYER_ID, SAVED_PLACES_SOURCE_ID)
            .withProperties(
                PropertyFactory.iconImage(Expression.get("iconId")),
                PropertyFactory.iconSize(pinIconScale),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.symbolSortKey(Expression.get("sortKey")),
            )
        style.addLayer(savedLayer)
    }
}

private fun syncUserLocationLayer(
    style: Style,
    userLocation: LatLng?,
) {
    val geoJson = if (userLocation == null) {
        """{"type":"FeatureCollection","features":[]}"""
    } else {
        """{"type":"FeatureCollection","features":[{"type":"Feature","geometry":{"type":"Point","coordinates":[${userLocation.longitude},${userLocation.latitude}]}}]}"""
    }

    val existingSource = style.getSourceAs<GeoJsonSource>(USER_LOCATION_SOURCE_ID)
    if (existingSource != null) {
        existingSource.setGeoJson(geoJson)
    } else {
        style.addSource(GeoJsonSource(USER_LOCATION_SOURCE_ID, geoJson))
    }

    if (style.getLayer(USER_LOCATION_HALO_LAYER_ID) == null) {
        val haloLayer = CircleLayer(USER_LOCATION_HALO_LAYER_ID, USER_LOCATION_SOURCE_ID).withProperties(
            PropertyFactory.circleRadius(22f),
            PropertyFactory.circleColor("#06D6A0"),
            PropertyFactory.circleOpacity(0.28f),
        )
        style.addLayer(haloLayer)
    }

    if (style.getLayer(USER_LOCATION_DOT_LAYER_ID) == null) {
        val dotLayer = CircleLayer(USER_LOCATION_DOT_LAYER_ID, USER_LOCATION_SOURCE_ID).withProperties(
            PropertyFactory.circleRadius(8.5f),
            PropertyFactory.circleColor("#06D6A0"),
            PropertyFactory.circleStrokeWidth(3f),
            PropertyFactory.circleStrokeColor("#E6FBF6"),
        )
        style.addLayer(dotLayer)
    }
}

private data class CountryHubBadge(val code: String, val label: String, val lat: Double, val lng: Double, val radius: Float)

private val GLOBAL_COUNTRY_HUBS = listOf(
    CountryHubBadge("US", "1.66M", 39.8, -98.5, 25f),
    CountryHubBadge("BR", "757K", -14.2, -51.9, 23f),
    CountryHubBadge("IT", "527K", 42.5, 12.6, 21f),
    CountryHubBadge("DE", "447K", 51.2, 10.4, 21f),
    CountryHubBadge("FR", "439K", 46.6, 2.2, 21f),
    CountryHubBadge("ES", "425K", 40.3, -3.7, 21f),
    CountryHubBadge("GB", "404K", 54.0, -2.5, 20f),
    CountryHubBadge("TR", "299K", 39.0, 35.2, 20f),
    CountryHubBadge("SA", "36K", 24.4, 45.1, 18f),
    CountryHubBadge("AE", "33K", 24.4, 54.5, 17f),
    CountryHubBadge("MA", "26K", 31.8, -7.1, 18f),
)

private fun syncGlobalPmTilesLayer(
    style: Style,
    pmTilesUrl: String,
    showCatalogPins: Boolean,
    showHeatmap: Boolean,
    density: Float,
) {
    MapMarkerIconFactory.ensureRegistered(style, density)

    if (style.getSource(GLOBAL_PMTILES_SOURCE_ID) == null) {
        style.addSource(VectorSource(GLOBAL_PMTILES_SOURCE_ID, pmTilesUrl))
    }

    val catalogVisibility = if (showCatalogPins) Property.VISIBLE else Property.NONE
    val heatVisibility = if (showCatalogPins && showHeatmap) Property.VISIBLE else Property.NONE

    // 0. World-view (z=0..4.5) glowing country hubs for all 11 catalog countries (5.05M total)
    if (style.getSource(GLOBAL_COUNTRY_HUBS_SOURCE_ID) == null) {
        val hubFeatures = GLOBAL_COUNTRY_HUBS.map { hub ->
            Feature.fromGeometry(Point.fromLngLat(hub.lng, hub.lat)).apply {
                addStringProperty("cc", hub.code)
                addStringProperty("label", hub.label)
                addNumberProperty("radius", hub.radius)
            }
        }
        style.addSource(GeoJsonSource(GLOBAL_COUNTRY_HUBS_SOURCE_ID, FeatureCollection.fromFeatures(hubFeatures)))
    }
    val existingHubGlow = style.getLayerAs<CircleLayer>(GLOBAL_COUNTRY_HUBS_GLOW_LAYER_ID)
    if (existingHubGlow == null) {
        style.addLayer(
            CircleLayer(GLOBAL_COUNTRY_HUBS_GLOW_LAYER_ID, GLOBAL_COUNTRY_HUBS_SOURCE_ID).apply {
                maxZoom = 4.6f
                setProperties(
                    PropertyFactory.circleColor("#06D6A0"),
                    PropertyFactory.circleRadius(
                        Expression.sum(Expression.get("radius"), Expression.literal(9f)),
                    ),
                    PropertyFactory.circleOpacity(0.24f),
                    PropertyFactory.circleBlur(0.55f),
                    PropertyFactory.visibility(catalogVisibility),
                )
            },
        )
    } else {
        existingHubGlow.setProperties(PropertyFactory.visibility(catalogVisibility))
    }
    val existingHubCircle = style.getLayerAs<CircleLayer>(GLOBAL_COUNTRY_HUBS_CIRCLE_LAYER_ID)
    if (existingHubCircle == null) {
        style.addLayer(
            CircleLayer(GLOBAL_COUNTRY_HUBS_CIRCLE_LAYER_ID, GLOBAL_COUNTRY_HUBS_SOURCE_ID).apply {
                maxZoom = 4.6f
                setProperties(
                    PropertyFactory.circleColor("#0F5E4D"),
                    PropertyFactory.circleRadius(Expression.get("radius")),
                    PropertyFactory.circleStrokeColor("#06D6A0"),
                    PropertyFactory.circleStrokeWidth(2.6f),
                    PropertyFactory.visibility(catalogVisibility),
                )
            },
        )
    } else {
        existingHubCircle.setProperties(PropertyFactory.visibility(catalogVisibility))
    }
    val existingHubLabel = style.getLayerAs<SymbolLayer>(GLOBAL_COUNTRY_HUBS_LABEL_LAYER_ID)
    if (existingHubLabel == null) {
        style.addLayer(
            SymbolLayer(GLOBAL_COUNTRY_HUBS_LABEL_LAYER_ID, GLOBAL_COUNTRY_HUBS_SOURCE_ID).apply {
                maxZoom = 4.6f
                setProperties(
                    PropertyFactory.textField(Expression.get("label")),
                    PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
                    PropertyFactory.textSize(12.5f),
                    PropertyFactory.textColor("#FFFFFF"),
                    PropertyFactory.textHaloColor("#073B30"),
                    PropertyFactory.textHaloWidth(1.2f),
                    PropertyFactory.textAllowOverlap(true),
                    PropertyFactory.textIgnorePlacement(true),
                    PropertyFactory.visibility(catalogVisibility),
                )
            },
        )
    } else {
        existingHubLabel.setProperties(PropertyFactory.visibility(catalogVisibility))
    }

    // 1. Global 5.05M-place HeatmapLayer (visible only when Heatmap chip is toggled on)
    val existingHeat = style.getLayerAs<HeatmapLayer>(GLOBAL_PMTILES_HEATMAP_LAYER_ID)
    if (existingHeat == null) {
        val heatLayer = HeatmapLayer(GLOBAL_PMTILES_HEATMAP_LAYER_ID, GLOBAL_PMTILES_SOURCE_ID).apply {
            setSourceLayer(GLOBAL_PMTILES_SOURCE_LAYER)
            setProperties(
                PropertyFactory.heatmapWeight(
                    Expression.interpolate(
                        Expression.linear(),
                        Expression.coalesce(Expression.get("q"), Expression.literal(25)),
                        Expression.stop(10, 0.25f),
                        Expression.stop(50, 0.8f),
                        Expression.stop(90, 1.5f),
                    ),
                ),
                PropertyFactory.heatmapIntensity(
                    Expression.interpolate(
                        Expression.linear(),
                        Expression.zoom(),
                        Expression.stop(4, 0.5f),
                        Expression.stop(12, 1.5f),
                    ),
                ),
                PropertyFactory.heatmapRadius(
                    Expression.interpolate(
                        Expression.linear(),
                        Expression.zoom(),
                        Expression.stop(4, 10f),
                        Expression.stop(12, 24f),
                    ),
                ),
                PropertyFactory.heatmapOpacity(0.70f),
                PropertyFactory.heatmapColor(
                    Expression.interpolate(
                        Expression.linear(),
                        Expression.heatmapDensity(),
                        Expression.stop(0.0, Expression.rgba(6, 214, 160, 0.0)),
                        Expression.stop(0.25, Expression.rgba(6, 214, 160, 0.45)),
                        Expression.stop(0.55, Expression.rgba(255, 201, 77, 0.72)),
                        Expression.stop(0.85, Expression.rgba(255, 122, 69, 0.85)),
                        Expression.stop(1.0, Expression.rgba(230, 57, 70, 0.95)),
                    ),
                ),
                PropertyFactory.visibility(heatVisibility),
            )
        }
        style.addLayer(heatLayer)
    } else {
        existingHeat.setProperties(PropertyFactory.visibility(heatVisibility))
    }

    // 2a. Luminous soft glow aura behind regional overview dots (z=4..11.8)
    val existingDotGlow = style.getLayerAs<CircleLayer>(GLOBAL_PMTILES_DOT_GLOW_LAYER_ID)
    if (existingDotGlow == null) {
        style.addLayer(
            CircleLayer(GLOBAL_PMTILES_DOT_GLOW_LAYER_ID, GLOBAL_PMTILES_SOURCE_ID).apply {
                setSourceLayer(GLOBAL_PMTILES_SOURCE_LAYER)
                minZoom = 4f
                maxZoom = 11.8f
                setProperties(
                    PropertyFactory.circleColor(
                        Expression.switchCase(
                            Expression.has("m"),
                            Expression.literal("#FFD166"),
                            Expression.match(
                                Expression.get("c"),
                                Expression.literal("#06D6A0"),
                                Expression.stop("CAFE", "#E09662"),
                                Expression.stop("RESTAURANT", "#06D6A0"),
                                Expression.stop("BAKERY", "#FFB703"),
                                Expression.stop("DESSERT", "#FF6FA5"),
                                Expression.stop("ROOFTOP", "#5E92FF"),
                                Expression.stop("STREET_FOOD", "#FF7A4D"),
                                Expression.stop("BRUNCH", "#80D16B"),
                            ),
                        ),
                    ),
                    PropertyFactory.circleRadius(
                        Expression.interpolate(
                            Expression.linear(),
                            Expression.zoom(),
                            Expression.stop(4, 6.5f),
                            Expression.stop(8, 9.5f),
                            Expression.stop(11.5, 13.0f),
                        ),
                    ),
                    PropertyFactory.circleOpacity(0.28f),
                    PropertyFactory.circleBlur(0.65f),
                    PropertyFactory.visibility(catalogVisibility),
                )
            },
        )
    } else {
        existingDotGlow.setProperties(PropertyFactory.visibility(catalogVisibility))
    }

    // 2b. Crisp, lively category-colored overview dots at z=4..11.8 (gold ring on Michelin venues)
    val existingDots = style.getLayerAs<CircleLayer>(GLOBAL_PMTILES_DOTS_LAYER_ID)
    if (existingDots == null) {
        val dotsLayer = CircleLayer(GLOBAL_PMTILES_DOTS_LAYER_ID, GLOBAL_PMTILES_SOURCE_ID).apply {
            setSourceLayer(GLOBAL_PMTILES_SOURCE_LAYER)
            minZoom = 4f
            maxZoom = 11.8f
            setProperties(
                PropertyFactory.circleColor(
                    Expression.switchCase(
                        Expression.has("m"),
                        Expression.literal("#D9264B"),
                        Expression.match(
                            Expression.get("c"),
                            Expression.literal("#14A882"),
                            Expression.stop("CAFE", "#B86E42"),
                            Expression.stop("RESTAURANT", "#14A882"),
                            Expression.stop("BAKERY", "#F5A524"),
                            Expression.stop("DESSERT", "#F25C93"),
                            Expression.stop("ROOFTOP", "#4F82E8"),
                            Expression.stop("STREET_FOOD", "#FF6B3D"),
                            Expression.stop("BRUNCH", "#6FB85C"),
                        ),
                    ),
                ),
                PropertyFactory.circleRadius(
                    Expression.interpolate(
                        Expression.linear(),
                        Expression.zoom(),
                        Expression.stop(4, 3.6f),
                        Expression.stop(8, 5.2f),
                        Expression.stop(11.5, 7.6f),
                    ),
                ),
                PropertyFactory.circleStrokeColor(
                    Expression.switchCase(
                        Expression.has("m"),
                        Expression.literal("#FFD166"),
                        Expression.literal("#FFFFFF"),
                    ),
                ),
                PropertyFactory.circleStrokeWidth(
                    Expression.switchCase(
                        Expression.has("m"),
                        Expression.literal(2.4f),
                        Expression.literal(1.4f),
                    ),
                ),
                PropertyFactory.circleOpacity(0.95f),
                PropertyFactory.visibility(catalogVisibility),
            )
        }
        style.addLayer(dotsLayer)
    } else {
        existingDots.setProperties(PropertyFactory.visibility(catalogVisibility))
    }

    // 3. Detailed vibrant teardrop pins from z >= 11.2 (true 1:1 dp via bitmap.density + golden Michelin star pin)
    val pinIconScale = 0.92f
    val existingPins = style.getLayerAs<SymbolLayer>(GLOBAL_PMTILES_PINS_LAYER_ID)
    if (existingPins == null) {
        val pinsLayer = SymbolLayer(GLOBAL_PMTILES_PINS_LAYER_ID, GLOBAL_PMTILES_SOURCE_ID).apply {
            setSourceLayer(GLOBAL_PMTILES_SOURCE_LAYER)
            minZoom = 11.2f
            setProperties(
                PropertyFactory.iconImage(
                    Expression.switchCase(
                        Expression.has("m"),
                        Expression.literal(MapMarkerIconFactory.MICHELIN_ICON_ID),
                        Expression.match(
                            Expression.get("c"),
                            Expression.literal(MapMarkerIconFactory.iconIdFor(PlaceCategory.RESTAURANT, isSaved = false, isVisited = false, isSelected = false)),
                            Expression.stop("CAFE", MapMarkerIconFactory.iconIdFor(PlaceCategory.CAFE, isSaved = false, isVisited = false, isSelected = false)),
                            Expression.stop("RESTAURANT", MapMarkerIconFactory.iconIdFor(PlaceCategory.RESTAURANT, isSaved = false, isVisited = false, isSelected = false)),
                            Expression.stop("BAKERY", MapMarkerIconFactory.iconIdFor(PlaceCategory.BAKERY, isSaved = false, isVisited = false, isSelected = false)),
                            Expression.stop("DESSERT", MapMarkerIconFactory.iconIdFor(PlaceCategory.DESSERT, isSaved = false, isVisited = false, isSelected = false)),
                            Expression.stop("ROOFTOP", MapMarkerIconFactory.iconIdFor(PlaceCategory.ROOFTOP, isSaved = false, isVisited = false, isSelected = false)),
                            Expression.stop("STREET_FOOD", MapMarkerIconFactory.iconIdFor(PlaceCategory.STREET_FOOD, isSaved = false, isVisited = false, isSelected = false)),
                            Expression.stop("BRUNCH", MapMarkerIconFactory.iconIdFor(PlaceCategory.BRUNCH, isSaved = false, isVisited = false, isSelected = false)),
                        ),
                    ),
                ),
                PropertyFactory.iconSize(pinIconScale),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconAllowOverlap(false),
                PropertyFactory.symbolSortKey(
                    Expression.switchCase(
                        Expression.has("m"),
                        Expression.literal(0),
                        Expression.subtract(
                            Expression.literal(100),
                            Expression.coalesce(Expression.get("q"), Expression.literal(25)),
                        ),
                    ),
                ),
                PropertyFactory.visibility(catalogVisibility),
            )
        }
        style.addLayer(pinsLayer)
    } else {
        existingPins.setProperties(PropertyFactory.visibility(catalogVisibility))
    }
}

private fun extractGlobalCatalogPinStub(
    feature: Feature,
    fallbackLatLng: LatLng,
): GlobalCatalogPinStub? {
    val id = feature.getStringProperty("id")?.takeIf { it.isNotBlank() } ?: return null
    val name = feature.getStringProperty("n")?.takeIf { it.isNotBlank() } ?: return null
    val catStr = feature.getStringProperty("c")
    val category = PlaceCategory.entries.firstOrNull { it.name.equals(catStr, ignoreCase = true) }
        ?: PlaceCategory.RESTAURANT
    val priceStr = feature.getStringProperty("p")
    val priceTier = PriceTier.entries.firstOrNull { it.name.equals(priceStr, ignoreCase = true) }
        ?: PriceTier.MODERATE
    val countryCode = feature.getStringProperty("cc")?.takeIf { it.length == 2 } ?: "US"
    val michelin = feature.getStringProperty("m")?.takeIf { it.isNotBlank() }
    val ratingTenths = feature.getNumberProperty("r")?.toDouble()
    val rating = ratingTenths?.let { (it / 10.0).coerceIn(1.0, 5.0) }
    val pt = feature.geometry() as? Point
    val lat = pt?.latitude() ?: fallbackLatLng.latitude
    val lng = pt?.longitude() ?: fallbackLatLng.longitude
    return GlobalCatalogPinStub(
        id = id,
        name = name,
        category = category,
        priceTier = priceTier,
        countryCode = countryCode,
        latitude = lat,
        longitude = lng,
        michelinAward = michelin,
        communityRating = rating,
    )
}

private fun findNearestPlace(clicked: LatLng, places: List<Place>): Place? {
    val thresholdDegrees = 0.008 // ~800m tap snap radius
    return places
        .map { it to hypot(it.latitude - clicked.latitude, it.longitude - clicked.longitude) }
        .filter { it.second <= thresholdDegrees }
        .minByOrNull { it.second }
        ?.first
}
