package com.starnook.app.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.StarNookViewModel
import com.starnook.app.ui.screens.AddCustomPlaceScreen
import com.starnook.app.ui.screens.CollectionDetailScreen
import com.starnook.app.ui.screens.DiscoverScreen
import com.starnook.app.ui.screens.ListsScreen
import com.starnook.app.ui.screens.LogVisitScreen
import com.starnook.app.ui.screens.MapScreen
import com.starnook.app.ui.screens.OnboardingScreen
import com.starnook.app.ui.screens.PlaceDetailScreen
import com.starnook.app.ui.screens.ProfileScreen
import com.starnook.app.ui.screens.SearchScreen
import com.starnook.app.ui.screens.SettingsScreen

private object Routes {
    const val ONBOARDING = "onboarding"
    const val DISCOVER = "discover"
    const val MAP = "map"
    const val LISTS = "lists"
    const val PROFILE = "profile"
    const val SEARCH = "search"
    const val ADD_PLACE = "add_place"
    const val SETTINGS = "settings"
    const val PLACE_DETAIL = "place/{placeId}"
    const val LOG_VISIT = "log_visit/{placeId}?visitId={visitId}"
    const val COLLECTION_DETAIL = "collection/{collectionId}"

    fun placeDetail(placeId: String) = "place/$placeId"
    fun logVisit(placeId: String, visitId: String? = null) =
        if (visitId == null) "log_visit/$placeId" else "log_visit/$placeId?visitId=$visitId"
    fun collectionDetail(collectionId: String) = "collection/$collectionId"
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
) {
    if (!state.isReady) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }

    if (!state.preferences.onboardingCompleted) {
        OnboardingScreen(
            onComplete = { name, city, categories ->
                viewModel.completeOnboarding(name, city, categories)
            },
        )
        return
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination

    val topDestinations = listOf(
        TopDestination(Routes.DISCOVER, "Discover", Icons.Rounded.Explore, Icons.Outlined.Explore),
        TopDestination(Routes.MAP, "Map", Icons.Rounded.Map, Icons.Outlined.Map),
        TopDestination(Routes.LISTS, "Lists", Icons.Rounded.Bookmarks, Icons.Outlined.Bookmarks),
        TopDestination(Routes.PROFILE, "Profile", Icons.Rounded.Person, Icons.Outlined.Person),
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
                NavigationBar {
                    topDestinations.forEach { dest ->
                        val selected = currentDest?.hierarchy?.any { it.route == dest.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTopTab(dest.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                )
                            },
                            label = { Text(dest.label) },
                        )
                    }
                }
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
                    onOpenAddPlace = { navController.navigate(Routes.ADD_PLACE) },
                    onOpenPlace = { navController.navigate(Routes.placeDetail(it)) },
                    onToggleSave = viewModel::toggleWantToTry,
                    onSelectCategory = viewModel::selectCategoryFilter,
                    onSelectCity = viewModel::selectCityFilter,
                    onSelectPrice = viewModel::selectPriceFilter,
                    onClearFilters = viewModel::clearFilters,
                )
            }

            composable(Routes.MAP) {
                MapScreen(
                    state = state,
                    onOpenPlace = { navController.navigate(Routes.placeDetail(it)) },
                    onToggleSave = viewModel::toggleWantToTry,
                )
            }

            composable(Routes.LISTS) {
                ListsScreen(
                    state = state,
                    onOpenPlace = { navController.navigate(Routes.placeDetail(it)) },
                    onGoToDiscover = { navigateTopTab(Routes.DISCOVER) },
                    onToggleWantToTry = viewModel::toggleWantToTry,
                    onLogVisit = { placeId -> navController.navigate(Routes.logVisit(placeId)) },
                    onMoveRankedVisit = viewModel::moveRankedVisit,
                    onCreateCollection = viewModel::createCollection,
                    onOpenCollection = { navController.navigate(Routes.collectionDetail(it)) },
                )
            }

            composable(Routes.PROFILE) {
                ProfileScreen(
                    state = state,
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onGoToDiscover = { navigateTopTab(Routes.DISCOVER) },
                    onImportAvatar = viewModel::importPhoto,
                    onUpdateProfile = viewModel::updateProfile,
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
                    onToggleSave = viewModel::toggleWantToTry,
                    onOpenAddCustomPlace = { navController.navigate(Routes.ADD_PLACE) },
                )
            }

            composable(Routes.ADD_PLACE) {
                AddCustomPlaceScreen(
                    defaultCity = state.preferences.homeCity,
                    onBack = { navController.popBackStack() },
                    onCreatePlace = { name, cat, city, neighborhood, address, price, cuisines, desc, lat, lng ->
                        viewModel.addCustomPlace(
                            name = name,
                            category = cat,
                            city = city,
                            neighborhood = neighborhood,
                            address = address,
                            priceTier = price,
                            cuisines = cuisines,
                            description = desc,
                            latitude = lat,
                            longitude = lng,
                        ) { created ->
                            navController.popBackStack()
                            navController.navigate(Routes.placeDetail(created.id))
                        }
                    },
                )
            }

            composable(
                route = Routes.PLACE_DETAIL,
                arguments = listOf(navArgument("placeId") { type = NavType.StringType }),
            ) { entry ->
                val placeId = entry.arguments?.getString("placeId").orEmpty()
                PlaceDetailScreen(
                    placeId = placeId,
                    state = state,
                    onBack = { navController.popBackStack() },
                    onToggleWantToTry = viewModel::toggleWantToTry,
                    onLogOrEditVisit = { pId, vId -> navController.navigate(Routes.logVisit(pId, vId)) },
                    onDeleteVisit = viewModel::deleteVisit,
                    onToggleCollectionMembership = viewModel::toggleCollectionMembership,
                    onCreateCollection = viewModel::createCollection,
                    onOpenPlace = { navController.navigate(Routes.placeDetail(it)) },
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

            composable(Routes.SETTINGS) {
                SettingsScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onSetThemeMode = viewModel::setThemeMode,
                    onExportBackupJson = viewModel::exportBackupJson,
                    onImportBackupJson = viewModel::importBackupJson,
                    onDeleteAllData = { onDone ->
                        viewModel.deleteAllUserData {
                            onDone()
                        }
                    },
                )
            }
        }
    }
}
