package com.starnook.app.ui.components

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BakeryDining
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BrunchDining
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.Fastfood
import androidx.compose.material.icons.outlined.Icecream
import androidx.compose.material.icons.outlined.Nightlife
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import coil3.size.Size
import com.starnook.app.R
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceWithUserState
import com.starnook.app.domain.model.RankingTier
import com.starnook.app.ui.feed.FeaturedExperienceFeed
import com.starnook.app.ui.i18n.localizedCategoryLabel
import com.starnook.app.ui.theme.ScoreMutedLight
import com.starnook.app.ui.theme.ScoreSaffronLight
import com.starnook.app.ui.theme.ScoreSageLight
import java.io.File
import java.util.Locale

@Composable
fun StarNookBrandWordmark(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onBackground,
) {
    Image(
        painter = painterResource(id = R.drawable.ic_starnook_wordmark),
        contentDescription = "starnook",
        colorFilter = ColorFilter.tint(tint),
        contentScale = ContentScale.Fit,
        modifier = modifier.height(25.dp),
    )
}

fun isRemoteImageUrl(path: String?): Boolean =
    !path.isNullOrBlank() && (path.startsWith("https://", ignoreCase = true) || path.startsWith("http://", ignoreCase = true))

private val WIKIMEDIA_THUMB_SIZE_REGEX = Regex("""/(\d+)px-""")

/**
 * Downsizes Wikimedia Commons thumbnail URLs (e.g. 960px -> 400px) for compact cards/thumbnails
 * so mobile downloads drop by ~70% and render almost instantly.
 */
fun optimizeImageUrl(path: String, thumbnailMode: Boolean): String {
    if (!thumbnailMode || !isRemoteImageUrl(path)) return path
    val lower = path.lowercase(Locale.US)
    if (lower.contains("wikimedia.org/wikipedia/commons/thumb/")) {
        return WIKIMEDIA_THUMB_SIZE_REGEX.replace(path, "/400px-")
    }
    return path
}

fun buildStarnookImageRequest(
    context: Context,
    path: String,
    thumbnailMode: Boolean = false,
): ImageRequest {
    val resolvedUrl = optimizeImageUrl(path, thumbnailMode)
    val builder = ImageRequest.Builder(context)
        .data(if (isRemoteImageUrl(resolvedUrl)) resolvedUrl else File(path))
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .precision(Precision.INEXACT)
        .crossfade(120)
    if (thumbnailMode) {
        builder.size(Size(420, 420))
    } else {
        builder.size(Size(1080, 1080))
    }
    if (isRemoteImageUrl(resolvedUrl)) {
        builder.httpHeaders(
            NetworkHeaders.Builder()
                .set("User-Agent", "StarNook/${com.starnook.app.BuildConfig.VERSION_NAME} (https://github.com/Safeman-nassiry/starnook; Android)")
                .build(),
        )
    }
    return builder.build()
}

fun prefetchPlacePhotos(
    context: Context,
    photoUrls: List<String>,
    thumbnailMode: Boolean = true,
) {
    if (photoUrls.isEmpty()) return
    val loader = SingletonImageLoader.get(context)
    photoUrls.asSequence()
        .filter { isRemoteImageUrl(it) }
        .distinct()
        .take(16)
        .forEach { url ->
            loader.enqueue(buildStarnookImageRequest(context, url, thumbnailMode = thumbnailMode))
        }
}

@Composable
fun rememberStarnookImageRequest(
    path: String,
    thumbnailMode: Boolean = false,
): ImageRequest {
    val context = LocalContext.current
    return remember(path, thumbnailMode) {
        buildStarnookImageRequest(context, path, thumbnailMode = thumbnailMode)
    }
}

fun PlaceCategory.iconVector(): ImageVector = when (this) {
    PlaceCategory.CAFE -> Icons.Outlined.Coffee
    PlaceCategory.RESTAURANT -> Icons.Outlined.Restaurant
    PlaceCategory.BAKERY -> Icons.Outlined.BakeryDining
    PlaceCategory.DESSERT -> Icons.Outlined.Icecream
    PlaceCategory.BRUNCH -> Icons.Outlined.BrunchDining
    PlaceCategory.STREET_FOOD -> Icons.Outlined.Fastfood
    PlaceCategory.ROOFTOP -> Icons.Outlined.Nightlife
}

