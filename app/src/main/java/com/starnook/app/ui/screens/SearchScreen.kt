package com.starnook.app.ui.screens

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.starnook.app.R
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.components.EmptyStateView
import com.starnook.app.ui.components.PersonalScoreBadge
import com.starnook.app.ui.components.PlaceArtworkBanner
import com.starnook.app.ui.components.iconVector
import com.starnook.app.ui.i18n.localizedCategoryLabel
import com.starnook.app.ui.i18n.localizedLabel
import com.starnook.app.ui.i18n.localizedName
import com.starnook.app.ui.location.LocationHelper
import com.starnook.app.ui.theme.SuperstarGold

private enum class SearchSortMode(val labelRes: Int) {
    RELEVANCE(R.string.sort_featured),
    NEAREST(R.string.sort_near_me),
    TOP_RATED(R.string.sort_top_rated),
}

@Composable
fun SearchScreen(
    state: StarNookUiState,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectCategory: (PlaceCategory?) -> Unit,
    onSelectCity: (String?) -> Unit,
    onSelectPrice: (PriceTier?) -> Unit,
    onOpenPlace: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onOpenAddCustomPlace: () -> Unit,
    onSearchLiveOnline: (query: String, cityHint: String) -> Unit = { _, _ -> },
    onDismissSyncMessage: () -> Unit = {},
) {
    val context = LocalContext.current
    var sortMode by remember { mutableStateOf(SearchSortMode.RELEVANCE) }
    var isBoardGridView by remember { mutableStateOf(true) }
    val recentSearches = remember { mutableStateListOf<String>() }
    var userCoords by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var locationHint by remember { mutableStateOf<String?>(null) }

    fun applyQuickQuery(term: String) {
        val cleaned = term.trim()
        if (cleaned.isNotBlank()) {
            recentSearches.remove(cleaned)
            recentSearches.add(0, cleaned)
            if (recentSearches.size > 6) recentSearches.removeAt(recentSearches.lastIndex)
        }
        onQueryChange(term)
    }

    fun fetchUserLocationForSort(enableNearestOnSuccess: Boolean) {
        LocationHelper.fetchCachedOrLiveLocation(
            context = context,
            onCached = { loc ->
                userCoords = loc.latitude to loc.longitude
                if (enableNearestOnSuccess) sortMode = SearchSortMode.NEAREST
            },
            onLive = { loc ->
                userCoords = loc.latitude to loc.longitude
                locationHint = null
                if (enableNearestOnSuccess) sortMode = SearchSortMode.NEAREST
            },
            onGpsDisabled = {
                locationHint = "Turn on device GPS to sort by distance."
            },
            onTimeout = {
                if (userCoords == null && enableNearestOnSuccess) {
                    locationHint = "GPS signal unavailable — showing featured places."
                }
            },
        )
    }

    LaunchedEffect(Unit) {
        if (LocationHelper.hasAnyLocationPermission(context)) {
            fetchUserLocationForSort(enableNearestOnSuccess = false)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchUserLocationForSort(enableNearestOnSuccess = true)
        } else {
            locationHint = "Location permission denied — showing default order."
        }
    }

    val results = remember(state.places, state.filter, sortMode, userCoords) {
        val base = state.filteredPlaces()
        when (sortMode) {
            SearchSortMode.RELEVANCE -> base
            SearchSortMode.TOP_RATED -> base.sortedByDescending { it.communityRating ?: 0.0 }
            SearchSortMode.NEAREST -> {
                val coords = userCoords
                if (coords == null) {
                    base
                } else {
                    base.sortedBy { place ->
                        LocationHelper.distanceKm(coords.first, coords.second, place.latitude, place.longitude)
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
            OutlinedTextField(
                value = state.filter.query,
                onValueChange = onQueryChange,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                singleLine = true,
                trailingIcon = {
                    if (state.filter.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = stringResource(R.string.cd_clear_search))
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            )
        }

        // Sort chips + Pinterest Board / List switcher
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = isBoardGridView,
                    onClick = { isBoardGridView = !isBoardGridView },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isBoardGridView) Icons.Outlined.Dashboard else Icons.AutoMirrored.Outlined.FormatListBulleted,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = {
                        Text(
                            if (isBoardGridView) {
                                stringResource(R.string.search_view_boards)
                            } else {
                                stringResource(R.string.search_view_list)
                            },
                        )
                    },
                )
            }
            items(SearchSortMode.entries) { mode ->
                FilterChip(
                    selected = sortMode == mode,
                    onClick = {
                        if (mode == SearchSortMode.NEAREST) {
                            if (LocationHelper.hasAnyLocationPermission(context)) {
                                if (!LocationHelper.isDeviceLocationEnabled(context)) {
                                    locationHint = context.getString(R.string.search_enable_gps_sort)
                                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                                } else {
                                    fetchUserLocationForSort(enableNearestOnSuccess = true)
                                    sortMode = SearchSortMode.NEAREST
                                }
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    ),
                                )
                            }
                        } else {
                            sortMode = mode
                            locationHint = null
                        }
                    },
                    leadingIcon = when (mode) {
                        SearchSortMode.NEAREST -> {
                            { Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        }
                        SearchSortMode.TOP_RATED -> {
                            { Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp), tint = SuperstarGold) }
                        }
                        SearchSortMode.RELEVANCE -> null
                    },
                    label = { Text(stringResource(mode.labelRes)) },
                )
            }
        }

        if (locationHint != null) {
            Text(
                text = locationHint.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(PlaceCategory.entries) { category ->
                FilterChip(
                    selected = state.filter.selectedCategory == category,
                    onClick = { onSelectCategory(category) },
                    leadingIcon = {
                        Icon(category.iconVector(), contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(category.localizedName()) },
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.availableCities) { city ->
                FilterChip(
                    selected = state.filter.selectedCity == city,
                    onClick = { onSelectCity(city) },
                    label = { Text(city) },
                )
            }
            items(PriceTier.entries) { tier ->
                FilterChip(
                    selected = state.filter.selectedPriceTier == tier,
                    onClick = { onSelectPrice(tier) },
                    label = { Text("${tier.symbol} · ${tier.localizedLabel()}") },
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // X-style "Trending in Morocco" pulse + Recent Searches when browsing
        if (state.filter.query.isBlank()) {
            val trendingTopics = listOf("Rabat Café", "Brunch", "Marrakech", "Bakery", "Rooftop", "Tangier")
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Whatshot,
                        contentDescription = null,
                        tint = SuperstarGold,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.search_trending_title),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(trendingTopics) { topic ->
                        FilterChip(
                            selected = false,
                            onClick = { applyQuickQuery(topic) },
                            label = { Text(topic) },
                        )
                    }
                }
                if (recentSearches.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.search_recent_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = { recentSearches.clear() }) {
                            Text(stringResource(R.string.search_clear_recent))
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(recentSearches) { item ->
                            FilterChip(
                                selected = false,
                                onClick = { applyQuickQuery(item) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = { Text(item) },
                            )
                        }
                    }
                }
            }
        }

        val syncBanner = state.liveSyncMessage
        if (!syncBanner.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clickable { onDismissSyncMessage() },
            ) {
                Text(
                    text = syncBanner,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        if (results.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EmptyStateView(
                    icon = Icons.Outlined.SearchOff,
                    title = stringResource(R.string.search_empty_title),
                    message = stringResource(R.string.search_empty_msg),
                    actionLabel = stringResource(R.string.search_add_custom),
                    onAction = onOpenAddCustomPlace,
                )
                if (state.filter.query.isNotBlank()) {
                    Button(
                        onClick = {
                            onSearchLiveOnline(
                                state.filter.query,
                                state.filter.selectedCity ?: state.preferences.homeCity,
                            )
                        },
                        enabled = !state.isSyncingLivePlaces,
                    ) {
                        if (state.isSyncingLivePlaces) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (state.isSyncingLivePlaces) {
                                stringResource(R.string.syncing_live_spots)
                            } else {
                                stringResource(R.string.search_online_osm)
                            },
                        )
                    }
                }
            }
        } else if (isBoardGridView) {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(2),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalItemSpacing = 10.dp,
            ) {
                itemsIndexed(results, key = { _, p -> p.id }) { idx, place ->
                    val placeState = state.stateFor(place)
                    val pinRatio = when (idx % 3) {
                        0 -> 0.80f
                        1 -> 1.05f
                        else -> 0.92f
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                if (state.filter.query.isNotBlank()) applyQuickQuery(state.filter.query)
                                onOpenPlace(place.id)
                            },
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(pinRatio),
                            ) {
                                PlaceArtworkBanner(
                                    place = place,
                                    userPhotoPath = placeState.primaryPhotoPath,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (placeState.isWantToTry) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        Color.Black.copy(alpha = 0.62f)
                                    },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .clip(RoundedCornerShape(50))
                                        .clickable { onToggleSave(place.id) },
                                ) {
                                    Text(
                                        text = if (placeState.isWantToTry) {
                                            stringResource(R.string.pin_saved)
                                        } else {
                                            stringResource(R.string.pin_save)
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (placeState.isWantToTry) MaterialTheme.colorScheme.onPrimary else Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                                val score = placeState.latestVisit?.personalScore ?: place.communityRating
                                if (score != null) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color.Black.copy(alpha = 0.62f),
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(8.dp),
                                    ) {
                                        Text(
                                            text = "★ ${String.format(java.util.Locale.US, "%.1f", score)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Text(
                                    text = place.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${place.localizedCategoryLabel()} · ${place.city}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                item(span = StaggeredGridItemSpan.FullLine) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 8.dp),
                    ) {
                        if (state.filter.query.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    onSearchLiveOnline(
                                        state.filter.query,
                                        state.filter.selectedCity ?: state.preferences.homeCity,
                                    )
                                },
                                enabled = !state.isSyncingLivePlaces,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (state.isSyncingLivePlaces) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Outlined.Public, contentDescription = null)
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (state.isSyncingLivePlaces) {
                                        stringResource(R.string.syncing_live_spots)
                                    } else {
                                        stringResource(R.string.search_online_osm)
                                    },
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenAddCustomPlace,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.AddLocationAlt, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.search_missing_spot))
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(results, key = { it.id }) { place ->
                    val placeState = state.stateFor(place)
                    val distanceText = userCoords?.let { (uLat, uLon) ->
                        LocationHelper.formatDistanceLabel(
                            LocationHelper.distanceKm(uLat, uLon, place.latitude, place.longitude),
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenPlace(place.id) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlaceArtworkBanner(
                                place = place,
                                userPhotoPath = placeState.primaryPhotoPath,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = place.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${place.localizedCategoryLabel()} · ${place.locationLabel()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        append(place.priceTier.symbol)
                                        if (place.cuisines.isNotEmpty()) {
                                            append(" · ${place.cuisines.take(2).joinToString(", ")}")
                                        }
                                        if (distanceText != null) {
                                            append(" · $distanceText")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            val score = placeState.latestVisit?.personalScore
                            if (score != null) {
                                PersonalScoreBadge(score = score, tier = placeState.latestVisit.tier)
                                Spacer(Modifier.width(4.dp))
                            }
                            IconButton(onClick = { onToggleSave(place.id) }) {
                                Icon(
                                    imageVector = if (placeState.isWantToTry) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = if (placeState.isWantToTry) {
                                        stringResource(R.string.cd_remove_want_to_try)
                                    } else {
                                        stringResource(R.string.cd_save_want_to_try)
                                    },
                                    tint = if (placeState.isWantToTry) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                item {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 8.dp),
                    ) {
                        if (state.filter.query.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    onSearchLiveOnline(
                                        state.filter.query,
                                        state.filter.selectedCity ?: state.preferences.homeCity,
                                    )
                                },
                                enabled = !state.isSyncingLivePlaces,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (state.isSyncingLivePlaces) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Outlined.Public, contentDescription = null)
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (state.isSyncingLivePlaces) {
                                        stringResource(R.string.syncing_live_spots)
                                    } else {
                                        stringResource(R.string.search_online_osm)
                                    },
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenAddCustomPlace,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.AddLocationAlt, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.search_missing_spot))
                        }
                    }
                }
            }
        }
    }
}
