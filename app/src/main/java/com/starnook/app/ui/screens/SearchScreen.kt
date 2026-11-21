package com.starnook.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.components.EmptyStateView
import com.starnook.app.ui.components.PersonalScoreBadge
import com.starnook.app.ui.components.PlaceArtworkBanner
import com.starnook.app.ui.components.iconVector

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
) {
    val results = remember(state.places, state.filter) { state.filteredPlaces() }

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
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            OutlinedTextField(
                value = state.filter.query,
                onValueChange = onQueryChange,
                placeholder = { Text("Name, neighborhood, cuisine, city...") },
                singleLine = true,
                trailingIcon = {
                    if (state.filter.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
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
                    label = { Text(category.displayName) },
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
                    label = { Text("${tier.symbol} · ${tier.label}") },
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (results.isEmpty()) {
            EmptyStateView(
                icon = Icons.Outlined.SearchOff,
                title = "No matching places found",
                message = "Try another keyword or add this spot to your StarNook catalog.",
                actionLabel = "Add custom place",
                onAction = onOpenAddCustomPlace,
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(results, key = { it.id }) { place ->
                    val placeState = state.stateFor(place)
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
                                userPhotoPath = placeState.latestVisit?.photoPaths?.firstOrNull(),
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
                                    text = "${place.category.displayName} · ${place.neighborhood}, ${place.city}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${place.priceTier.symbol} · ${place.cuisines.take(2).joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                    contentDescription = if (placeState.isWantToTry) "Remove from Want to Try" else "Save to Want to Try",
                                    tint = if (placeState.isWantToTry) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = onOpenAddCustomPlace,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                    ) {
                        Icon(Icons.Outlined.AddLocationAlt, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Missing a spot? Add it yourself")
                    }
                }
            }
        }
    }
}
