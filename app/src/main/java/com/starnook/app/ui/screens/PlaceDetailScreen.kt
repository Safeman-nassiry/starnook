package com.starnook.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.starnook.app.R
import com.starnook.app.core.PlaceShareFormatter
import com.starnook.app.core.StoryCardTheme
import com.starnook.app.core.StoryShareCardRenderer
import com.starnook.app.ui.components.StoryShareCustomizerSheet
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.components.ConfirmDestructiveDialog
import com.starnook.app.ui.components.EmptyStateView
import com.starnook.app.ui.components.PersonalScoreBadge
import com.starnook.app.ui.components.PlaceArtworkBanner
import com.starnook.app.ui.components.PlaceDiscoveryCard
import com.starnook.app.ui.components.isRemoteImageUrl
import com.starnook.app.ui.components.rememberStarnookImageRequest
import com.starnook.app.ui.i18n.localizedAttribution
import com.starnook.app.ui.i18n.localizedBadgeLabel
import com.starnook.app.ui.i18n.localizedCategoryLabel
import com.starnook.app.ui.i18n.localizedLabel
import com.starnook.app.ui.i18n.localizedName
import com.starnook.app.ui.i18n.localizedPluralName
import com.starnook.app.ui.theme.BrandEmerald
import com.starnook.app.ui.theme.SuperstarGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PlaceDetailScreen(
    placeId: String,
    state: StarNookUiState,
    onBack: () -> Unit,
    onToggleWantToTry: (String) -> Unit,
    onLogOrEditVisit: (placeId: String, visitId: String?) -> Unit,
    onDeleteVisit: (String) -> Unit,
    onToggleCollectionMembership: (collectionId: String, placeId: String) -> Unit,
    onCreateCollection: (title: String, description: String, accentHex: Long) -> Unit,
    onAddComment: (placeId: String, body: String, parentCommentId: String?) -> Unit,
    onDeleteComment: (commentId: String) -> Unit,
    onToggleCommentLike: (commentId: String) -> Unit = {},
    onOpenPlace: (String) -> Unit,
    onEditCustomPlace: (String) -> Unit = {},
    onDeleteCustomPlace: (String) -> Unit = {},
    onReportPlace: (targetName: String, reason: String, details: String, onDone: () -> Unit) -> Unit = { _, _, _, done -> done() },
    onBlockHandle: (String) -> Unit = {},
    onStoryShared: () -> Unit = {},
) {
    val place = state.placesById[placeId]
    if (place == null) {
        EmptyStateView(
            icon = Icons.Outlined.Place,
            title = stringResource(R.string.place_unavailable_title),
            message = stringResource(R.string.place_unavailable_msg),
            actionLabel = stringResource(R.string.action_back),
            onAction = onBack,
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val placeState = state.stateFor(place)
    val visits = remember(state.visits, placeId) {
        state.visits.filter { it.placeId == placeId }.sortedByDescending { it.visitedAtEpochMs }
    }
    val placeComments = remember(state.comments, placeId, state.preferences.blockedHandles) {
        state.comments.filter { it.placeId == placeId && it.authorHandle !in state.preferences.blockedHandles }
    }
    val related = remember(state.places, place) {
        state.places
            .filter { it.id != place.id && (it.city == place.city || it.category == place.category) }
            .take(6)
    }

    val allViewablePhotos = remember(place.photoPaths, visits) {
        (place.photoPaths + visits.flatMap { it.photoPaths })
            .distinct()
            .filter { isRemoteImageUrl(it) || File(it).exists() }
    }

    val recommendationMatch = if (!state.preferences.labsSmartTasteInsights) {
        null
    } else {
        state.recommendations.firstOrNull { it.place.id == place.id }?.reason ?: run {
            val cats = place.allCategories()
            val matchedCat = cats.firstOrNull { it in state.preferences.preferredCategories }
            when {
                matchedCat != null && place.city.equals(state.preferences.homeCity, ignoreCase = true) ->
                    stringResource(R.string.place_match_home_city, matchedCat.localizedName(), place.city)
                matchedCat != null ->
                    stringResource(R.string.place_match_interest, matchedCat.localizedPluralName())
                place.city.equals(state.preferences.homeCity, ignoreCase = true) ->
                    stringResource(R.string.place_match_home_city, place.category.localizedName(), place.city)
                else -> null
            }
        }
    }
    val localizedCategoryLabel = place.localizedCategoryLabel()

    var showCollectionSheet by remember { mutableStateOf(false) }
    var showStoryStudio by remember { mutableStateOf(false) }
    var visitPendingDelete by remember { mutableStateOf<String?>(null) }
    var commentPendingDelete by remember { mutableStateOf<String?>(null) }
    var commentPendingReport by remember { mutableStateOf<com.starnook.app.domain.model.PlaceComment?>(null) }
    var confirmDeletePlace by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var galleryStartIndex by remember { mutableStateOf<Int?>(null) }
    var commentDraft by remember { mutableStateOf("") }
    var replyingToComment by remember { mutableStateOf<com.starnook.app.domain.model.PlaceComment?>(null) }

    val topLevelComments = remember(placeComments) {
        placeComments.filter { it.parentCommentId == null }
    }
    val repliesByParentId = remember(placeComments) {
        placeComments
            .filter { it.parentCommentId != null }
            .sortedBy { it.createdAtEpochMs }
            .groupBy { it.parentCommentId }
    }

    val reportSubmittedText = stringResource(R.string.report_submitted_msg)

    fun openExternalMaps() {
        val geoUri =
            "geo:${place.latitude},${place.longitude}?q=${place.latitude},${place.longitude}(${Uri.encode(place.name)})".toUri()
        val geoIntent = Intent(Intent.ACTION_VIEW, geoUri)
        val opened = runCatching {
            context.startActivity(geoIntent)
            true
        }.getOrDefault(false)
        if (!opened) {
            val webUri =
                "https://www.google.com/maps/search/?api=1&query=${place.latitude},${place.longitude}".toUri()
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webUri)) }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { scaffoldPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(scaffoldPadding),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clickable(enabled = allViewablePhotos.isNotEmpty()) {
                            galleryStartIndex = 0
                        },
                ) {
                    PlaceArtworkBanner(
                        place = place,
                        userPhotoPath = placeState.primaryPhotoPath,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.45f),
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back),
                                    tint = Color.White,
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.45f),
                        ) {
                            IconButton(
                                onClick = { showStoryStudio = true },
                            ) {
                                Icon(
                                    Icons.Outlined.Share,
                                    contentDescription = stringResource(R.string.share_place),
                                    tint = Color.White,
                                )
                            }
                        }
                    }

                    if (allViewablePhotos.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp),
                        ) {
                            Text(
                                text = "1/${allViewablePhotos.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = place.name,
                                style = MaterialTheme.typography.headlineMedium,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "$localizedCategoryLabel · ${place.locationLabel()} · ${place.priceTier.symbol}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val postInteraction = state.interactionFor(place.id)
                            val userStarScore = when {
                                postInteraction.isSuperstar -> 5.0
                                postInteraction.starRating != null -> postInteraction.starRating.toDouble()
                                else -> null
                            }
                            val baseRating = place.communityRating
                            val baseCount = place.communityReviewCount ?: 0
                            val liveRating = when {
                                baseRating != null && userStarScore != null && baseCount > 0 ->
                                    ((baseRating * baseCount) + userStarScore) / (baseCount + 1)
                                baseRating != null -> baseRating
                                userStarScore != null -> userStarScore
                                else -> null
                            }
                            val liveCount = baseCount + (if (userStarScore != null) 1 else 0)

                            if (liveRating != null) {
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = SuperstarGold,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = buildString {
                                                append(String.format(java.util.Locale.US, "%.1f/5", liveRating))
                                                if (liveCount > 0) append(" ($liveCount)")
                                                append(" · starnook")
                                            },
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    if (postInteraction.isSuperstar) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = SuperstarGold.copy(alpha = 0.2f),
                                        ) {
                                            Text(
                                                text = "Superstar ✨",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = SuperstarGold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    } else if (postInteraction.starRating != null) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                        ) {
                                            Text(
                                                text = "You: ${postInteraction.starRating}★",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        val score = placeState.latestVisit?.personalScore
                        if (score != null) {
                            PersonalScoreBadge(score = score, tier = placeState.latestVisit.tier)
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = "${place.source.localizedBadgeLabel()} · ${place.source.localizedAttribution()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }

                    if (recommendationMatch != null) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BrandEmerald.copy(alpha = 0.13f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = BrandEmerald,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${stringResource(R.string.place_taste_match_badge)} · $recommendationMatch",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    if (place.source == PlaceSource.USER_ADDED) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onEditCustomPlace(place.id) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.place_edit))
                            }
                            OutlinedButton(
                                onClick = { confirmDeletePlace = true },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Quick Practical Action Bar: Directions, Call, Website, Report
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AssistChip(
                            onClick = { openExternalMaps() },
                            leadingIcon = {
                                Icon(Icons.Outlined.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            label = { Text(stringResource(R.string.place_directions)) },
                        )
                        if (!place.phone.isNullOrBlank()) {
                            AssistChip(
                                onClick = {
                                    val sanitizedPhone = place.phone.filter { it.isDigit() || it in "+*#() -" }
                                    if (sanitizedPhone.isNotBlank()) {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_DIAL, "tel:$sanitizedPhone".toUri()))
                                        }
                                    }
                                },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Phone, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                label = { Text(stringResource(R.string.place_call)) },
                            )
                        }
                        if (!place.website.isNullOrBlank()) {
                            AssistChip(
                                onClick = {
                                    val candidate = if (place.website.startsWith("http://", ignoreCase = true) ||
                                        place.website.startsWith("https://", ignoreCase = true)
                                    ) {
                                        place.website
                                    } else {
                                        "https://${place.website}"
                                    }
                                    val parsed = runCatching { candidate.toUri() }.getOrNull()
                                    if (parsed != null && parsed.scheme?.lowercase() in setOf("http", "https") && !parsed.host.isNullOrBlank()) {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, parsed))
                                        }
                                    }
                                },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                label = { Text(stringResource(R.string.place_website)) },
                            )
                        }
                        AssistChip(
                            onClick = { showReportDialog = true },
                            leadingIcon = {
                                Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            label = { Text(stringResource(R.string.place_report)) },
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { onLogOrEditVisit(place.id, null) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                if (visits.isEmpty()) {
                                    stringResource(R.string.place_mark_visited)
                                } else {
                                    stringResource(R.string.place_log_another)
                                },
                            )
                        }
                        OutlinedButton(
                            onClick = { onToggleWantToTry(place.id) },
                        ) {
                            Icon(
                                imageVector = if (placeState.isWantToTry) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (placeState.isWantToTry) {
                                    stringResource(R.string.place_saved)
                                } else {
                                    stringResource(R.string.place_want_to_try)
                                },
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showCollectionSheet = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.CollectionsBookmark, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (placeState.collectionIds.isEmpty()) {
                                stringResource(R.string.place_add_collection)
                            } else {
                                pluralStringResource(R.plurals.place_in_collections, placeState.collectionIds.size, placeState.collectionIds.size)
                            },
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = place.description,
                        style = MaterialTheme.typography.bodyLarge,
                    )

                    if (place.photoPaths.size > 1) {
                        Spacer(Modifier.height(14.dp))
                        Text(stringResource(R.string.place_photos), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(place.photoPaths) { path ->
                                if (isRemoteImageUrl(path) || File(path).exists()) {
                                    AsyncImage(
                                        model = rememberStarnookImageRequest(path),
                                        contentDescription = place.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(110.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                val idx = allViewablePhotos.indexOf(path).coerceAtLeast(0)
                                                galleryStartIndex = idx
                                            },
                                    )
                                }
                            }
                        }
                    }

                    if (place.cuisines.isNotEmpty() || place.tags.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            (place.cuisines + place.tags).distinct().forEach { tag ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (!place.address.isNullOrBlank() || !place.openingHours.isNullOrBlank()) {
                        Spacer(Modifier.height(16.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (!place.address.isNullOrBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable { openExternalMaps() },
                                    ) {
                                        Icon(Icons.Outlined.Place, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(place.address, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                if (!place.openingHours.isNullOrBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(place.openingHours, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (visits.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(
                            text = stringResource(R.string.place_your_visits, visits.size),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
                items(visits, key = { it.id }) { visit ->
                    val dateLabel = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(visit.visitedAtEpochMs))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(dateLabel, style = MaterialTheme.typography.titleSmall)
                                    if (visit.tier != null) {
                                        Text(
                                            text = stringResource(R.string.place_personal_score_suffix, visit.tier.localizedLabel()),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (visit.personalScore != null) {
                                        PersonalScoreBadge(score = visit.personalScore, tier = visit.tier)
                                    }
                                    IconButton(onClick = { onLogOrEditVisit(place.id, visit.id) }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.cd_edit_visit))
                                    }
                                    IconButton(onClick = { visitPendingDelete = visit.id }) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = stringResource(R.string.cd_delete_visit),
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }

                            if (visit.favoriteDishes.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.visit_ordered_dishes, visit.favoriteDishes.joinToString(", ")),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }

                            if (visit.privateNote.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Icon(
                                            Icons.Outlined.Lock,
                                            contentDescription = stringResource(R.string.cd_private_note),
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = stringResource(R.string.visit_private_note_local),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(visit.privateNote, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            }

                            if (visit.photoPaths.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(visit.photoPaths) { path ->
                                        if (File(path).exists()) {
                                            AsyncImage(
                                                model = File(path),
                                                contentDescription = stringResource(R.string.cd_visit_photo),
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(96.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        val idx = allViewablePhotos.indexOf(path).coerceAtLeast(0)
                                                        galleryStartIndex = idx
                                                    },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.place_reviews_tips, placeComments.size),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.place_community_highlights),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    if (replyingToComment != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = BrandEmerald.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.replying_to_banner,
                                        replyingToComment?.authorHandle ?: "",
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BrandEmerald,
                                )
                                IconButton(
                                    onClick = { replyingToComment = null },
                                    modifier = Modifier.size(24.dp),
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_cancel_reply), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = commentDraft,
                            onValueChange = { commentDraft = it },
                            placeholder = { Text(stringResource(R.string.place_comment_hint)) },
                            singleLine = false,
                            maxLines = 3,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                if (commentDraft.isNotBlank()) {
                                    onAddComment(place.id, commentDraft, replyingToComment?.id)
                                    commentDraft = ""
                                    replyingToComment = null
                                }
                            },
                            enabled = commentDraft.isNotBlank(),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.cd_post_comment),
                                tint = if (commentDraft.isNotBlank()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }

            items(topLevelComments, key = { it.id }) { comment ->
                val childReplies = repliesByParentId[comment.id].orEmpty()
                val ownedHandles = remember(state.preferences.handle, state.preferences.linkedAccounts) {
                    (setOf(state.preferences.handle) + state.preferences.linkedAccounts.map { it.handle })
                        .map { it.lowercase() }
                        .toSet()
                }
                Column {
                    val canDeleteParent = comment.authorHandle.lowercase() in ownedHandles
                    val blockedParentMsg = stringResource(R.string.ugc_blocked_feedback, comment.authorHandle)
                    CommentRowCard(
                        comment = comment,
                        isReply = false,
                        canDelete = canDeleteParent,
                        canModerate = !canDeleteParent,
                        onToggleLike = { onToggleCommentLike(comment.id) },
                        onReply = { replyingToComment = comment },
                        onDelete = { commentPendingDelete = comment.id },
                        onReportComment = { commentPendingReport = comment },
                        onBlockAuthor = {
                            onBlockHandle(comment.authorHandle)
                            scope.launch { snackbarHostState.showSnackbar(blockedParentMsg) }
                        },
                    )
                    childReplies.forEach { reply ->
                        val canDeleteReply = reply.authorHandle.lowercase() in ownedHandles
                        val blockedReplyMsg = stringResource(R.string.ugc_blocked_feedback, reply.authorHandle)
                        CommentRowCard(
                            comment = reply,
                            isReply = true,
                            canDelete = canDeleteReply,
                            canModerate = !canDeleteReply,
                            onToggleLike = { onToggleCommentLike(reply.id) },
                            onReply = { replyingToComment = comment },
                            onDelete = { commentPendingDelete = reply.id },
                            onReportComment = { commentPendingReport = reply },
                            onBlockAuthor = {
                                onBlockHandle(reply.authorHandle)
                                scope.launch { snackbarHostState.showSnackbar(blockedReplyMsg) }
                            },
                        )
                    }
                }
            }

            if (related.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(top = 16.dp)) {
                        Text(
                            text = stringResource(R.string.place_more_around, place.city),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(related, key = { it.id }) { rel ->
                                PlaceDiscoveryCard(
                                    placeState = state.stateFor(rel),
                                    aspectRatio = 1.0f,
                                    onClick = { onOpenPlace(rel.id) },
                                    onToggleSave = { onToggleWantToTry(rel.id) },
                                    modifier = Modifier.width(190.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    galleryStartIndex?.let { initialPage ->
        if (allViewablePhotos.isNotEmpty()) {
            FullscreenPhotoGalleryDialog(
                photos = allViewablePhotos,
                initialIndex = initialPage.coerceIn(0, allViewablePhotos.lastIndex),
                placeName = place.name,
                onDismiss = { galleryStartIndex = null },
            )
        }
    }

    if (showReportDialog) {
        val reasonInaccurate = stringResource(R.string.report_reason_inaccurate)
        val reasonWrongPin = stringResource(R.string.report_reason_wrong_pin)
        val reasonClosed = stringResource(R.string.report_reason_closed)
        val reasonSpam = stringResource(R.string.report_reason_spam)
        var reason by remember(reasonInaccurate) { mutableStateOf(reasonInaccurate) }
        var details by remember { mutableStateOf("") }
        val reasons = listOf(reasonInaccurate, reasonWrongPin, reasonClosed, reasonSpam)

        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text(stringResource(R.string.report_place_title, place.name)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        reasons.forEach { item ->
                            FilterChip(
                                selected = reason == item,
                                onClick = { reason = item },
                                label = { Text(item) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text(stringResource(R.string.details_optional_label)) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReportPlace(place.name, reason, details) {
                            showReportDialog = false
                            scope.launch { snackbarHostState.showSnackbar(reportSubmittedText) }
                        }
                    },
                ) { Text(stringResource(R.string.place_report)) }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    commentPendingReport?.let { targetComment ->
        val reasonInappropriate = stringResource(R.string.report_reason_inappropriate)
        val reasonSpam = stringResource(R.string.report_reason_spam)
        val reasonInaccurate = stringResource(R.string.report_reason_inaccurate)
        var reason by remember(targetComment.id, reasonInappropriate) { mutableStateOf(reasonInappropriate) }
        var details by remember(targetComment.id) { mutableStateOf("") }
        val reasons = listOf(reasonInappropriate, reasonSpam, reasonInaccurate)

        AlertDialog(
            onDismissRequest = { commentPendingReport = null },
            title = { Text(stringResource(R.string.report_place_title, targetComment.authorHandle)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        reasons.forEach { item ->
                            FilterChip(
                                selected = reason == item,
                                onClick = { reason = item },
                                label = { Text(item) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text(stringResource(R.string.details_optional_label)) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReportPlace(
                            "${place.name} · comment ${targetComment.id} (${targetComment.authorHandle})",
                            reason,
                            details,
                        ) {
                            commentPendingReport = null
                            scope.launch { snackbarHostState.showSnackbar(reportSubmittedText) }
                        }
                    },
                ) { Text(stringResource(R.string.place_report)) }
            },
            dismissButton = {
                TextButton(onClick = { commentPendingReport = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (showCollectionSheet) {
        val defaultColTitle = stringResource(R.string.favorites_in_city_title, place.city)
        val defaultColDesc = stringResource(R.string.favorites_in_city_desc)
        ModalBottomSheet(onDismissRequest = { showCollectionSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(stringResource(R.string.save_to_collection_title), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                if (state.collections.isEmpty()) {
                    Text(
                        stringResource(R.string.no_collections_prompt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            onCreateCollection(defaultColTitle, defaultColDesc, 0xFFC85A32)
                        },
                    ) {
                        Text(stringResource(R.string.create_favorites_in_city, place.city))
                    }
                } else {
                    state.collections.forEach { col ->
                        val isMember = col.id in placeState.collectionIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleCollectionMembership(col.id, place.id) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = isMember,
                                onCheckedChange = { onToggleCollectionMembership(col.id, place.id) },
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(col.title, style = MaterialTheme.typography.titleSmall)
                                if (col.description.isNotBlank()) {
                                    Text(
                                        col.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                TextButton(
                    onClick = { showCollectionSheet = false },
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text(stringResource(R.string.action_done))
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showStoryStudio) {
        val shareTitle = stringResource(R.string.share_place)
        val shareText = remember(place, localizedCategoryLabel, placeState.latestVisit?.personalScore) {
            PlaceShareFormatter.formatPlaceShare(
                place = place,
                categoryLabel = localizedCategoryLabel,
                personalScore = placeState.latestVisit?.personalScore,
            )
        }
        val dishes = remember(placeState.latestVisit) {
            placeState.latestVisit?.favoriteDishes.orEmpty()
        }
        StoryShareCustomizerSheet(
            galleryPhotos = allViewablePhotos,
            initialTheme = StoryCardTheme.NOCTURNE,
            shareText = shareText,
            chooserTitle = shareTitle,
            renderPreview = { theme, photoSource ->
                StoryShareCardRenderer.renderPlaceStoryPreviewBitmap(
                    context = context,
                    place = place,
                    categoryLabel = localizedCategoryLabel,
                    personalScore = placeState.latestVisit?.personalScore,
                    highlightDishes = dishes,
                    photoSource = photoSource,
                    theme = theme,
                    authorHandle = state.preferences.handle,
                )
            },
            renderFullCard = { theme, photoSource ->
                StoryShareCardRenderer.renderPlaceStoryCard(
                    context = context,
                    place = place,
                    categoryLabel = localizedCategoryLabel,
                    personalScore = placeState.latestVisit?.personalScore,
                    highlightDishes = dishes,
                    localPhotoPath = photoSource,
                    theme = theme,
                    authorHandle = state.preferences.handle,
                )
            },
            onShared = onStoryShared,
            onDismiss = { showStoryStudio = false },
        )
    }

    visitPendingDelete?.let { id ->
        ConfirmDestructiveDialog(
            title = stringResource(R.string.delete_visit_title),
            message = stringResource(R.string.delete_visit_msg),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                visitPendingDelete = null
                onDeleteVisit(id)
            },
            onDismiss = { visitPendingDelete = null },
        )
    }

    commentPendingDelete?.let { id ->
        ConfirmDestructiveDialog(
            title = stringResource(R.string.delete_comment_title),
            message = stringResource(R.string.delete_comment_msg),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                commentPendingDelete = null
                onDeleteComment(id)
            },
            onDismiss = { commentPendingDelete = null },
        )
    }

    if (confirmDeletePlace) {
        ConfirmDestructiveDialog(
            title = stringResource(R.string.delete_place_title, place.name),
            message = stringResource(R.string.delete_place_msg),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                confirmDeletePlace = false
                onDeleteCustomPlace(place.id)
            },
            onDismiss = { confirmDeletePlace = false },
        )
    }
}

@Composable
private fun FullscreenPhotoGalleryDialog(
    photos: List<String>,
    initialIndex: Int,
    placeName: String,
    onDismiss: () -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { photos.size })

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val path = photos[page]
                var zoom by remember(path) { mutableFloatStateOf(1f) }
                var offset by remember(path) { mutableStateOf(Offset.Zero) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(path) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (zoom > 1.2f) {
                                        zoom = 1f
                                        offset = Offset.Zero
                                    } else {
                                        zoom = 2.4f
                                    }
                                },
                            )
                        }
                        .pointerInput(path) {
                            detectTransformGestures { _, pan, zoomChange, _ ->
                                val nextZoom = (zoom * zoomChange).coerceIn(1f, 4f)
                                zoom = nextZoom
                                offset = if (nextZoom > 1f) {
                                    offset + pan
                                } else {
                                    Offset.Zero
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        model = if (isRemoteImageUrl(path)) rememberStarnookImageRequest(path) else File(path),
                        contentDescription = placeName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                                translationX = offset.x
                                translationY = offset.y
                            },
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.55f),
                ) {
                    Text(
                        text = "${pagerState.currentPage + 1} / ${photos.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_close), tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentRowCard(
    comment: com.starnook.app.domain.model.PlaceComment,
    isReply: Boolean,
    canDelete: Boolean,
    canModerate: Boolean = false,
    onToggleLike: () -> Unit,
    onReply: () -> Unit,
    onDelete: () -> Unit,
    onReportComment: () -> Unit = {},
    onBlockAuthor: () -> Unit = {},
) {
    var showModerationMenu by remember { mutableStateOf(false) }
    val commentDate = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        .format(Date(comment.createdAtEpochMs))
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isReply) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (isReply) 40.dp else 16.dp,
                end = 16.dp,
                top = if (isReply) 3.dp else 5.dp,
                bottom = 4.dp,
            ),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(if (isReply) 28.dp else 36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = comment.authorName.take(1).uppercase(),
                        style = if (isReply) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(comment.authorName, style = MaterialTheme.typography.titleSmall)
                    Text(
                        comment.authorHandle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(comment.body, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = commentDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onToggleLike)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Icon(
                            imageVector = if (comment.isLikedByMe) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = stringResource(R.string.cd_like_comment),
                            tint = if (comment.isLikedByMe) Color(0xFFFF3040) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        if (comment.likeCount > 0) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = comment.likeCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (comment.isLikedByMe) Color(0xFFFF3040) else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onReply)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Reply,
                            contentDescription = stringResource(R.string.reply_action),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.reply_action),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (canDelete) {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_comment),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (canModerate) {
                Box {
                    IconButton(onClick = { showModerationMenu = true }) {
                        Icon(
                            Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.ugc_report_post),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(
                        expanded = showModerationMenu,
                        onDismissRequest = { showModerationMenu = false },
                    ) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.Flag, contentDescription = null) },
                            text = { Text(stringResource(R.string.ugc_report_post)) },
                            onClick = {
                                showModerationMenu = false
                                onReportComment()
                            },
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.Block, contentDescription = null) },
                            text = { Text(stringResource(R.string.ugc_block_user, comment.authorHandle)) },
                            onClick = {
                                showModerationMenu = false
                                onBlockAuthor()
                            },
                        )
                    }
                }
            }
        }
    }
}
