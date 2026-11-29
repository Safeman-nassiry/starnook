package com.starnook.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.starnook.app.R
import com.starnook.app.core.PlaceShareFormatter
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.components.PlaceArtworkBanner
import com.starnook.app.ui.feed.FeaturedExperienceFeed
import com.starnook.app.ui.i18n.localizedCategoryLabel
import com.starnook.app.ui.theme.BrandBrunswick
import com.starnook.app.ui.theme.BrandEmerald
import com.starnook.app.ui.theme.BrandPolar
import com.starnook.app.ui.theme.SuperstarGold
import java.util.Locale

@Composable
fun CreatorProfileScreen(
    authorName: String,
    authorHandle: String,
    authorInitials: String,
    cityFocus: String,
    state: StarNookUiState,
    onBack: () -> Unit,
    onOpenPlace: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
) {
    val context = LocalContext.current
    val normalizedHandle = authorHandle.trim()
    val canFollow = normalizedHandle.startsWith("@") &&
        !normalizedHandle.equals(state.preferences.handle, ignoreCase = true)
    val isFollowing = normalizedHandle in state.preferences.followedHandles

    val matchingHighlights = remember(normalizedHandle) {
        FeaturedExperienceFeed.highlights.filter {
            it.authorHandle.equals(normalizedHandle, ignoreCase = true) ||
                it.authorName.equals(authorName, ignoreCase = true)
        }
    }

    val authorPlaces = remember(state.places, matchingHighlights, cityFocus) {
        val highlightIds = matchingHighlights.map { it.placeId }.toSet()
        val highlighted = state.places.filter { it.id in highlightIds }
        val cityPlaces = if (cityFocus.isNotBlank()) {
            state.places
                .filter { it.id !in highlightIds && it.city.equals(cityFocus, ignoreCase = true) }
                .sortedByDescending { (it.photoPaths.isNotEmpty().compareTo(false) * 10.0) + (it.communityRating ?: 3.5) }
                .take(24)
        } else {
            emptyList()
        }
        highlighted + cityPlaces
    }

    val avgRating = remember(authorPlaces) {
        val ratings = authorPlaces.mapNotNull { it.communityRating }
        if (ratings.isEmpty()) null else ratings.average()
    }
    val photoCount = remember(authorPlaces) {
        authorPlaces.count { it.photoPaths.isNotEmpty() || FeaturedExperienceFeed.highlightFor(it.id) != null }
    }
    val bioText = remember(matchingHighlights, cityFocus, authorName) {
        matchingHighlights.firstOrNull()?.caption
            ?: if (cityFocus.isNotBlank()) {
                "Curated cafés, restaurants & neighborhood favorites around $cityFocus."
            } else {
                "Curated food & coffee discoveries shared on StarNook by $authorName."
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = authorName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = normalizedHandle.ifBlank { cityFocus },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = {
                    val shareText = PlaceShareFormatter.formatCreatorProfileShare(
                        authorName = authorName,
                        authorHandle = normalizedHandle.ifBlank { cityFocus },
                        cityFocus = cityFocus,
                        spotCount = authorPlaces.size,
                    )
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(intent, authorName))
                },
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = stringResource(R.string.share_place),
                )
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            // Profile Hero
            item(key = "creator_hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(BrandBrunswick, BrandEmerald))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = authorInitials.ifBlank { authorName.take(2).uppercase() },
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = BrandPolar,
                            )
                        }

                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            CreatorStatColumn(value = "${authorPlaces.size}", label = "Spots")
                            CreatorStatColumn(
                                value = avgRating?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                                label = "Avg ★",
                            )
                            CreatorStatColumn(value = "$photoCount", label = "Photos")
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = authorName,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            )
                            if (matchingHighlights.isNotEmpty()) {
                                Icon(
                                    imageVector = Icons.Outlined.Verified,
                                    contentDescription = null,
                                    tint = BrandEmerald,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (cityFocus.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = cityFocus,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = bioText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (canFollow) {
                            if (isFollowing) {
                                OutlinedButton(
                                    onClick = { onToggleFollow(normalizedHandle) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text(stringResource(R.string.following_state))
                                }
                            } else {
                                Button(
                                    onClick = { onToggleFollow(normalizedHandle) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                ) {
                                    Text(stringResource(R.string.follow_action))
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val shareText = PlaceShareFormatter.formatCreatorProfileShare(
                                    authorName = authorName,
                                    authorHandle = normalizedHandle.ifBlank { cityFocus },
                                    cityFocus = cityFocus,
                                    spotCount = authorPlaces.size,
                                )
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, authorName))
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.share_place))
                        }
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }

            // Spots shared by this author/page
            items(authorPlaces, key = { it.id }) { place ->
                val placeState = state.stateFor(place)
                val rating = placeState.latestVisit?.personalScore ?: place.communityRating
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenPlace(place.id) },
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlaceArtworkBanner(
                            place = place,
                            userPhotoPath = placeState.primaryPhotoPath,
                            thumbnailMode = true,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = place.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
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
                            if (rating != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = SuperstarGold,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = String.format(Locale.US, "%.1f", rating),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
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

@Composable
private fun CreatorStatColumn(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
