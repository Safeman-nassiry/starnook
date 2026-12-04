package com.starnook.app.ui.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.starnook.app.R
import com.starnook.app.core.GrowthAnalyticsTracker
import com.starnook.app.core.InAppReviewCoordinator
import com.starnook.app.data.auth.AuthGateway
import com.starnook.app.notifications.StarNookNotificationManager
import kotlinx.coroutines.launch
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.StarNookViewModel
import com.starnook.app.ui.components.AuthPromptSheet
import com.starnook.app.ui.components.ProfileSetupPromptSheet
import com.starnook.app.ui.screens.AddCustomPlaceScreen
import com.starnook.app.ui.screens.CollectionDetailScreen
import com.starnook.app.ui.screens.CreatorProfileScreen
import com.starnook.app.ui.screens.DiscoverScreen
import com.starnook.app.ui.screens.ListsScreen
import com.starnook.app.ui.screens.LogVisitScreen
import com.starnook.app.ui.screens.MapScreen
import com.starnook.app.ui.screens.OnboardingScreen
import com.starnook.app.ui.screens.PlaceDetailScreen
import com.starnook.app.ui.screens.ProfileScreen
import com.starnook.app.ui.screens.SearchScreen
import com.starnook.app.ui.screens.SettingsScreen
import com.starnook.app.ui.theme.BrandEmerald

private object Routes {
    const val ONBOARDING = "onboarding"
    const val DISCOVER = "discover"
    const val MAP = "map"
    const val LISTS = "lists"
    const val PROFILE = "profile"
    const val SEARCH = "search"
    const val ADD_PLACE = "add_place?placeId={placeId}"
    const val SETTINGS = "settings"
    const val PLACE_DETAIL = "place/{placeId}"
    const val LOG_VISIT = "log_visit/{placeId}?visitId={visitId}"
    const val COLLECTION_DETAIL = "collection/{collectionId}"
    const val CREATOR_PROFILE = "creator?name={name}&handle={handle}&initials={initials}&city={city}"

    fun addPlace(placeId: String? = null) =
        if (placeId == null) "add_place" else "add_place?placeId=$placeId"
    fun placeDetail(placeId: String) = "place/$placeId"
    fun logVisit(placeId: String, visitId: String? = null) =
        if (visitId == null) "log_visit/$placeId" else "log_visit/$placeId?visitId=$visitId"
    fun collectionDetail(collectionId: String) = "collection/$collectionId"
    fun creatorProfile(name: String, handle: String, initials: String, city: String) =
        "creator?name=${Uri.encode(name)}&handle=${Uri.encode(handle)}&initials=${Uri.encode(initials)}&city=${Uri.encode(city)}"
}

private data class TopDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

