package com.starnook.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import coil3.compose.AsyncImage
import com.starnook.app.R
import com.starnook.app.domain.model.PlaceComment
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PlaceWithUserState
import com.starnook.app.domain.model.PostInteraction
import com.starnook.app.domain.model.UserPreferences
import com.starnook.app.ui.feed.FeaturedExperienceFeed
import com.starnook.app.ui.feed.FeaturedPostHighlight
import com.starnook.app.ui.i18n.localizedCategoryLabel
import com.starnook.app.ui.theme.BrandBrunswick
import com.starnook.app.ui.theme.BrandEmerald
import com.starnook.app.ui.theme.BrandPolar
import com.starnook.app.ui.theme.InstagramHeartRed
import com.starnook.app.ui.theme.SuperstarGold
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val REACTION_EMOJIS = listOf("❤️", "🔥", "😋", "😍", "✨")

/**
 * Editorial experience post item:
 * - Standalone empty Heart icon: single tap toggles red heart; press-and-hold pops up
 *   floating emoji reactions that follow touch drag and disappear on touch release.
 * - Separate empty Star icon: press-and-hold pops up 1–5★ + Superstar picker that
 *   follows touch drag and disappears on release; selecting Superstar triggers radiant
 *   glowing & sparkling animation.
 */
@Composable
fun ExperiencePostItem(
    placeState: PlaceWithUserState,
    interaction: PostInteraction,
    commentCount: Int,
    topComment: PlaceComment? = null,
    preferences: UserPreferences,
    highlight: FeaturedPostHighlight?,
    onOpenPlace: () -> Unit,
    onOpenAuthor: ((name: String, handle: String, initials: String, isOwnProfile: Boolean, city: String) -> Unit)? = null,
    onOpenComments: () -> Unit = onOpenPlace,
    onSharePlace: () -> Unit = onOpenPlace,
    onDoubleTapFavorite: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSelectEmoji: (String?) -> Unit,
    onSelectStarRating: (stars: Int?, isSuperstar: Boolean) -> Unit,
    onToggleRepost: () -> Unit,
    onToggleSave: () -> Unit,
    onToggleFollow: ((String) -> Unit)? = null,
    onHidePlace: (() -> Unit)? = null,
    onBlockAuthor: ((String) -> Unit)? = null,
    onReportPost: (() -> Unit)? = null,
) {
    val place = placeState.place
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var showReactionBar by remember { mutableStateOf(false) }
    var hoveredEmojiIdx by remember { mutableStateOf<Int?>(null) }
    var heartAnchorRect by remember { mutableStateOf(Rect.Zero) }
    val emojiOptionRects = remember { mutableStateMapOf<Int, Rect>() }

    var showStarRatingBar by remember { mutableStateOf(false) }
    var hoveredStarIdx by remember { mutableStateOf<Int?>(null) } // 0..4 => 1..5★, 5 => Superstar
    var starAnchorRect by remember { mutableStateOf(Rect.Zero) }
    val starOptionRects = remember { mutableStateMapOf<Int, Rect>() }

    var showStarHint by remember { mutableStateOf(false) }
    var showBigHeartOverlay by remember { mutableStateOf(false) }

    val superstarBurst = remember { Animatable(0f) }

    LaunchedEffect(interaction.isSuperstar) {
        if (interaction.isSuperstar) {
            superstarBurst.snapTo(0f)
            superstarBurst.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            )
        }
    }

    LaunchedEffect(showBigHeartOverlay) {
        if (showBigHeartOverlay) {
            delay(720)
            showBigHeartOverlay = false
        }
    }

    LaunchedEffect(showStarHint) {
        if (showStarHint) {
            delay(1800)
            showStarHint = false
        }
    }

    val currentInteraction by rememberUpdatedState(interaction)
    val latestOnToggleFavorite by rememberUpdatedState(onToggleFavorite)
    val latestOnSelectEmoji by rememberUpdatedState(onSelectEmoji)
    val latestOnSelectStarRating by rememberUpdatedState(onSelectStarRating)

    val authorName = when {
        highlight != null -> highlight.authorName
        place.source == PlaceSource.USER_ADDED -> preferences.displayName
        else -> place.city
    }
    val authorHandle = when {
        highlight != null -> highlight.authorHandle
        place.source == PlaceSource.USER_ADDED -> preferences.handle
        else -> "${place.localizedCategoryLabel()} · ${place.neighborhood}"
    }
    val authorInitials = when {
        highlight != null -> highlight.authorInitials
        else -> authorName.take(2).uppercase()
    }
    val caption = highlight?.caption ?: place.description
    val userPhoto = placeState.primaryPhotoPath
    val validPhotos = remember(userPhoto, place.photoPaths, placeState.latestVisit?.photoPaths) {
        (listOfNotNull(userPhoto) + place.photoPaths + placeState.latestVisit?.photoPaths.orEmpty())
            .distinct()
            .filter { path -> isRemoteImageUrl(path) || File(path).exists() }
    }
    val hasRemoteOrLocalPhotos = validPhotos.isNotEmpty()
    val hasBundledPhoto = highlight != null

    val infiniteTransition = rememberInfiniteTransition(label = "superstarGlow")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glowAlpha",
    )
    val glowScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glowScale",
    )
    val sparkleRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(5500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sparkleRotation",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Slim Editorial Author + Location Header
        val isOwnAuthor = place.source == PlaceSource.USER_ADDED ||
            authorHandle.equals(preferences.handle, ignoreCase = true)
        val openAuthorAction: () -> Unit = {
            if (onOpenAuthor != null) {
                onOpenAuthor(authorName, authorHandle, authorInitials, isOwnAuthor, place.city)
            } else {
                onOpenPlace()
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(BrandBrunswick, BrandEmerald)),
                    )
                    .clickable(onClick = openAuthorAction),
                contentAlignment = Alignment.Center,
            ) {
                val userAvatar = preferences.avatarPath
                val isRemoteAvatar = userAvatar?.startsWith("https://", ignoreCase = true) == true ||
                    userAvatar?.startsWith("http://", ignoreCase = true) == true
                if (place.source == PlaceSource.USER_ADDED && !userAvatar.isNullOrBlank() && (isRemoteAvatar || File(userAvatar).exists())) {
                    AsyncImage(
                        model = if (isRemoteAvatar) userAvatar else File(userAvatar),
                        contentDescription = authorName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = authorInitials,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = BrandPolar,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = openAuthorAction),
                ) {
                    Text(
                        text = authorName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = authorHandle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenPlace),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "${place.name} · ${place.locationLabel()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (highlight != null && onToggleFollow != null && !highlight.authorHandle.equals(preferences.handle, ignoreCase = true)) {
                val isFollowing = highlight.authorHandle in preferences.followedHandles
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isFollowing) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { onToggleFollow(highlight.authorHandle) },
                ) {
                    Text(
                        text = if (isFollowing) stringResource(R.string.following_state) else stringResource(R.string.follow_action),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isFollowing) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            if (interaction.isSuperstar) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = SuperstarGold.copy(alpha = 0.16f + (0.12f * glowAlpha)),
                    border = BorderStroke(1.dp, SuperstarGold.copy(alpha = 0.65f * glowAlpha)),
                    modifier = Modifier.scale(if (preferences.labsSparkleEffects) glowScale.coerceAtMost(1.05f) else 1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = stringResource(R.string.cd_superstar),
                            tint = SuperstarGold,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.superstar_label),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = SuperstarGold,
                        )
                    }
                }
            } else if (placeState.latestVisit?.personalScore != null) {
                PersonalScoreBadge(
                    score = placeState.latestVisit.personalScore,
                    tier = placeState.latestVisit.tier,
                )
            } else if (place.communityRating != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = SuperstarGold,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "${place.communityRating}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            if (onHidePlace != null || onBlockAuthor != null || onReportPost != null) {
                var menuExpanded by remember { mutableStateOf(false) }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.post_more_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        if (onHidePlace != null) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Outlined.VisibilityOff, contentDescription = null) },
                                text = { Text(stringResource(R.string.ugc_hide_post)) },
                                onClick = {
                                    menuExpanded = false
                                    onHidePlace()
                                },
                            )
                        }
                        if (highlight != null && onBlockAuthor != null && !highlight.authorHandle.equals(preferences.handle, ignoreCase = true)) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Outlined.Block, contentDescription = null) },
                                text = { Text(stringResource(R.string.ugc_block_user, highlight.authorHandle)) },
                                onClick = {
                                    menuExpanded = false
                                    onBlockAuthor(highlight.authorHandle)
                                },
                            )
                        }
                        if (onReportPost != null) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Outlined.Flag, contentDescription = null) },
                                text = { Text(stringResource(R.string.ugc_report_post)) },
                                onClick = {
                                    menuExpanded = false
                                    onReportPost()
                                },
                            )
                        }
                    }
                }
            }
        }

        // Frameless Edge-to-Edge Full-Width Photo Canvas (supports Multi-Photo Carousel!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(if (hasRemoteOrLocalPhotos || hasBundledPhoto) 0.88f else 1.15f)
                .pointerInput(place.id) {
                    detectTapGestures(
                        onTap = { onOpenPlace() },
                        onDoubleTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showBigHeartOverlay = true
                            onDoubleTapFavorite()
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            when {
                hasRemoteOrLocalPhotos -> {
                    val fallbackRes = highlight?.drawableRes ?: FeaturedExperienceFeed.fallbackDrawableFor(place)
                    val fallbackPainter = fallbackRes?.let { painterResource(id = it) }
                    if (validPhotos.size > 1) {
                        val pagerState = rememberPagerState(pageCount = { validPhotos.size })
                        Box(modifier = Modifier.fillMaxSize()) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize(),
                            ) { pageIdx ->
                                AsyncImage(
                                    model = rememberStarnookImageRequest(validPhotos[pageIdx]),
                                    contentDescription = place.name,
                                    contentScale = ContentScale.Crop,
                                    placeholder = fallbackPainter,
                                    error = fallbackPainter,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.62f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp),
                            ) {
                                Text(
                                    text = "${pagerState.currentPage + 1}/${validPhotos.size}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 14.dp),
                            ) {
                                repeat(validPhotos.size.coerceAtMost(6)) { dotIdx ->
                                    Box(
                                        modifier = Modifier
                                            .size(if (pagerState.currentPage == dotIdx) 7.dp else 5.dp)
                                            .background(
                                                color = if (pagerState.currentPage == dotIdx) Color.White else Color.White.copy(alpha = 0.45f),
                                                shape = CircleShape,
                                            ),
                                    )
                                }
                            }
                        }
                    } else {
                        AsyncImage(
                            model = rememberStarnookImageRequest(validPhotos.first()),
                            contentDescription = place.name,
                            contentScale = ContentScale.Crop,
                            placeholder = fallbackPainter,
                            error = fallbackPainter,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                hasBundledPhoto -> {
                    Image(
                        painter = painterResource(id = highlight!!.drawableRes),
                        contentDescription = place.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                else -> {
                    PlaceArtworkBanner(
                        place = place,
                        userPhotoPath = null,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Bottom subtle dish / rating pill overlay
            val dishOverlay = highlight?.highlightDish
                ?: place.signatureItems.firstOrNull()?.let { item ->
                    val ratingPart = place.communityRating?.let { " · ★ $it" }.orEmpty()
                    "$item$ratingPart"
                }
            if (!dishOverlay.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp),
                ) {
                    Text(
                        text = dishOverlay,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            // Double-tap animated heart pop
            androidx.compose.animation.AnimatedVisibility(
                visible = showBigHeartOverlay,
                enter = scaleIn(spring(dampingRatio = 0.5f)) + fadeIn(),
                exit = scaleOut() + fadeOut(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.94f),
                    modifier = Modifier.size(92.dp),
                )
            }
        }

        AnimatedVisibility(visible = showStarHint && !showStarRatingBar) {
            Text(
                text = stringResource(R.string.superstar_hold_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp),
            )
        }

        // Action Row: Standalone Heart (tap = red heart, hold+drag = emoji menu), Comment, Repost, Standalone Star (hold+drag = 1-5★ & Superstar), Save
        Box(modifier = Modifier.fillMaxWidth()) {
            // Floating Emoji Menu Popup while holding Heart (auto-dismisses on touch release)
            if (showReactionBar) {
                val yOffsetPx = with(density) { (-62).dp.roundToPx() }
                val xOffsetPx = with(density) { 12.dp.roundToPx() }
                Popup(
                    alignment = Alignment.TopStart,
                    offset = IntOffset(xOffsetPx, yOffsetPx),
                    properties = PopupProperties(focusable = false),
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 10.dp,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            REACTION_EMOJIS.forEachIndexed { idx, emoji ->
                                val isHovered = hoveredEmojiIdx == idx
                                val isChosen = interaction.reactionEmoji == emoji
                                val emojiScale by animateFloatAsState(
                                    targetValue = if (isHovered) 1.42f else 1f,
                                    animationSpec = spring(dampingRatio = 0.55f),
                                    label = "emojiScale$idx",
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = when {
                                        isHovered -> BrandEmerald.copy(alpha = 0.25f)
                                        isChosen -> MaterialTheme.colorScheme.surfaceVariant
                                        else -> Color.Transparent
                                    },
                                    modifier = Modifier
                                        .onGloballyPositioned { coords ->
                                            emojiOptionRects[idx] = coords.boundsInWindow()
                                        }
                                        .scale(emojiScale),
                                ) {
                                    Text(
                                        text = emoji,
                                        fontSize = 24.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating Star Rating Popup while holding Star (1–5★ + Superstar, auto-dismisses on touch release)
            if (showStarRatingBar) {
                val yOffsetPx = with(density) { (-66).dp.roundToPx() }
                val xOffsetPx = with(density) { 12.dp.roundToPx() }
                Popup(
                    alignment = Alignment.TopStart,
                    offset = IntOffset(xOffsetPx, yOffsetPx),
                    properties = PopupProperties(focusable = false),
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 12.dp,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            (1..5).forEach { value ->
                                val idx = value - 1
                                val isHovered = hoveredStarIdx == idx
                                val selected = !interaction.isSuperstar && interaction.starRating == value
                                val itemScale by animateFloatAsState(
                                    targetValue = if (isHovered) 1.24f else 1f,
                                    animationSpec = spring(dampingRatio = 0.55f),
                                    label = "starOptScale$value",
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = when {
                                        isHovered -> SuperstarGold
                                        selected -> BrandEmerald
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    modifier = Modifier
                                        .onGloballyPositioned { coords ->
                                            starOptionRects[idx] = coords.boundsInWindow()
                                        }
                                        .scale(itemScale),
                                ) {
                                    Text(
                                        text = "$value★",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (isHovered || selected) Color(0xFF1A1400) else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    )
                                }
                            }

                            val isSuperHovered = hoveredStarIdx == 5
                            val superScale by animateFloatAsState(
                                targetValue = if (isSuperHovered) 1.18f else 1f,
                                animationSpec = spring(dampingRatio = 0.55f),
                                label = "superOptScale",
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isSuperHovered || interaction.isSuperstar) SuperstarGold else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .onGloballyPositioned { coords ->
                                        starOptionRects[5] = coords.boundsInWindow()
                                    }
                                    .scale(superScale)
                                    .drawBehind {
                                        drawCircle(
                                            color = SuperstarGold.copy(alpha = glowAlpha * 0.4f),
                                            radius = size.maxDimension * 0.58f,
                                        )
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = stringResource(R.string.cd_superstar),
                                        tint = if (isSuperHovered || interaction.isSuperstar) Color(0xFF2B1C00) else SuperstarGold,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.superstar_label),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isSuperHovered || interaction.isSuperstar) Color(0xFF2B1C00) else Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val heartScale by animateFloatAsState(
                    targetValue = if (interaction.isFavorited || interaction.reactionEmoji != null) 1.12f else 1f,
                    animationSpec = spring(dampingRatio = 0.45f),
                    label = "heartScale",
                )

                // Standalone Heart: Tap = Red Heart toggle; Hold + Drag = Emoji Menu (disappears on release)
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .onGloballyPositioned { coords ->
                            heartAnchorRect = coords.boundsInWindow()
                        }
                        .pointerInput(place.id) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val longPressMs = viewConfiguration.longPressTimeoutMillis
                                val touchSlop = viewConfiguration.touchSlop
                                var isLongPressed = false
                                var releasedBeforeTimeout = false
                                var movedTooMuchBeforeLongPress = false

                                val deadline = System.currentTimeMillis() + longPressMs
                                while (System.currentTimeMillis() < deadline) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        releasedBeforeTimeout = true
                                        break
                                    }
                                    val dist = hypot(
                                        change.position.x - down.position.x,
                                        change.position.y - down.position.y,
                                    )
                                    if (dist > touchSlop) {
                                        movedTooMuchBeforeLongPress = true
                                        break
                                    }
                                }

                                if (releasedBeforeTimeout) {
                                    if (currentInteraction.reactionEmoji != null && currentInteraction.reactionEmoji != "❤️") {
                                        latestOnSelectEmoji(null)
                                    } else {
                                        latestOnToggleFavorite()
                                    }
                                    return@awaitEachGesture
                                }

                                if (movedTooMuchBeforeLongPress) {
                                    return@awaitEachGesture
                                }

                                // Entered long-press drag mode
                                isLongPressed = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                showReactionBar = true
                                showStarRatingBar = false
                                hoveredEmojiIdx = null

                                while (isLongPressed) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    change.consume()
                                    if (!change.pressed) {
                                        // Touch released -> apply hovered emoji & immediately hide menu
                                        val chosen = hoveredEmojiIdx
                                        showReactionBar = false
                                        hoveredEmojiIdx = null
                                        if (chosen != null && chosen in REACTION_EMOJIS.indices) {
                                            latestOnSelectEmoji(REACTION_EMOJIS[chosen])
                                        }
                                        break
                                    }
                                    val windowX = heartAnchorRect.left + change.position.x
                                    val matched = findHoveredOptionByX(windowX, emojiOptionRects)
                                    if (matched != hoveredEmojiIdx) {
                                        hoveredEmojiIdx = matched
                                        if (matched != null) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                                showReactionBar = false
                                hoveredEmojiIdx = null
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val customEmoji = interaction.reactionEmoji
                    if (customEmoji != null && customEmoji != "❤️") {
                        Text(
                            text = customEmoji,
                            fontSize = 22.sp,
                            modifier = Modifier.scale(heartScale),
                        )
                    } else {
                        Icon(
                            imageVector = if (interaction.isFavorited) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = stringResource(R.string.cd_favorite_hold),
                            tint = if (interaction.isFavorited) InstagramHeartRed else MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .size(26.dp)
                                .scale(heartScale),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenComments)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = stringResource(R.string.cd_comments),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(24.dp),
                    )
                    if (commentCount > 0) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "$commentCount",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                IconButton(onClick = onToggleRepost) {
                    Icon(
                        imageVector = if (interaction.isReposted) Icons.Rounded.Repeat else Icons.Outlined.Repeat,
                        contentDescription = stringResource(R.string.cd_repost),
                        tint = if (interaction.isReposted) BrandEmerald else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(25.dp),
                    )
                }

                // Separate Empty Star: Hold + Drag = 1–5★ & Superstar (disappears on release)
                // Selecting Superstar triggers radiant glow + burst + twinkling sparkles!
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .onGloballyPositioned { coords ->
                            starAnchorRect = coords.boundsInWindow()
                        }
                        .then(
                            if (interaction.isSuperstar) {
                                Modifier.drawBehind {
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val baseRadius = size.maxDimension * 0.56f
                                    // Soft pulsing golden radial aura
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                SuperstarGold.copy(alpha = 0.55f * glowAlpha),
                                                SuperstarGold.copy(alpha = 0.18f * glowAlpha),
                                                Color.Transparent,
                                            ),
                                            center = center,
                                            radius = baseRadius * 1.45f,
                                        ),
                                        radius = baseRadius * 1.45f,
                                        center = center,
                                    )
                                    // Burst ring when Superstar is newly selected
                                    if (superstarBurst.value in 0.01f..0.99f) {
                                        val p = superstarBurst.value
                                        drawCircle(
                                            color = SuperstarGold.copy(alpha = (1f - p) * 0.75f),
                                            radius = baseRadius * (0.7f + p * 1.2f),
                                            center = center,
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx() * (1f - p)),
                                        )
                                    }
                                    // Twinkling sparkle rays & 4-point star particles
                                    if (preferences.labsSparkleEffects) {
                                        val rayCount = 6
                                        for (i in 0 until rayCount) {
                                            val angleRad = ((sparkleRotation + i * (360f / rayCount)) * PI / 180.0)
                                            val r = baseRadius * (0.85f + 0.12f * glowAlpha)
                                            val px = center.x + (cos(angleRad) * r).toFloat()
                                            val py = center.y + (sin(angleRad) * r).toFloat()
                                            val starSize = if (i % 2 == 0) 3.8.dp.toPx() else 2.6.dp.toPx()
                                            val starPath = Path().apply {
                                                moveTo(px, py - starSize)
                                                lineTo(px + starSize * 0.35f, py - starSize * 0.35f)
                                                lineTo(px + starSize, py)
                                                lineTo(px + starSize * 0.35f, py + starSize * 0.35f)
                                                lineTo(px, py + starSize)
                                                lineTo(px - starSize * 0.35f, py + starSize * 0.35f)
                                                lineTo(px - starSize, py)
                                                lineTo(px - starSize * 0.35f, py - starSize * 0.35f)
                                                close()
                                            }
                                            drawPath(
                                                path = starPath,
                                                color = Color(0xFFFFF4B8).copy(alpha = 0.75f * glowAlpha),
                                            )
                                        }
                                    }
                                }
                            } else {
                                Modifier
                            },
                        )
                        .pointerInput(place.id) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val longPressMs = viewConfiguration.longPressTimeoutMillis
                                val touchSlop = viewConfiguration.touchSlop
                                var isLongPressed = false
                                var releasedBeforeTimeout = false
                                var movedTooMuchBeforeLongPress = false

                                val deadline = System.currentTimeMillis() + longPressMs
                                while (System.currentTimeMillis() < deadline) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        releasedBeforeTimeout = true
                                        break
                                    }
                                    val dist = hypot(
                                        change.position.x - down.position.x,
                                        change.position.y - down.position.y,
                                    )
                                    if (dist > touchSlop) {
                                        movedTooMuchBeforeLongPress = true
                                        break
                                    }
                                }

                                if (releasedBeforeTimeout) {
                                    if (currentInteraction.isSuperstar || currentInteraction.starRating != null) {
                                        latestOnSelectStarRating(null, false)
                                    } else {
                                        showStarHint = true
                                    }
                                    return@awaitEachGesture
                                }

                                if (movedTooMuchBeforeLongPress) {
                                    return@awaitEachGesture
                                }

                                // Entered long-press drag mode for star rating
                                isLongPressed = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                showStarRatingBar = true
                                showReactionBar = false
                                showStarHint = false
                                hoveredStarIdx = null

                                while (isLongPressed) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    change.consume()
                                    if (!change.pressed) {
                                        val chosen = hoveredStarIdx
                                        showStarRatingBar = false
                                        hoveredStarIdx = null
                                        if (chosen != null) {
                                            if (chosen == 5) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                latestOnSelectStarRating(5, true)
                                            } else if (chosen in 0..4) {
                                                latestOnSelectStarRating(chosen + 1, false)
                                            }
                                        }
                                        break
                                    }
                                    val windowX = starAnchorRect.left + change.position.x
                                    val matched = findHoveredOptionByX(windowX, starOptionRects)
                                    if (matched != hoveredStarIdx) {
                                        hoveredStarIdx = matched
                                        if (matched != null) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                                showStarRatingBar = false
                                hoveredStarIdx = null
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = when {
                                interaction.isSuperstar -> Icons.Rounded.AutoAwesome
                                interaction.starRating != null -> Icons.Rounded.Star
                                else -> Icons.Outlined.StarBorder
                            },
                            contentDescription = stringResource(R.string.cd_star_hold),
                            tint = when {
                                interaction.isSuperstar -> SuperstarGold
                                interaction.starRating != null -> SuperstarGold
                                else -> MaterialTheme.colorScheme.onBackground
                            },
                            modifier = Modifier
                                .size(25.dp)
                                .scale(if (interaction.isSuperstar) glowScale else 1f),
                        )
                        if (interaction.starRating != null && !interaction.isSuperstar) {
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "${interaction.starRating}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = SuperstarGold,
                            )
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                IconButton(onClick = onSharePlace) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = stringResource(R.string.share_place),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(22.dp),
                    )
                }

                IconButton(onClick = onToggleSave) {
                    Icon(
                        imageVector = if (placeState.isWantToTry) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (placeState.isWantToTry) stringResource(R.string.cd_remove_saved) else stringResource(R.string.pin_save),
                        tint = if (placeState.isWantToTry) BrandEmerald else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(25.dp),
                    )
                }
            }
        }

        // Counts + Caption + Comments teaser
        Column(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val totalLikes = (highlight?.baseApplauseCount ?: 0) + (if (interaction.isFavorited) 1 else 0)
            if (totalLikes > 0 || interaction.isReposted || interaction.reactionEmoji != null || interaction.isSuperstar) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (totalLikes > 0) {
                        Text(
                            text = pluralStringResource(R.plurals.post_likes_count, totalLikes, totalLikes),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    if (interaction.reactionEmoji != null) {
                        Text(
                            text = stringResource(R.string.post_you_reacted, interaction.reactionEmoji),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (interaction.isSuperstar) {
                        Text(
                            text = stringResource(R.string.post_superstar_awarded),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = SuperstarGold,
                        )
                    }
                    if (interaction.isReposted) {
                        Text(
                            text = stringResource(R.string.post_reposted),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(authorName)
                        append("  ")
                    }
                    append(caption)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(onClick = onOpenPlace),
            )

            if (topComment != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 3.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenComments),
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)) {
                                append(topComment.authorHandle)
                                append("  ")
                            }
                            append(topComment.body)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }

            Text(
                text = if (commentCount > 0) {
                    "View all $commentCount review(s) · Open place details"
                } else {
                    "${highlight?.timeAgoLabel ?: place.locationLabel()} · Add a review"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clickable(onClick = if (commentCount > 0) onOpenComments else onOpenPlace)
                    .padding(top = 2.dp),
            )
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        )
    }
}

private fun findHoveredOptionByX(
    windowX: Float,
    rects: Map<Int, Rect>,
): Int? {
    if (rects.isEmpty()) return null
    val exact = rects.entries.firstOrNull { (_, rect) ->
        windowX >= rect.left - 8f && windowX <= rect.right + 8f
    }?.key
    if (exact != null) return exact
    val minLeft = rects.values.minOf { it.left } - 36f
    val maxRight = rects.values.maxOf { it.right } + 36f
    if (windowX < minLeft || windowX > maxRight) return null
    return rects.entries.minByOrNull { (_, rect) ->
        kotlin.math.abs(windowX - rect.center.x)
    }?.key
}
