package com.starnook.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.components.EmptyStateView
import com.starnook.app.ui.components.PlaceDiscoveryCard
import com.starnook.app.ui.components.iconVector

@Composable
fun DiscoverScreen(
    state: StarNookUiState,
    onOpenSearch: () -> Unit,
    onOpenAddPlace: () -> Unit,
    onOpenPlace: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onSelectCategory: (PlaceCategory?) -> Unit,
    onSelectCity: (String?) -> Unit,
    onSelectPrice: (PriceTier?) -> Unit,
    onClearFilters: () -> Unit,
) {
    val filteredPlaces = remember(state.places, state.filter) {
        state.filteredPlaces()
    }
    val hasActiveFilter = state.filter.selectedCategory != null ||
        state.filter.selectedCity != null ||
        state.filter.selectedPriceTier != null ||
        state.filter.query.isNotBlank()

    val aspectRatios = remember { listOf(0.86f, 1.05f, 0.78f, 0.96f) }

    if (!state.isReady) {
        DiscoverSkeletonState()
        return
    }

    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Adaptive(minSize = 164.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalItemSpacing = 12.dp,
    ) {
        item(span = StaggeredGridItemSpan.FullLine) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "StarNook",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Exploring ${state.filter.selectedCity ?: state.preferences.homeCity}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onOpenAddPlace) {
                        Icon(
                            imageVector = Icons.Outlined.AddLocationAlt,
                            contentDescription = "Add custom place",
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenSearch),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Search cafés, restaurants, cities...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (hasActiveFilter) {
                        item {
                            FilterChip(
                                selected = false,
                                onClick = onClearFilters,
                                leadingIcon = {
                                    Icon(Icons.Outlined.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("Reset") },
                            )
                        }
                    }
                    items(PlaceCategory.entries) { category ->
                        FilterChip(
                            selected = state.filter.selectedCategory == category,
                            onClick = { onSelectCategory(category) },
                            leadingIcon = {
                                Icon(
                                    imageVector = category.iconVector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(category.pluralName) },
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.availableCities) { city ->
                        FilterChip(
                            selected = state.filter.selectedCity == city,
                            onClick = { onSelectCity(city) },
                            label = { Text(city) },
                        )
                    }
                    items(PriceTier.entries.take(3)) { tier ->
                        FilterChip(
                            selected = state.filter.selectedPriceTier == tier,
                            onClick = { onSelectPrice(tier) },
                            label = { Text(tier.symbol) },
                        )
                    }
                }
            }
        }

        if (!hasActiveFilter && state.recommendations.isNotEmpty()) {
            item(span = StaggeredGridItemSpan.FullLine) {
                Column(modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        text = "Picked for your taste",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Based on your interests and logged visits",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.recommendations.take(8), key = { it.place.id }) { rec ->
                            PlaceDiscoveryCard(
                                placeState = state.stateFor(rec.place),
                                aspectRatio = 1.05f,
                                onClick = { onOpenPlace(rec.place.id) },
                                onToggleSave = { onToggleSave(rec.place.id) },
                                reasonBadge = rec.reason,
                                modifier = Modifier.width(204.dp),
                            )
                        }
                    }
                }
            }
        }

        item(span = StaggeredGridItemSpan.FullLine) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (hasActiveFilter) "Matching places (${filteredPlaces.size})" else "Explore all places",
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        }

        if (filteredPlaces.isEmpty()) {
            item(span = StaggeredGridItemSpan.FullLine) {
                EmptyStateView(
                    icon = Icons.Outlined.TravelExplore,
                    title = "No places match these filters",
                    message = "Reset your filters or add a local spot yourself.",
                    actionLabel = if (hasActiveFilter) "Clear filters" else "Add a place",
                    onAction = if (hasActiveFilter) onClearFilters else onOpenAddPlace,
                )
            }
        } else {
            itemsIndexed(
                items = filteredPlaces,
                key = { _, place -> place.id },
            ) { index, place ->
                PlaceDiscoveryCard(
                    placeState = state.stateFor(place),
                    aspectRatio = aspectRatios[index % aspectRatios.size],
                    onClick = { onOpenPlace(place.id) },
                    onToggleSave = { onToggleSave(place.id) },
                )
            }
        }
    }
}

@Composable
private fun DiscoverSkeletonState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .width(140.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(2) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(220.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(2) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(190.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
            }
        }
    }
}
