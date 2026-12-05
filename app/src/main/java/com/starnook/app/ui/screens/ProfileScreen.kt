package com.starnook.app.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Storefront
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.starnook.app.core.PlaceShareFormatter
import com.starnook.app.core.StoryCardTheme
import com.starnook.app.core.StoryShareCardRenderer
import com.starnook.app.ui.components.StoryShareCustomizerSheet
import com.starnook.app.domain.model.LinkedAccount
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.ProfessionalAccountType
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.components.AccountSwitcherSheet
import com.starnook.app.ui.components.AvatarCropDialog
import com.starnook.app.ui.components.EmptyStateView
import com.starnook.app.ui.components.GlobalLocationPicker
import com.starnook.app.ui.components.PersonalScoreBadge
import com.starnook.app.ui.components.PlaceArtworkBanner
import com.starnook.app.ui.i18n.localizedCategoryLabel
import com.starnook.app.ui.i18n.localizedName
import com.starnook.app.ui.i18n.localizedPluralName
import com.starnook.app.ui.theme.BrandBrunswick
import com.starnook.app.ui.theme.BrandEmerald
import com.starnook.app.ui.theme.BrandPolar
import com.starnook.app.ui.theme.SuperstarGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    onSwitchAccount: (LinkedAccount) -> Unit = {},
    onDecodeAvatarPreview: suspend (Uri) -> Bitmap?,
    onCropAndSaveAvatar: suspend (Uri, Float, Float, Float, Float) -> String?,
    onUpdateHomeCountry: (String) -> Unit = {},
    onStoryShared: () -> Unit = {},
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
    val scope = rememberCoroutineScope()
    val prefs = state.preferences
    val taste = state.tasteProfile
    var showEditDialog by remember { mutableStateOf(false) }
    var showAccountSwitcher by remember { mutableStateOf(false) }
    var showTasteStoryStudio by remember { mutableStateOf(false) }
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
        // Top header bar (clean Instagram-style @handle switcher — never shows "Signed in via Google")
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            if (prefs.isSignedIn || prefs.linkedAccounts.isNotEmpty()) {
                                showAccountSwitcher = true
                            } else {
                                onOpenSignIn()
                            }
                        }
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(prefs.handle, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.account_switcher_title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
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
                        val isRemoteAvatar = avatar?.startsWith("https://", ignoreCase = true) == true ||
                            avatar?.startsWith("http://", ignoreCase = true) == true
                        if (!avatar.isNullOrBlank() && (isRemoteAvatar || File(avatar).exists())) {
                            AsyncImage(
                                model = if (isRemoteAvatar) avatar else File(avatar),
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
                val pro = prefs.professionalProfile
                Text(
                    text = if (pro.accountType == ProfessionalAccountType.VENUE && pro.businessName.isNotBlank()) {
                        pro.businessName
                    } else {
                        prefs.displayName
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                if (pro.isProfessional) {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = BrandEmerald.copy(alpha = 0.14f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Storefront,
                                contentDescription = null,
                                tint = BrandEmerald,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (pro.accountType == ProfessionalAccountType.VENUE) {
                                    pro.category.localizedName()
                                } else {
                                    pro.creatorSpecialty.ifBlank { stringResource(R.string.settings_pro_badge_creator) }
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = BrandEmerald,
                            )
                        }
                    }
                }
                val locationSubtitle = buildString {
                    val cityVal = if (pro.isProfessional && pro.city.isNotBlank()) pro.city else prefs.homeCity
                    val countryVal = if (pro.isProfessional && pro.country.isNotBlank()) pro.country else prefs.homeCountry
                    append(cityVal)
                    if (countryVal.isNotBlank()) {
                        append(", ")
                        append(countryVal)
                    }
                }
                if (locationSubtitle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = locationSubtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (prefs.bio.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(prefs.bio, style = MaterialTheme.typography.bodyMedium)
                }

                // Professional Venue Showcase: Opening hours, address, gallery photos & menu prices
                if (pro.accountType == ProfessionalAccountType.VENUE &&
                    (pro.openingHours.isNotBlank() || pro.address.isNotBlank() || pro.venuePhotoPaths.isNotEmpty() || pro.menuItems.isNotEmpty())
                ) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (pro.openingHours.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Schedule, contentDescription = null, tint = BrandEmerald, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(pro.openingHours, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (pro.address.isNotBlank()) {
                                Text(
                                    text = pro.address + (pro.phone.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (pro.venuePhotoPaths.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(pro.venuePhotoPaths) { path ->
                                        AsyncImage(
                                            model = File(path),
                                            contentDescription = pro.businessName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(76.dp)
                                                .clip(RoundedCornerShape(10.dp)),
                                        )
                                    }
                                }
                            }
                            if (pro.menuItems.isNotEmpty()) {
                                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.RestaurantMenu, contentDescription = null, tint = BrandEmerald, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.settings_pro_menu_header),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                                pro.menuItems.take(6).forEach { entry ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(entry.name, style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            text = "${entry.price} ${entry.currency}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = BrandEmerald,
                                        )
                                    }
                                }
                            }
                        }
                    }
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
                            onClick = { showTasteStoryStudio = true },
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

    if (showAccountSwitcher) {
        AccountSwitcherSheet(
            preferences = prefs,
            onSwitchAccount = onSwitchAccount,
            onAddAccount = onOpenSignIn,
            onDismiss = { showAccountSwitcher = false },
        )
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(prefs.displayName) }
        var handle by remember { mutableStateOf(prefs.handle) }
        var bio by remember { mutableStateOf(prefs.bio) }
        var country by remember { mutableStateOf(prefs.homeCountry) }
        var city by remember { mutableStateOf(prefs.homeCity) }
        var cats by remember { mutableStateOf(prefs.preferredCategories) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(stringResource(R.string.profile_edit)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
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
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.profile_field_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = handle, onValueChange = { handle = it }, label = { Text(stringResource(R.string.profile_field_handle)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    GlobalLocationPicker(
                        country = country,
                        city = city,
                        onLocationChanged = { nextCountry, nextCity ->
                            country = nextCountry
                            city = nextCity
                        },
                    )
                    OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text(stringResource(R.string.profile_field_bio)) }, minLines = 2, modifier = Modifier.fillMaxWidth())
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
                        onUpdateHomeCountry(country)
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
    if (showTasteStoryStudio) {
        val tasteShareTitle = stringResource(R.string.profile_share_taste_card)
        val topSpots = remember(state.rankedVisits, state.placesById) {
            state.rankedVisits.take(5).mapNotNull { v ->
                val p = state.placesById[v.placeId] ?: return@mapNotNull null
                val score = v.personalScore ?: return@mapNotNull null
                Triple(p.name, p.city, score)
            }
        }
        val tasteGalleryPhotos = remember(state.rankedVisits, state.placesById, favoritePlaces) {
            buildList {
                state.rankedVisits.take(6).forEach { v ->
                    addAll(v.photoPaths)
                    state.placesById[v.placeId]?.photoPaths?.let(::addAll)
                }
                favoritePlaces.take(6).forEach { p -> addAll(p.photoPaths) }
            }.distinct().filter {
                it.startsWith("https://", ignoreCase = true) ||
                    it.startsWith("http://", ignoreCase = true) ||
                    File(it).exists()
            }.take(12)
        }
        val shareText = remember(prefs.displayName, taste.visitedCount, favoritePlaces.size, topSpots) {
            val topList = topSpots.mapIndexed { idx, (spotName, city, score) ->
                "${idx + 1}. $spotName ($city) — $score/10"
            }.joinToString("\n")
            buildString {
                appendLine("${prefs.displayName}'s starnook Taste Card")
                appendLine("Visited: ${taste.visitedCount} · Favorites: ${favoritePlaces.size}")
                if (topList.isNotBlank()) {
                    appendLine("\nTop Ranked Spots:")
                    appendLine(topList)
                }
                append("\nStarNook: ${PlaceShareFormatter.defaultDownloadUrl()}")
            }
        }
        val topCityLabel = taste.topCities.firstOrNull()?.city ?: prefs.homeCity
        StoryShareCustomizerSheet(
            galleryPhotos = tasteGalleryPhotos,
            initialTheme = StoryCardTheme.ATELIER,
            shareText = shareText,
            chooserTitle = tasteShareTitle,
            renderPreview = { theme, photoSource ->
                StoryShareCardRenderer.renderTasteProfilePreviewBitmap(
                    context = context,
                    displayName = prefs.displayName,
                    handle = prefs.handle,
                    visitedCount = taste.visitedCount,
                    favoritesCount = favoritePlaces.size,
                    topCity = topCityLabel,
                    topRankedSpots = topSpots,
                    theme = theme,
                    backgroundPhotoSource = photoSource,
                )
            },
            renderFullCard = { theme, photoSource ->
                StoryShareCardRenderer.renderTasteProfileStoryCard(
                    context = context,
                    displayName = prefs.displayName,
                    handle = prefs.handle,
                    visitedCount = taste.visitedCount,
                    favoritesCount = favoritePlaces.size,
                    topCity = topCityLabel,
                    topRankedSpots = topSpots,
                    theme = theme,
                    backgroundPhotoSource = photoSource,
                )
            },
            onShared = onStoryShared,
            onDismiss = { showTasteStoryStudio = false },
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
