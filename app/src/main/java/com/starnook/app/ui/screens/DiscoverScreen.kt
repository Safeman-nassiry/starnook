package com.starnook.app.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Star
import com.starnook.app.ui.components.PlaceArtworkBanner
import com.starnook.app.ui.components.prefetchPlacePhotos
import com.starnook.app.ui.theme.SuperstarGold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.foundation.shape.CircleShape
import com.starnook.app.R
import com.starnook.app.core.PlaceShareFormatter
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.domain.model.ThemeMode
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.components.EmptyStateView
import com.starnook.app.ui.components.ExperiencePostItem
import com.starnook.app.ui.components.StarNookBrandWordmark
import com.starnook.app.ui.feed.FeaturedExperienceFeed
import com.starnook.app.ui.i18n.localizedCategoryLabel
import com.starnook.app.ui.theme.BrandEmerald
import com.starnook.app.ui.theme.InstagramHeartRed
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    state: StarNookUiState,
    onOpenSearch: () -> Unit,
    onOpenAddPlace: () -> Unit,
    onOpenPlace: (String) -> Unit,
    onOpenAuthorProfile: (name: String, handle: String, initials: String, isOwnProfile: Boolean, city: String) -> Unit = { _, _, _, _, _ -> },
    onOpenSignIn: () -> Unit,
    onToggleSave: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSelectReaction: (String, String?) -> Unit,
    onSelectStarRating: (String, Int?, Boolean) -> Unit,
    onToggleRepost: (String) -> Unit,
    onSelectCategory: (PlaceCategory?) -> Unit,
    onSelectCity: (String?) -> Unit,
    onSelectPrice: (PriceTier?) -> Unit,
    onClearFilters: () -> Unit,
    onToggleFollow: (String) -> Unit = {},
    onRefreshFeed: (String) -> Unit = {},
    onAddComment: (placeId: String, body: String, parentCommentId: String?) -> Unit = { _, _, _ -> },
    onToggleCommentLike: (String) -> Unit = {},
    onToggleCollectionMembership: (collectionId: String, placeId: String) -> Unit = { _, _ -> },
    onHidePlace: (String) -> Unit = {},
    onBlockHandle: (String) -> Unit = {},
    onReportPost: (targetName: String, reason: String, details: String) -> Unit = { _, _, _ -> },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedFeedTab by remember { mutableIntStateOf(0) } // 0 = For You, 1 = Following
    var visibleFeedCount by remember(selectedFeedTab) { mutableIntStateOf(24) }
    var activeCommentsPlaceId by remember { mutableStateOf<String?>(null) }
    var boardPickerPlaceId by remember { mutableStateOf<String?>(null) }
    val savedToastMsg = stringResource(R.string.quick_save_saved)
    val addToBoardLabel = stringResource(R.string.quick_save_add_board)
    val hiddenMsg = stringResource(R.string.ugc_hidden_feedback)
    val reportSentMsg = stringResource(R.string.settings_reports_sent)
    val hasActiveFilter = false

    // Put user-published posts with photos & featured trending community posts across Morocco first,
    // so Discover showcases inspiring experiences across the full catalog.
    val orderedFeedPlaces = remember(
        state.places,
        state.postInteractionsByPlaceId,
        selectedFeedTab,
        state.preferences.followedHandles,
        state.preferences.blockedHandles,
        state.preferences.hiddenPlaceIds,
    ) {
        val base = state.places.filter { place ->
            if (place.id in state.preferences.hiddenPlaceIds) return@filter false
            val hl = FeaturedExperienceFeed.highlightFor(place.id)
            hl == null || hl.authorHandle !in state.preferences.blockedHandles
        }
        val tabFiltered = if (selectedFeedTab == 1) {
            base.filter { p ->
                val hl = FeaturedExperienceFeed.highlightFor(p.id)
                (hl != null && hl.authorHandle in state.preferences.followedHandles) ||
                    p.source == PlaceSource.USER_ADDED
            }
        } else {
            base
        }
        val featuredOrder = FeaturedExperienceFeed.highlights
            .mapIndexed { idx, h -> h.placeId to idx }
            .toMap()

        tabFiltered.sortedWith(
            compareBy<com.starnook.app.domain.model.Place>(
                { !(it.source == PlaceSource.USER_ADDED && it.photoPaths.isNotEmpty()) },
                { featuredOrder[it.id] ?: Int.MAX_VALUE },
                { !(it.photoPaths.isNotEmpty() && it.city.equals("Rabat", ignoreCase = true)) },
                { !(it.source == PlaceSource.USER_ADDED) },
                { -(it.communityRating ?: 0.0) },
                { -it.createdAtEpochMs },
                { it.name },
            ),
        )
    }

    val pagedFeedPlaces = remember(orderedFeedPlaces, visibleFeedCount) {
        orderedFeedPlaces.take(visibleFeedCount)
    }

    // Proactively prefetch top visible feed photos into Coil RAM + disk cache
    val discoverContext = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(pagedFeedPlaces) {
        val urls = pagedFeedPlaces
            .mapNotNull { state.stateFor(it).primaryPhotoPath }
            .take(16)
        prefetchPlacePhotos(discoverContext, urls, thumbnailMode = false)
    }

    val commentsByPlaceId = remember(state.comments, state.preferences.blockedHandles) {
        state.comments
            .filter { it.authorHandle !in state.preferences.blockedHandles }
            .groupBy { it.placeId }
    }

    // Facebook-Stories-style Spotlight list: Top-rated cafés & restaurants across Morocco
    val spotlightPlaces = remember(
        state.places,
        state.visits,
        state.postInteractionsByPlaceId,
        state.preferences.homeCity,
        state.preferences.hiddenPlaceIds,
    ) {
        state.places
            .filter {
                it.id !in state.preferences.hiddenPlaceIds &&
                    ((it.communityRating ?: 0.0) >= 4.2 || state.interactionFor(it.id).isSuperstar)
            }
            .sortedWith(
                compareByDescending<com.starnook.app.domain.model.Place> { state.interactionFor(it.id).isSuperstar }
                    .thenByDescending { it.photoPaths.isNotEmpty() || FeaturedExperienceFeed.highlightFor(it.id) != null }
                    .thenByDescending { it.communityRating ?: 0.0 }
                    .thenByDescending { it.city.equals(state.preferences.homeCity, ignoreCase = true) }
                    .thenByDescending { it.communityReviewCount ?: 0 },
            )
            .take(16)
    }

    if (!state.isReady) {
        DiscoverSkeletonState()
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { scaffoldPadding ->
        PullToRefreshBox(
            isRefreshing = state.isSyncingLivePlaces,
            onRefresh = {
                onRefreshFeed(state.filter.selectedCity ?: state.preferences.homeCity)
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
        // Compact Instagram-proportioned Brand Header (tight top & bottom margins)
        item {
            val isDark = when (state.preferences.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val brandTint = if (isDark) Color.White else Color.Black

            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .padding(horizontal = 10.dp),
                ) {
                    if (!state.preferences.isSignedIn) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onOpenSignIn),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Login,
                                    contentDescription = stringResource(R.string.sign_in),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.sign_in),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    StarNookBrandWordmark(
                        tint = brandTint,
                        modifier = Modifier.align(Alignment.Center),
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.align(Alignment.CenterEnd),
                    ) {
                        IconButton(onClick = onOpenSearch) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = stringResource(R.string.search_places),
                            )
                        }

                        IconButton(onClick = onOpenAddPlace) {
                            Icon(
                                imageVector = Icons.Outlined.AddBox,
                                contentDescription = stringResource(R.string.add_experience_place),
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }

                // For You / Following switcher
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                ) {
                    val feedTabs = listOf(
                        stringResource(R.string.feed_for_you),
                        stringResource(R.string.feed_following) +
                            if (state.preferences.followedHandles.isNotEmpty()) {
                                " (${state.preferences.followedHandles.size})"
                            } else {
                                ""
                            },
                    )
                    feedTabs.forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = selectedFeedTab == idx,
                            onClick = { selectedFeedTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = feedTabs.size),
                            icon = {},
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }
                }

                // Facebook-Stories-style Horizontal Top-Rated Restaurants & Cafés Strip
                // (Sorting/filtering chips now live exclusively in SearchScreen)
                if (spotlightPlaces.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = SuperstarGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.top_rated_spotlight_title),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(bottom = 10.dp),
                    ) {
                        items(spotlightPlaces, key = { "spotlight_${it.id}" }) { spot ->
                            val spotState = state.stateFor(spot)
                            val ratingVal = spotState.latestVisit?.personalScore ?: spot.communityRating
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .width(122.dp)
                                    .height(172.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onOpenPlace(spot.id) },
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    PlaceArtworkBanner(
                                        place = spot,
                                        userPhotoPath = spotState.primaryPhotoPath,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(92.dp)
                                            .align(Alignment.BottomCenter)
                                            .background(
                                                Brush.verticalGradient(
                                                    colors = listOf(
                                                        Color.Transparent,
                                                        Color.Black.copy(alpha = 0.84f),
                                                    ),
                                                ),
                                            ),
                                    )
                                    if (ratingVal != null) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = Color.Black.copy(alpha = 0.68f),
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(8.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Star,
                                                    contentDescription = null,
                                                    tint = SuperstarGold,
                                                    modifier = Modifier.size(12.dp),
                                                )
                                                Spacer(Modifier.width(3.dp))
                                                Text(
                                                    text = String.format(java.util.Locale.US, "%.1f", ratingVal),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = Color.White,
                                                )
                                            }
                                        }
                                    }
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(9.dp),
                                    ) {
                                        Text(
                                            text = spot.name,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = spot.locationLabel(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.84f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                )
            }
        }

        if (selectedFeedTab == 1) {
            item {
                Column(modifier = Modifier.padding(vertical = 10.dp)) {
                    Text(
                        text = stringResource(R.string.follow_suggestions_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(FeaturedExperienceFeed.highlights, key = { it.authorHandle }) { guide ->
                            val isFollowing = guide.authorHandle in state.preferences.followedHandles
                            val guideCity = state.placesById[guide.placeId]?.city.orEmpty()
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .width(172.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        onOpenAuthorProfile(
                                            guide.authorName,
                                            guide.authorHandle,
                                            guide.authorInitials,
                                            guide.authorHandle.equals(state.preferences.handle, ignoreCase = true),
                                            guideCity,
                                        )
                                    },
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(42.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = guide.authorInitials,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                    Text(
                                        text = guide.authorName,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = guide.authorHandle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                    FilterChip(
                                        selected = isFollowing,
                                        onClick = { onToggleFollow(guide.authorHandle) },
                                        label = {
                                            Text(
                                                if (isFollowing) {
                                                    stringResource(R.string.following_state)
                                                } else {
                                                    stringResource(R.string.follow_action)
                                                },
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (orderedFeedPlaces.isEmpty()) {
            item {
                if (selectedFeedTab == 1 && state.preferences.followedHandles.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Outlined.TravelExplore,
                        title = stringResource(R.string.feed_following),
                        message = stringResource(R.string.following_empty_msg),
                        actionLabel = stringResource(R.string.feed_for_you),
                        onAction = { selectedFeedTab = 0 },
                    )
                } else {
                    EmptyStateView(
                        icon = Icons.Outlined.TravelExplore,
                        title = stringResource(R.string.discover_no_match_title),
                        message = stringResource(R.string.discover_no_match_msg),
                        actionLabel = if (hasActiveFilter) {
                            stringResource(R.string.filter_reset)
                        } else {
                            stringResource(R.string.discover_share_place)
                        },
                        onAction = if (hasActiveFilter) onClearFilters else onOpenAddPlace,
                    )
                }
            }
        } else {
            items(pagedFeedPlaces, key = { it.id }) { place ->
                val placeState = state.stateFor(place)
                val interaction = state.interactionFor(place.id)
                val highlight = FeaturedExperienceFeed.highlightFor(place.id)
                val placeComments = commentsByPlaceId[place.id].orEmpty()
                val topComment = placeComments.maxByOrNull { it.likeCount * 10_000L + (it.createdAtEpochMs % 10_000L) }

                val shareCategoryLabel = place.localizedCategoryLabel()
                ExperiencePostItem(
                    placeState = placeState,
                    interaction = interaction,
                    commentCount = placeComments.size,
                    topComment = topComment,
                    preferences = state.preferences,
                    highlight = highlight,
                    onOpenPlace = { onOpenPlace(place.id) },
                    onOpenAuthor = onOpenAuthorProfile,
                    onOpenComments = { activeCommentsPlaceId = place.id },
                    onSharePlace = {
                        val shareText = PlaceShareFormatter.formatPlaceShare(
                            place = place,
                            categoryLabel = shareCategoryLabel,
                            personalScore = placeState.latestVisit?.personalScore,
                            highlightCaption = highlight?.caption,
                        )
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, place.name))
                    },
                    onDoubleTapFavorite = {
                        if (!interaction.isFavorited) {
                            onToggleFavorite(place.id)
                        }
                    },
                    onToggleFavorite = { onToggleFavorite(place.id) },
                    onSelectEmoji = { emoji -> onSelectReaction(place.id, emoji) },
                    onSelectStarRating = { stars, superstar ->
                        onSelectStarRating(place.id, stars, superstar)
                    },
                    onToggleRepost = { onToggleRepost(place.id) },
                    onToggleSave = {
                        val wasSaved = placeState.isWantToTry
                        onToggleSave(place.id)
                        if (!wasSaved && state.preferences.isSignedIn) {
                            scope.launch {
                                val res = snackbarHostState.showSnackbar(
                                    message = savedToastMsg,
                                    actionLabel = if (state.collections.isNotEmpty()) addToBoardLabel else null,
                                    duration = SnackbarDuration.Short,
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    boardPickerPlaceId = place.id
                                }
                            }
                        }
                    },
                    onToggleFollow = onToggleFollow,
                    onHidePlace = {
                        onHidePlace(place.id)
                        scope.launch { snackbarHostState.showSnackbar(hiddenMsg) }
                    },
                    onBlockAuthor = { handle ->
                        onBlockHandle(handle)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.ugc_blocked_feedback, handle),
                            )
                        }
                    },
                    onReportPost = {
                        onReportPost(place.name, "User report from Discover feed", "Place ID: ${place.id}")
                        scope.launch { snackbarHostState.showSnackbar(reportSentMsg) }
                    },
                )
            }
            if (visibleFeedCount < orderedFeedPlaces.size) {
                item(key = "load_more_footer") {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { visibleFeedCount += 24 },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        val remaining = orderedFeedPlaces.size - visibleFeedCount
                        Text(pluralStringResource(R.plurals.discover_load_more, remaining, remaining))
                    }
                }
            }
        }
            }
        }
    }

    // X-style Quick Comments & Threaded Replies Sheet
    activeCommentsPlaceId?.let { targetPlaceId ->
        val targetPlace = state.placesById[targetPlaceId]
        val allPlaceComments = commentsByPlaceId[targetPlaceId].orEmpty()
        val roots = allPlaceComments.filter { it.parentCommentId == null }
        val repliesByParent = allPlaceComments.filter { it.parentCommentId != null }.groupBy { it.parentCommentId }
        var draftComment by remember(targetPlaceId) { mutableStateOf("") }
        var replyTarget by remember(targetPlaceId) { mutableStateOf<com.starnook.app.domain.model.PlaceComment?>(null) }

        ModalBottomSheet(
            onDismissRequest = { activeCommentsPlaceId = null },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.comments_sheet_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        if (targetPlace != null) {
                            Text(
                                text = targetPlace.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(onClick = { activeCommentsPlaceId = null }) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_cancel))
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                if (roots.isEmpty()) {
                    Text(
                        text = stringResource(R.string.place_comment_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(roots, key = { it.id }) { comment ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${comment.authorName} ${comment.authorHandle}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            modifier = Modifier.weight(1f),
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .clickable { onToggleCommentLike(comment.id) }
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (comment.isLikedByMe) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                                contentDescription = null,
                                                tint = if (comment.isLikedByMe) InstagramHeartRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            if (comment.likeCount > 0) {
                                                Spacer(Modifier.width(3.dp))
                                                Text(
                                                    text = "${comment.likeCount}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = comment.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(top = 3.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.reply_action),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .clickable { replyTarget = comment },
                                    )
                                    val nested = repliesByParent[comment.id].orEmpty()
                                    if (nested.isNotEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        Column(
                                            modifier = Modifier.padding(start = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            nested.forEach { reply ->
                                                Text(
                                                    text = "${reply.authorHandle}: ${reply.body}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                replyTarget?.let { target ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.replying_to_banner, target.authorHandle),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { replyTarget = null },
                                modifier = Modifier.size(20.dp),
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(14.dp))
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
                        value = draftComment,
                        onValueChange = { draftComment = it },
                        placeholder = { Text(stringResource(R.string.place_comment_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            if (draftComment.isNotBlank()) {
                                onAddComment(targetPlaceId, draftComment.trim(), replyTarget?.id)
                                draftComment = ""
                                replyTarget = null
                            }
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = stringResource(R.string.reply_action))
                    }
                }
            }
        }
    }

    // Pinterest-style Quick Pin-to-Board Picker Sheet
    boardPickerPlaceId?.let { targetPlaceId ->
        val targetPlace = state.placesById[targetPlaceId]
        val memberColIds = state.memberships.filter { it.placeId == targetPlaceId }.map { it.collectionId }.toSet()

        ModalBottomSheet(
            onDismissRequest = { boardPickerPlaceId = null },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.choose_board_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                if (targetPlace != null) {
                    Text(
                        text = targetPlace.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.collections.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_boards_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.collections.forEach { col ->
                        val isMember = col.id in memberColIds
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = if (isMember) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onToggleCollectionMembership(col.id, targetPlaceId) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CollectionsBookmark,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = col.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = if (isMember) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (isMember) BrandEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun DiscoverSkeletonState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 14.dp)
                .size(width = 160.dp, height = 34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        repeat(2) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        }
    }
}