@Composable
fun PersonalScoreBadge(
    score: Double,
    tier: RankingTier?,
    modifier: Modifier = Modifier,
) {
    val badgeColor = when {
        tier == RankingTier.LOVED || score >= 7.6 -> ScoreSageLight
        tier == RankingTier.GOOD || score >= 5.0 -> ScoreSaffronLight
        else -> ScoreMutedLight
    }
    val formatted = String.format(Locale.US, "%.1f", score)
    val scoreDesc = stringResource(R.string.cd_personal_score, formatted)
    Surface(
        modifier = modifier.semantics {
            contentDescription = scoreDesc
        },
        shape = RoundedCornerShape(50),
        color = badgeColor,
        contentColor = Color.White,
    ) {
        Text(
            text = formatted,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun PlaceArtworkBanner(
    place: Place,
    userPhotoPath: String?,
    modifier: Modifier = Modifier,
    thumbnailMode: Boolean = false,
) {
    val baseColor = Color(place.accentColorHex.toInt())
    val darker = Color(
        red = (baseColor.red * 0.68f).coerceIn(0f, 1f),
        green = (baseColor.green * 0.68f).coerceIn(0f, 1f),
        blue = (baseColor.blue * 0.68f).coerceIn(0f, 1f),
        alpha = 1f,
    )

    Box(
        modifier = modifier.background(
            brush = Brush.linearGradient(listOf(baseColor, darker)),
        ),
        contentAlignment = Alignment.Center,
    ) {
        val hasLocal = !userPhotoPath.isNullOrBlank() && !isRemoteImageUrl(userPhotoPath) && File(userPhotoPath).exists()
        val hasRemote = isRemoteImageUrl(userPhotoPath)
        val bundledRes = FeaturedExperienceFeed.fallbackDrawableFor(place)
        if (hasLocal || hasRemote) {
            var isLoadingRemote by remember(userPhotoPath) { mutableStateOf(hasRemote) }
            val fallbackPainter = bundledRes?.let { painterResource(id = it) }
            AsyncImage(
                model = rememberStarnookImageRequest(userPhotoPath!!, thumbnailMode = thumbnailMode),
                contentDescription = place.name,
                contentScale = ContentScale.Crop,
                placeholder = fallbackPainter,
                error = fallbackPainter,
                onSuccess = { isLoadingRemote = false },
                onError = { isLoadingRemote = false },
                modifier = Modifier.fillMaxSize(),
            )
            if (isLoadingRemote && fallbackPainter == null) {
                val shimmer = rememberInfiniteTransition(label = "photoShimmer")
                val shift by shimmer.animateFloat(
                    initialValue = -200f,
                    targetValue = 600f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 950, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                    label = "shimmerShift",
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.04f),
                                    Color.White.copy(alpha = 0.22f),
                                    Color.White.copy(alpha = 0.04f),
                                ),
                                start = Offset(shift, 0f),
                                end = Offset(shift + 220f, 220f),
                            ),
                        ),
                )
            }
        } else if (bundledRes != null) {
            Image(
                painter = painterResource(id = bundledRes),
                contentDescription = place.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.22f),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = place.category.iconVector(),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = place.neighborhood,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaceDiscoveryCard(
    placeState: PlaceWithUserState,
    aspectRatio: Float,
    onClick: () -> Unit,
    onToggleSave: () -> Unit,
    modifier: Modifier = Modifier,
    reasonBadge: String? = null,
) {
    val place = placeState.place
    val firstPhoto = placeState.primaryPhotoPath
    val bookmarkTint by animateColorAsState(
        targetValue = if (placeState.isWantToTry) MaterialTheme.colorScheme.primary else Color.White,
        label = "bookmarkTint",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio),
            ) {
                PlaceArtworkBanner(
                    place = place,
                    userPhotoPath = firstPhoto,
                    modifier = Modifier.fillMaxSize(),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    val score = placeState.latestVisit?.personalScore
                    if (score != null) {
                        PersonalScoreBadge(score = score, tier = placeState.latestVisit.tier)
                    } else {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.42f),
                        ) {
                            Text(
                                text = place.communityRating?.let { "★ $it" } ?: place.localizedCategoryLabel(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.35f),
                        modifier = Modifier.size(48.dp),
                    ) {
                        IconButton(onClick = onToggleSave) {
                            Icon(
                                imageVector = if (placeState.isWantToTry) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (placeState.isWantToTry) {
                                    "Remove ${place.name} from Want to Try"
                                } else {
                                    "Save ${place.name} to Want to Try"
                                },
                                tint = bookmarkTint,
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${place.locationLabel()} · ${place.priceTier.symbol}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!reasonBadge.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = reasonBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                } else if (place.cuisines.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        place.cuisines.take(2).forEach { cuisine ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Text(
                                    text = cuisine,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(64.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun ConfirmDestructiveDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White,
                ),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
