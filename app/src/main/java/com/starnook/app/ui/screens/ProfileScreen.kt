package com.starnook.app.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.starnook.app.R
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.components.AvatarCropDialog
import com.starnook.app.ui.components.EmptyStateView
import com.starnook.app.ui.components.PersonalScoreBadge
import com.starnook.app.ui.components.PlaceArtworkBanner
import com.starnook.app.ui.i18n.localizedCategoryLabel
import com.starnook.app.ui.i18n.localizedDisplayName
import com.starnook.app.ui.i18n.localizedName
import com.starnook.app.ui.i18n.localizedPluralName
import com.starnook.app.ui.theme.BrandBrunswick
import com.starnook.app.ui.theme.BrandEmerald
import com.starnook.app.ui.theme.BrandPolar
import com.starnook.app.ui.theme.SuperstarGold
import java.io.File
import java.util.Locale

private enum class ProfileTab(val titleRes: Int) {
    POSTS(R.string.profile_posts_tab),
    REPOSTS(R.string.profile_reposts_tab),
    FAVORITES(R.string.profile_favorites_tab),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    state: StarNookUiState,
    onOpenSettings: () -> Unit,
    onGoToDiscover: () -> Unit,
    onOpenAddPlace: () -> Unit,
    onOpenPlace: (String) -> Unit,
    onOpenSignIn: () -> Unit,
    onDecodeAvatarPreview: suspend (Uri) -> Bitmap?,
    onCropAndSaveAvatar: suspend (Uri, Float, Float, Float, Float) -> String?,
    onUpdateProfile: (
        displayName: String,
        handle: String,
        bio: String,
        homeCity: String,
        categories: Set<PlaceCategory>,
        avatarPath: String?,
    ) -> Unit,
) {
    val context = LocalContext.current
    val prefs = state.preferences
    val taste = state.tasteProfile
    var showEditDialog by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }

    val publishedPosts = remember(state.places, state.visits) { state.userPublishedPosts() }
    val repostedPlaces = remember(state.postInteractionsByPlaceId, state.placesById) { state.repostedPlaces() }
    val favoritePlaces = remember(state.postInteractionsByPlaceId, state.placesById) { state.favoritePlaces() }

    val directAvatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            pendingCropUri = uri
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        // Top header bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(prefs.handle, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = if (prefs.isSignedIn) {
                            stringResource(R.string.profile_signed_in_via, prefs.authProvider.localizedDisplayName())
                        } else {
                            stringResource(R.string.settings_sec_guest)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (prefs.isVerified) BrandEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row {
                    if (!prefs.isSignedIn) {
                        IconButton(onClick = onOpenSignIn) {
                            Icon(
                                Icons.AutoMirrored.Outlined.Login,
                                contentDescription = stringResource(R.string.sign_in),
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                    IconButton(onClick = { showEditDialog = true }) {
                        Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.cd_edit_profile))
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.settings_title))
                    }
                }
            }
        }

        // Instagram-style Avatar (tap to choose & crop!) + Stats + Bio
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .border(
                                width = 1.5.dp,
                                color = MaterialTheme.colorScheme.outline,
                                shape = CircleShape,
                            )
                            .clickable {
                                directAvatarPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            }
                            .padding(4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val avatar = prefs.avatarPath
                        if (!avatar.isNullOrBlank() && File(avatar).exists()) {
                            AsyncImage(
                                model = File(avatar),
                                contentDescription = stringResource(R.string.cd_profile_photo_tap),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                            )
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Outlined.Person,
                                        contentDescription = stringResource(R.string.cd_choose_profile_photo),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .size(24.dp)
                                .align(Alignment.BottomEnd),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(4.dp),
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        StatCounter(stringResource(R.string.profile_posts_tab), publishedPosts.size.toString())
                        StatCounter(stringResource(R.string.profile_following_stat), prefs.followedHandles.size.toString())
                        StatCounter(stringResource(R.string.profile_favorites_tab), favoritePlaces.size.toString())
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(prefs.displayName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text(
                    text = prefs.homeCity + (prefs.authIdentifier?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (prefs.bio.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(prefs.bio, style = MaterialTheme.typography.bodyMedium)
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(stringResource(R.string.profile_edit))
                    }
                    OutlinedButton(
                        onClick = onOpenAddPlace,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.profile_new_post))
                    }
                }
            }
        }

        // Optional Taste Profile card (respects Pinterest privacy toggle)
        if (prefs.showTasteScoreOnProfile && taste.visitedCount > 0) {
            item {
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.profile_taste_title), style = MaterialTheme.typography.titleMedium)
                            taste.averagePersonalScore?.let { avg ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        text = stringResource(R.string.profile_avg_score, String.format(Locale.US, "%.1f", avg)),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                        taste.topCategories.take(3).forEach { item ->
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(item.category.localizedPluralName(), style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = pluralStringResource(R.plurals.profile_category_visits, item.count, item.count) +
                                            (item.averageScore?.let { " · $it" } ?: ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = {
                                        (item.count.toFloat() / taste.visitedCount.coerceAtLeast(1).toFloat())
                                            .coerceIn(0f, 1f)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(50)),
                                )
                            }
                        }
                        val shareTasteCardLabel = stringResource(R.string.profile_share_taste_card)
                        OutlinedButton(
                            onClick = {
                                val topList = state.rankedVisits.take(5).mapIndexedNotNull { idx, v ->
                                    val p = state.placesById[v.placeId] ?: return@mapIndexedNotNull null
                                    "${idx + 1}. ${p.name} (${p.city}) — ${v.personalScore}/10"
                                }.joinToString("\n")
                                val shareText = buildString {
                                    appendLine("${prefs.displayName}'s starnook Taste Card")
                                    appendLine("Visited: ${taste.visitedCount} · Favorites: ${favoritePlaces.size}")
                                    if (topList.isNotBlank()) {
                                        appendLine("\nTop Ranked Spots:")
                                        appendLine(topList)
                                    }
                                    append("\nstarnook")
                                }
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, shareTasteCardLabel))
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(shareTasteCardLabel)
                        }
                    }
                }
            }
        }

        // Instagram-style 3-Tab Switcher: Posts | Reposts | Favorites
        item {
            Spacer(Modifier.height(14.dp))
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background,
            ) {
                ProfileTab.entries.forEachIndexed { idx, tab ->
                    val icon = when (tab) {
                        ProfileTab.POSTS -> Icons.Outlined.GridOn
                        ProfileTab.REPOSTS -> Icons.Outlined.Repeat
                        ProfileTab.FAVORITES -> Icons.Outlined.FavoriteBorder
                    }
                    val tabTitle = stringResource(tab.titleRes)
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        icon = { Icon(icon, contentDescription = tabTitle) },
                        text = { Text(tabTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        }

        val activeList = when (ProfileTab.entries[selectedTab]) {
            ProfileTab.POSTS -> publishedPosts
            ProfileTab.REPOSTS -> repostedPlaces
            ProfileTab.FAVORITES -> favoritePlaces
        }

        if (activeList.isEmpty()) {
            item {
                when (ProfileTab.entries[selectedTab]) {
                    ProfileTab.POSTS -> EmptyStateView(
                        icon = Icons.Outlined.GridOn,
                        title = stringResource(R.string.profile_posts_empty_title),
                        message = stringResource(R.string.profile_posts_empty_msg),
                        actionLabel = stringResource(R.string.profile_posts_empty_btn),
                        onAction = onOpenAddPlace,
                    )
                    ProfileTab.REPOSTS -> EmptyStateView(
                        icon = Icons.Outlined.Repeat,
                        title = stringResource(R.string.profile_reposts_empty_title),
                        message = stringResource(R.string.profile_reposts_empty_msg),
                        actionLabel = stringResource(R.string.profile_reposts_empty_btn),
                        onAction = onGoToDiscover,
                    )
                    ProfileTab.FAVORITES -> EmptyStateView(
                        icon = Icons.Outlined.FavoriteBorder,
                        title = stringResource(R.string.profile_favorites_empty_title),
                        message = stringResource(R.string.profile_favorites_empty_msg),
                        actionLabel = stringResource(R.string.profile_favorites_empty_btn),
                        onAction = onGoToDiscover,
                    )
                }
            }
        } else {
            val chunkedRows = activeList.chunked(2)
            items(chunkedRows) { rowPlaces ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowPlaces.forEach { place ->
                        ProfilePlaceTile(
                            place = place,
                            state = state,
                            onClick = { onOpenPlace(place.id) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowPlaces.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    pendingCropUri?.let { uri ->
        AvatarCropDialog(
            imageUri = uri,
            onDecodeBitmap = onDecodeAvatarPreview,
            onCropAndSave = onCropAndSaveAvatar,
            onResult = { croppedPath ->
                pendingCropUri = null
                if (!croppedPath.isNullOrBlank()) {
                    onUpdateProfile(
                        prefs.displayName,
                        prefs.handle,
                        prefs.bio,
                        prefs.homeCity,
                        prefs.preferredCategories,
                        croppedPath,
                    )
                }
            },
            onDismiss = { pendingCropUri = null },
        )
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(prefs.displayName) }
        var handle by remember { mutableStateOf(prefs.handle) }
        var bio by remember { mutableStateOf(prefs.bio) }
        var city by remember { mutableStateOf(prefs.homeCity) }
        var cats by remember { mutableStateOf(prefs.preferredCategories) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(stringResource(R.string.profile_edit)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            showEditDialog = false
                            directAvatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (prefs.avatarPath == null) {
                                stringResource(R.string.profile_choose_resize_photo)
                            } else {
                                stringResource(R.string.profile_change_resize_photo)
                            },
                        )
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.profile_field_name)) }, singleLine = true)
                    OutlinedTextField(value = handle, onValueChange = { handle = it }, label = { Text(stringResource(R.string.profile_field_handle)) }, singleLine = true)
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text(stringResource(R.string.onboarding_home_city)) }, singleLine = true)
                    OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text(stringResource(R.string.profile_field_bio)) }, minLines = 2)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlaceCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = cat in cats,
                                onClick = { cats = if (cat in cats) cats - cat else cats + cat },
                                label = { Text(cat.localizedName()) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProfile(name, handle, bio, city, cats, prefs.avatarPath)
                        showEditDialog = false
                    },
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun ProfilePlaceTile(
    place: Place,
    state: StarNookUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val placeState = state.stateFor(place)
    val interaction = state.interactionFor(place.id)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.88f)
                .clip(RoundedCornerShape(16.dp))
                .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
        ) {
            PlaceArtworkBanner(
                place = place,
                userPhotoPath = placeState.primaryPhotoPath,
                modifier = Modifier.fillMaxSize(),
            )
            if (interaction.isSuperstar) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = SuperstarGold,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = stringResource(R.string.cd_superstar),
                            tint = androidx.compose.ui.graphics.Color(0xFF1A1400),
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = stringResource(R.string.superstar_label),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = androidx.compose.ui.graphics.Color(0xFF1A1400),
                        )
                    }
                }
            } else {
                placeState.latestVisit?.personalScore?.let { score ->
                    PersonalScoreBadge(
                        score = score,
                        tier = placeState.latestVisit.tier,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = place.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "${place.city} · ${place.localizedCategoryLabel()}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StatCounter(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