@Composable
fun StarNookAppShell(
    state: StarNookUiState,
    viewModel: StarNookViewModel,
    authGateway: AuthGateway,
    notificationManager: StarNookNotificationManager,
    appUpdateManager: com.starnook.app.data.update.AppUpdateManager = com.starnook.app.data.update.AppUpdateManager(),
    growthTracker: GrowthAnalyticsTracker? = null,
    pendingDeepLinkPlaceId: String? = null,
    onConsumeDeepLink: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var authPromptReason by remember { mutableStateOf<String?>(null) }
    var authAllowGuestSkip by remember { mutableStateOf(false) }
    var pendingAuthAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun requireAuth(reason: String, action: () -> Unit) {
        if (state.preferences.isSignedIn) {
            action()
        } else {
            authAllowGuestSkip = false
            authPromptReason = reason
            pendingAuthAction = action
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        if (!state.isReady) {
            Box(modifier = Modifier.fillMaxSize())
            return@Surface
        }

        if (!state.preferences.onboardingCompleted) {
            val welcomeReason = stringResource(R.string.auth_subtitle_modern)
            OnboardingScreen(
                onFinishToAuth = {
                    viewModel.finishOnboardingIntro()
                    authAllowGuestSkip = true
                    authPromptReason = welcomeReason
                },
            )
            return@Surface
        }

        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDest = navBackStackEntry?.destination

        LaunchedEffect(pendingDeepLinkPlaceId, state.placesById) {
            val targetId = pendingDeepLinkPlaceId
            if (!targetId.isNullOrBlank() && state.placesById.containsKey(targetId)) {
                navController.navigate(Routes.placeDetail(targetId)) {
                    launchSingleTop = true
                }
                onConsumeDeepLink()
            }
        }

        val topDestinations = listOf(
            TopDestination(Routes.DISCOVER, stringResource(R.string.nav_discover), Icons.Rounded.Explore, Icons.Outlined.Explore),
            TopDestination(Routes.MAP, stringResource(R.string.nav_map), Icons.Rounded.Map, Icons.Outlined.Map),
            TopDestination(Routes.LISTS, stringResource(R.string.nav_lists), Icons.Rounded.Bookmarks, Icons.Outlined.Bookmarks),
            TopDestination(Routes.PROFILE, stringResource(R.string.nav_profile), Icons.Rounded.Person, Icons.Outlined.Person),
        )

        val showBottomBar = topDestinations.any { dest ->
            currentDest?.hierarchy?.any { it.route == dest.route } == true
        }

        fun navigateTopTab(route: String) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        Scaffold(
            bottomBar = {
                if (showBottomBar) {
                    StarNookBottomBar(
                        destinations = topDestinations,
                        isSelected = { dest ->
                            currentDest?.hierarchy?.any { it.route == dest.route } == true
                        },
                        onSelect = { dest -> navigateTopTab(dest.route) },
                    )
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Routes.DISCOVER,
                modifier = Modifier.padding(innerPadding),
            ) {
                composable(Routes.DISCOVER) {
                    DiscoverScreen(
                        state = state,
                        onOpenSearch = { navController.navigate(Routes.SEARCH) },
                        onOpenAddPlace = {
                            requireAuth(context.getString(R.string.auth_reason_publish)) {
                                navController.navigate(Routes.addPlace())
                            }
                        },
                        onOpenPlace = { navController.navigate(Routes.placeDetail(it)) },
                        onOpenAuthorProfile = { name, handle, initials, isOwnProfile, city ->
                            if (isOwnProfile) {
                                navigateTopTab(Routes.PROFILE)
                            } else {
                                navController.navigate(Routes.creatorProfile(name, handle, initials, city))
                            }
                        },
                        onOpenSignIn = {
                            authPromptReason = context.getString(R.string.auth_reason_connect)
                            pendingAuthAction = null
                        },
                        onToggleSave = { placeId ->
                            requireAuth(context.getString(R.string.auth_reason_save)) {
                                viewModel.toggleWantToTry(placeId)
                            }
                        },
                        onToggleFavorite = { placeId ->
                            requireAuth(context.getString(R.string.auth_reason_favorite)) {
                                viewModel.toggleFavorite(placeId)
                            }
                        },
                        onSelectReaction = { placeId, emoji ->
                            requireAuth(context.getString(R.string.auth_reason_react)) {
                                viewModel.setReactionEmoji(placeId, emoji)
                            }
                        },
                        onSelectStarRating = { placeId, stars, isSuperstar ->
                            requireAuth(context.getString(R.string.auth_reason_rate)) {
                                viewModel.setStarRating(placeId, stars, isSuperstar)
                                if (isSuperstar && state.preferences.notifyReactionsAndComments) {
                                    val spotName = state.placesById[placeId]?.name ?: context.getString(R.string.spot_fallback_name)
                                    notificationManager.sendSocialActivityNotification(
                                        title = context.getString(R.string.notif_social_superstar_title),
                                        body = context.getString(R.string.notif_social_superstar_body, spotName),
                                        enabled = true,
                                    )
                                }
                            }
                        },
                        onToggleRepost = { placeId ->
                            requireAuth(context.getString(R.string.auth_reason_repost)) {
                                viewModel.toggleRepost(placeId)
                            }
                        },
                        onSelectCategory = viewModel::selectCategoryFilter,
                        onSelectCity = viewModel::selectCityFilter,
                        onSelectPrice = viewModel::selectPriceFilter,
                        onClearFilters = viewModel::clearFilters,
                        onToggleFollow = viewModel::toggleFollowHandle,
                        onRefreshFeed = { city ->
                            viewModel.syncLivePlacesForCity(city, autoOnlyIfSparse = false)
                        },
                        onAddComment = { placeId, body, parentCommentId ->
                            requireAuth(context.getString(R.string.auth_reason_comment)) {
                                viewModel.addComment(placeId, body, parentCommentId)
                                if (state.preferences.notifyReactionsAndComments) {
                                    val spotName = state.placesById[placeId]?.name ?: context.getString(R.string.spot_fallback_name)
                                    notificationManager.sendSocialActivityNotification(
                                        title = context.getString(R.string.notif_social_comment_title),
                                        body = context.getString(R.string.notif_social_comment_body, spotName),
                                        enabled = true,
                                    )
                                }
                            }
                        },
                        onToggleCommentLike = viewModel::toggleCommentLike,
                        onToggleCollectionMembership = { cId, pId ->
                            requireAuth(context.getString(R.string.auth_reason_collections)) {
                                viewModel.toggleCollectionMembership(cId, pId)
                            }
                        },
                        onHidePlace = viewModel::hidePlace,
                        onBlockHandle = viewModel::blockHandle,
                        onReportPost = { targetName, reason, details ->
                            viewModel.submitViolationReport(targetName, reason, details) {}
                        },
                    )
                }

                composable(Routes.MAP) {
                    MapScreen(
                        state = state,
                        savedViewport = viewModel.savedMapViewport,
                        onSaveViewport = viewModel::saveMapViewport,
                        onOpenPlace = { navController.navigate(Routes.placeDetail(it)) },
                        onToggleSave = { placeId ->
                            requireAuth(context.getString(R.string.auth_reason_map_save)) {
                                viewModel.toggleWantToTry(placeId)
                            }
                        },
                        onSyncLiveCity = { city, autoIfSparse ->
                            viewModel.syncLivePlacesForCity(city, autoIfSparse)
                        },
                        onSyncLiveArea = { lat, lng, city ->
                            viewModel.syncLivePlacesForArea(lat, lng, city)
                        },
                        onSelectGlobalCatalogPin = viewModel::selectGlobalCatalogPin,
                        onSyncGlobalCatalogBounds = { south, north, west, east ->
                            viewModel.syncGlobalCatalogForBounds(south, north, west, east)
                        },
                        onEnrichPlace = viewModel::enrichPlaceIfNeeded,
                        onDismissSyncMessage = viewModel::clearLiveSyncMessage,
                    )
                }

                composable(Routes.LISTS) {
                    ListsScreen(
                        state = state,
                        onOpenPlace = { navController.navigate(Routes.placeDetail(it)) },
                        onGoToDiscover = { navigateTopTab(Routes.DISCOVER) },
                        onToggleWantToTry = { placeId ->
                            requireAuth(context.getString(R.string.auth_reason_want_list)) {
                                viewModel.toggleWantToTry(placeId)
                            }
                        },
                        onLogVisit = { placeId ->
                            requireAuth(context.getString(R.string.auth_reason_log_visit)) {
                                navController.navigate(Routes.logVisit(placeId))
                            }
                        },
                        onMoveRankedVisit = viewModel::moveRankedVisit,
                        onCreateCollection = { title, desc, color ->
                            requireAuth(context.getString(R.string.auth_reason_create_collections)) {
                                viewModel.createCollection(title, desc, color)
                            }
                        },
                        onOpenCollection = { navController.navigate(Routes.collectionDetail(it)) },
                    )
                }

                composable(Routes.PROFILE) {
                    ProfileScreen(
                        state = state,
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onGoToDiscover = { navigateTopTab(Routes.DISCOVER) },
                        onOpenAddPlace = {
                            requireAuth(context.getString(R.string.auth_reason_publish)) {
                                navController.navigate(Routes.addPlace())
                            }
                        },
                        onOpenPlace = { navController.navigate(Routes.placeDetail(it)) },
                        onOpenSignIn = {
                            authPromptReason = context.getString(R.string.auth_reason_sign_in_providers)
                            pendingAuthAction = null
                        },
                        onSwitchAccount = { account ->
                            if (state.preferences.twoFactorEnabled) {
                                authPromptReason = context.getString(R.string.settings_sec_2fa_title)
                                pendingAuthAction = null
                            } else {
                                viewModel.switchAccount(account) {}
                            }
                        },
                        onDecodeAvatarPreview = viewModel::decodePreviewBitmap,
                        onCropAndSaveAvatar = viewModel::importCroppedAvatar,
                        onUpdateHomeCountry = { country ->
                            viewModel.updateSettingsPreferences(homeCountry = country)
                        },
                        onUpdateProfile = viewModel::updateProfile,
                        onStoryShared = viewModel::recordStoryShared,
                    )
                }

                composable(Routes.SEARCH) {
                    SearchScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onQueryChange = viewModel::updateSearchQuery,
                        onSelectCategory = viewModel::selectCategoryFilter,
                        onSelectCity = viewModel::selectCityFilter,
                        onSelectPrice = viewModel::selectPriceFilter,
                        onOpenPlace = { navController.navigate(Routes.placeDetail(it)) },
                        onToggleSave = { placeId ->
                            requireAuth(context.getString(R.string.auth_reason_save)) {
                                viewModel.toggleWantToTry(placeId)
                            }
                        },
                        onOpenAddCustomPlace = {
                            requireAuth(context.getString(R.string.auth_reason_publish)) {
                                navController.navigate(Routes.addPlace())
                            }
                        },
                        onSearchLiveOnline = viewModel::searchLivePlacesOnline,
                        onDismissSyncMessage = viewModel::clearLiveSyncMessage,
                    )
                }

                composable(
                    route = Routes.ADD_PLACE,
                    arguments = listOf(
                        navArgument("placeId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                    ),
                ) { entry ->
                    val editPlaceId = entry.arguments?.getString("placeId")
                    val existingPlace = editPlaceId?.let { state.placesById[it] }
                    AddCustomPlaceScreen(
                        defaultCity = state.preferences.homeCity,
                        themeMode = state.preferences.themeMode,
                        existingPlace = existingPlace,
                        onBack = { navController.popBackStack() },
                        onImportPhoto = viewModel::importPhoto,
                        onSavePlace = { name, cats, city, neighborhood, address, price, cuisines, desc, lat, lng, photos ->
                            if (existingPlace != null) {
                                viewModel.updateCustomPlace(
                                    placeId = existingPlace.id,
                                    name = name,
                                    categories = cats,
                                    city = city,
                                    neighborhood = neighborhood,
                                    address = address,
                                    priceTier = price,
                                    cuisines = cuisines,
                                    description = desc,
                                    latitude = lat,
                                    longitude = lng,
                                    photoPaths = photos,
                                ) {
                                    navController.popBackStack()
                                }
                            } else {
                                viewModel.addCustomPlace(
                                    name = name,
                                    categories = cats,
                                    city = city,
                                    neighborhood = neighborhood,
                                    address = address,
                                    priceTier = price,
                                    cuisines = cuisines,
                                    description = desc,
                                    latitude = lat,
                                    longitude = lng,
                                    photoPaths = photos,
                                ) { created ->
                                    if (state.preferences.notifyNearbySpots) {
                                        notificationManager.sendNearbySpotNotification(
                                            placeName = created.name,
                                            areaLabel = created.city,
                                            enabled = true,
                                        )
                                    }
                                    navController.popBackStack()
                                    navController.navigate(Routes.placeDetail(created.id))
                                }
                            }
                        },
                    )
                }

                composable(
                    route = Routes.PLACE_DETAIL,
                    arguments = listOf(navArgument("placeId") { type = NavType.StringType }),
                ) { entry ->
                    val placeId = entry.arguments?.getString("placeId").orEmpty()
                    LaunchedEffect(placeId) {
                        viewModel.refreshPlaceCommentsFromCloud(placeId)
                        viewModel.enrichPlaceIfNeeded(placeId)
                    }
                    PlaceDetailScreen(
                        placeId = placeId,
                        state = state,
                        onBack = { navController.popBackStack() },
                        onToggleWantToTry = { id ->
                            requireAuth(context.getString(R.string.auth_reason_save)) {
                                viewModel.toggleWantToTry(id)
                            }
                        },
                        onLogOrEditVisit = { pId, vId ->
                            requireAuth(context.getString(R.string.auth_reason_log_visit)) {
                                navController.navigate(Routes.logVisit(pId, vId))
                            }
                        },
                        onDeleteVisit = viewModel::deleteVisit,
                        onToggleCollectionMembership = { cId, pId ->
                            requireAuth(context.getString(R.string.auth_reason_collections)) {
                                viewModel.toggleCollectionMembership(cId, pId)
                            }
                        },
                        onCreateCollection = { t, d, hex ->
                            requireAuth(context.getString(R.string.auth_reason_create_collections)) {
                                viewModel.createCollection(t, d, hex)
                            }
                        },
                        onAddComment = { pId, body, parentCommentId ->
                            requireAuth(context.getString(R.string.auth_reason_comment)) {
                                viewModel.addComment(pId, body, parentCommentId)
                                if (state.preferences.notifyReactionsAndComments) {
                                    val spotName = state.placesById[pId]?.name ?: context.getString(R.string.spot_fallback_name)
                                    notificationManager.sendSocialActivityNotification(
                                        title = context.getString(R.string.notif_social_comment_title),
                                        body = context.getString(R.string.notif_social_comment_body, spotName),
                                        enabled = true,
                                    )
                                }
                            }
                        },
                        onDeleteComment = viewModel::deleteComment,
                        onToggleCommentLike = viewModel::toggleCommentLike,
                        onOpenPlace = { navController.navigate(Routes.placeDetail(it)) },
                        onEditCustomPlace = { id ->
                            requireAuth(context.getString(R.string.auth_reason_edit_place)) {
                                navController.navigate(Routes.addPlace(id))
                            }
                        },
                        onDeleteCustomPlace = { id ->
                            viewModel.deleteCustomPlace(id) {
                                navController.popBackStack()
                            }
                        },
                        onReportPlace = viewModel::submitViolationReport,
                        onBlockHandle = viewModel::blockHandle,
                        onStoryShared = viewModel::recordStoryShared,
                    )
                }

                composable(
                    route = Routes.LOG_VISIT,
                    arguments = listOf(
                        navArgument("placeId") { type = NavType.StringType },
                        navArgument("visitId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                    ),
                ) { entry ->
                    val placeId = entry.arguments?.getString("placeId").orEmpty()
                    val visitId = entry.arguments?.getString("visitId")
                    LogVisitScreen(
                        placeId = placeId,
                        existingVisitId = visitId,
                        state = state,
                        onImportPhoto = viewModel::importPhoto,
                        onSave = { exId, pId, date, tier, idx, dishes, tags, note, photos, companions ->
                            viewModel.saveVisit(
                                existingVisitId = exId,
                                placeId = pId,
                                visitedAtEpochMs = date,
                                tier = tier,
                                insertionIndexInTier = idx,
                                favoriteDishes = dishes,
                                tags = tags,
                                privateNote = note,
                                photoPaths = photos,
                                companions = companions,
                            ) {
                                navController.popBackStack()
                                if (tier != null) {
                                    val updatedRankedCount = state.rankedVisits.size + if (exId == null) 1 else 0
                                    context.findActivity()?.let { activity ->
                                        scope.launch {
                                            InAppReviewCoordinator(context, growthTracker)
                                                .maybePromptAfterRanking(activity, updatedRankedCount)
                                        }
                                    }
                                }
                            }
                        },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(
                    route = Routes.COLLECTION_DETAIL,
                    arguments = listOf(navArgument("collectionId") { type = NavType.StringType }),
                ) { entry ->
                    val collectionId = entry.arguments?.getString("collectionId").orEmpty()
                    CollectionDetailScreen(
                        collectionId = collectionId,
                        state = state,
                        onBack = { navController.popBackStack() },
                        onOpenPlace = { navController.navigate(Routes.placeDetail(it)) },
                        onGoToDiscover = { navigateTopTab(Routes.DISCOVER) },
                        onRemoveFromCollection = viewModel::toggleCollectionMembership,
                        onRenameCollection = viewModel::renameCollection,
                        onDeleteCollection = { id ->
                            viewModel.deleteCollection(id) {
                                navController.popBackStack()
                            }
                        },
                    )
                }

                composable(
                    route = Routes.CREATOR_PROFILE,
                    arguments = listOf(
                        navArgument("name") { type = NavType.StringType; defaultValue = "" },
                        navArgument("handle") { type = NavType.StringType; defaultValue = "" },
                        navArgument("initials") { type = NavType.StringType; defaultValue = "" },
                        navArgument("city") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { entry ->
                    val name = entry.arguments?.getString("name").orEmpty()
                    val handle = entry.arguments?.getString("handle").orEmpty()
                    val initials = entry.arguments?.getString("initials").orEmpty()
                    val city = entry.arguments?.getString("city").orEmpty()
                    CreatorProfileScreen(
                        authorName = name.ifBlank { city.ifBlank { "StarNook Guide" } },
                        authorHandle = handle,
                        authorInitials = initials,
                        cityFocus = city,
                        state = state,
                        onBack = { navController.popBackStack() },
                        onOpenPlace = { navController.navigate(Routes.placeDetail(it)) },
                        onToggleFollow = viewModel::toggleFollowHandle,
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        state = state,
                        notificationManager = notificationManager,
                        appUpdateManager = appUpdateManager,
                        onBack = { navController.popBackStack() },
                        onOpenSignIn = {
                            authPromptReason = "Link or switch your verified starnook account"
                            pendingAuthAction = null
                        },
                        onSwitchAccount = { account ->
                            if (state.preferences.twoFactorEnabled) {
                                authPromptReason = context.getString(R.string.settings_sec_2fa_title)
                                pendingAuthAction = null
                            } else {
                                viewModel.switchAccount(account) {}
                            }
                        },
                        onOpenSavedLists = {
                            navController.popBackStack()
                            navigateTopTab(Routes.LISTS)
                        },
                        onSignOut = viewModel::signOut,
                        onSetThemeMode = viewModel::setThemeMode,
                        onSetAppLanguage = viewModel::setAppLanguage,
                        onUpdateSettingsPreferences = { isPrivate, showTaste, nearby, reactions, weekly, homeCity, cats, homeCountry ->
                            viewModel.updateSettingsPreferences(
                                isPrivateAccount = isPrivate,
                                showTasteScoreOnProfile = showTaste,
                                notifyNearbySpots = nearby,
                                notifyReactionsAndComments = reactions,
                                notifyWeeklyRecap = weekly,
                                homeCity = homeCity,
                                preferredCategories = cats,
                                homeCountry = homeCountry,
                            )
                        },
                        onUpdateMediaAndDataSettings = viewModel::updateMediaAndDataSettings,
                        onSaveProfessionalProfile = viewModel::saveProfessionalProfile,
                        onImportPhoto = viewModel::importPhoto,
                        onSetTwoFactorEnabled = viewModel::setTwoFactorEnabled,
                        onUpdateLabsSettings = viewModel::updateLabsSettings,
                        onSubmitViolationReport = viewModel::submitViolationReport,
                        onClearImageCache = viewModel::clearImageCache,
                        onExportBackupJson = viewModel::exportBackupJson,
                        onImportBackupJson = viewModel::importBackupJson,
                        onDeleteAllData = { onDone ->
                            viewModel.deleteAllUserData {
                                onDone()
                            }
                        },
                        onUnblockHandle = viewModel::unblockHandle,
                        onRestoreHiddenPlaces = viewModel::restoreHiddenPlaces,
                    )
                }
            }
        }

        val reason = authPromptReason
        if (reason != null) {
            AuthPromptSheet(
                actionReason = reason,
                authGateway = authGateway,
                linkedAccounts = if (state.preferences.twoFactorEnabled) emptyList() else state.preferences.linkedAccounts,
                allowGuestSkip = authAllowGuestSkip,
                onSwitchAccount = { account ->
                    val queued = pendingAuthAction
                    authPromptReason = null
                    authAllowGuestSkip = false
                    pendingAuthAction = null
                    viewModel.switchAccount(account) {
                        queued?.invoke()
                    }
                },
                onDismiss = {
                    authPromptReason = null
                    authAllowGuestSkip = false
                    pendingAuthAction = null
                },
                onCompleteVerifiedSignIn = { provider, name, handle, identifier, avatarPath, verifiedAt, isBackendVerified ->
                    val queued = pendingAuthAction
                    authPromptReason = null
                    authAllowGuestSkip = false
                    pendingAuthAction = null
                    viewModel.signIn(
                        provider = provider,
                        displayName = name,
                        handle = handle,
                        identifier = identifier,
                        avatarPath = avatarPath,
                        verifiedAtEpochMs = verifiedAt,
                        isBackendVerified = isBackendVerified,
                    ) {
                        queued?.invoke()
                    }
                },
            )
        } else if (state.preferences.isSignedIn && !state.preferences.hasPromptedProfileSetup) {
            // Instagram-style one-time profile completion reminder after first sign-in
            ProfileSetupPromptSheet(
                preferences = state.preferences,
                onDecodeAvatarPreview = viewModel::decodePreviewBitmap,
                onCropAndSaveAvatar = viewModel::importCroppedAvatar,
                onSaveProfile = { name, handle, bio, city, cats, avatar ->
                    viewModel.updateProfile(name, handle, bio, city, cats, avatar)
                },
                onSkip = viewModel::markProfileSetupPrompted,
            )
        }
    }
}

/**
 * Sleek Instagram-style bottom bar: icons ONLY (no visible text labels),
 * preserving contentDescription semantics for accessibility and UI tests.
 */
@Composable
private fun StarNookBottomBar(
    destinations: List<TopDestination>,
    isSelected: (TopDestination) -> Boolean,
    onSelect: (TopDestination) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        tonalElevation = 0.dp,
    ) {
        Column {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(54.dp)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                destinations.forEach { dest ->
                    val selected = isSelected(dest)
                    val tint = if (selected) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onSelect(dest) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = dest.label,
                            tint = tint,
                            modifier = Modifier.size(27.dp),
                        )
                        Spacer(Modifier.height(4.dp))
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .background(BrandEmerald, CircleShape),
                            )
                        } else {
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
