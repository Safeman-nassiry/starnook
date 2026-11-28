package com.starnook.app.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.starnook.app.R
import com.starnook.app.domain.model.PlaceCollection
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.components.ConfirmDestructiveDialog
import com.starnook.app.ui.components.EmptyStateView
import com.starnook.app.ui.components.PersonalScoreBadge
import com.starnook.app.ui.components.PlaceArtworkBanner
import com.starnook.app.ui.i18n.localizedCategoryLabel
import com.starnook.app.ui.i18n.localizedName

@Composable
fun ListsScreen(
    state: StarNookUiState,
    onOpenPlace: (String) -> Unit,
    onGoToDiscover: () -> Unit,
    onToggleWantToTry: (String) -> Unit,
    onLogVisit: (String) -> Unit,
    onMoveRankedVisit: (visitId: String, moveUp: Boolean) -> Unit,
    onCreateCollection: (title: String, description: String, accentHex: Long) -> Unit,
    onOpenCollection: (String) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val wantToTryPlaces = remember(state.places, state.savedPlaceIds) {
        state.places.filter { it.id in state.savedPlaceIds }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(stringResource(R.string.your_lists), style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(10.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val tabs = listOf(
                        stringResource(R.string.lists_visited_tab, state.rankedVisits.size),
                        stringResource(R.string.lists_want_tab, wantToTryPlaces.size),
                        stringResource(R.string.lists_collections_tab, state.collections.size),
                    )
                    tabs.forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                            icon = {},
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    if (state.rankedVisits.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Outlined.RestaurantMenu,
                            title = stringResource(R.string.lists_empty_ranked_title),
                            message = stringResource(R.string.lists_empty_ranked_msg),
                            actionLabel = stringResource(R.string.lists_explore_places),
                            onAction = onGoToDiscover,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            itemsIndexed(state.rankedVisits, key = { _, v -> v.id }) { index, visit ->
                                val place = state.placesById[visit.placeId] ?: return@itemsIndexed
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
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "#${index + 1}",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.width(34.dp),
                                        )
                                        PlaceArtworkBanner(
                                            place = place,
                                            userPhotoPath = place.photoPaths.firstOrNull() ?: visit.photoPaths.firstOrNull(),
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(12.dp)),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = place.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${place.localizedCategoryLabel()} · ${place.city}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            if (visit.favoriteDishes.isNotEmpty()) {
                                                Text(
                                                    text = visit.favoriteDishes.take(2).joinToString(", "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.secondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            visit.personalScore?.let {
                                                PersonalScoreBadge(score = it, tier = visit.tier)
                                            }
                                            Row {
                                                IconButton(
                                                    onClick = { onMoveRankedVisit(visit.id, true) },
                                                    modifier = Modifier.size(36.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Outlined.ArrowUpward,
                                                        contentDescription = stringResource(R.string.cd_move_up),
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { onMoveRankedVisit(visit.id, false) },
                                                    modifier = Modifier.size(36.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Outlined.ArrowDownward,
                                                        contentDescription = stringResource(R.string.cd_move_down),
                                                        modifier = Modifier.size(18.dp),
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

                1 -> {
                    if (wantToTryPlaces.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Outlined.BookmarkBorder,
                            title = stringResource(R.string.lists_empty_want_title),
                            message = stringResource(R.string.lists_empty_want_msg),
                            actionLabel = stringResource(R.string.lists_discover_spots),
                            onAction = onGoToDiscover,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(wantToTryPlaces, key = { it.id }) { place ->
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
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        PlaceArtworkBanner(
                                            place = place,
                                            userPhotoPath = place.photoPaths.firstOrNull(),
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(12.dp)),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(place.name, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${place.localizedCategoryLabel()} · ${place.locationLabel()}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(
                                                    onClick = { onLogVisit(place.id) },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                ) {
                                                    Text(stringResource(R.string.lists_mark_visited), style = MaterialTheme.typography.labelMedium)
                                                }
                                                TextButton(onClick = { onToggleWantToTry(place.id) }) {
                                                    Text(stringResource(R.string.lists_remove), style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (state.collections.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Outlined.CollectionsBookmark,
                            title = stringResource(R.string.lists_empty_collections_title),
                            message = stringResource(R.string.lists_empty_collections_msg),
                            actionLabel = stringResource(R.string.lists_new_collection),
                            onAction = { showCreateDialog = true },
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.collections, key = { it.id }) { collection ->
                                val memberCount = state.memberships.count { it.collectionId == collection.id }
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { onOpenCollection(collection.id) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = Color(collection.accentColorHex.toInt()),
                                            modifier = Modifier.size(56.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    Icons.Outlined.CollectionsBookmark,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(collection.title, style = MaterialTheme.typography.titleMedium)
                                            if (collection.description.isNotBlank()) {
                                                Text(
                                                    collection.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Text(
                                                pluralStringResource(R.plurals.collection_place_count, memberCount, memberCount),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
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

        if (selectedTab == 2) {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.cd_create_collection))
            }
        }
    }

    if (showCreateDialog) {
        CollectionEditorDialog(
            initialTitle = "",
            initialDescription = "",
            dialogTitle = stringResource(R.string.lists_new_collection),
            confirmLabel = stringResource(R.string.lists_create_btn),
            onDismiss = { showCreateDialog = false },
            onConfirm = { title, desc ->
                onCreateCollection(title, desc, 0xFFC85A32)
                showCreateDialog = false
            },
        )
    }
}

@Composable
fun CollectionDetailScreen(
    collectionId: String,
    state: StarNookUiState,
    onBack: () -> Unit,
    onOpenPlace: (String) -> Unit,
    onGoToDiscover: () -> Unit,
    onRemoveFromCollection: (collectionId: String, placeId: String) -> Unit,
    onRenameCollection: (PlaceCollection, String, String) -> Unit,
    onDeleteCollection: (String) -> Unit,
) {
    val collection = state.collections.firstOrNull { it.id == collectionId }
    if (collection == null) {
        EmptyStateView(
            icon = Icons.Outlined.CollectionsBookmark,
            title = stringResource(R.string.collection_not_found_title),
            message = stringResource(R.string.collection_not_found_msg),
            actionLabel = stringResource(R.string.action_go_back),
            onAction = onBack,
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    val context = LocalContext.current
    val memberIds = remember(state.memberships, collectionId) {
        state.memberships.filter { it.collectionId == collectionId }.map { it.placeId }.toSet()
    }
    val memberPlaces = remember(state.places, memberIds) {
        state.places.filter { it.id in memberIds }
    }

    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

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
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(collection.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (collection.description.isNotBlank()) {
                    Text(
                        collection.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val shareCollectionLabel = stringResource(R.string.cd_share_collection)
            IconButton(
                onClick = {
                    val lines = memberPlaces.mapIndexed { idx, p ->
                        "${idx + 1}. ${p.name} (${p.neighborhood}, ${p.city})"
                    }.joinToString("\n")
                    val text = "${collection.title}\n${collection.description}\n\n$lines\n\nstarnook"
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(Intent.createChooser(intent, shareCollectionLabel))
                },
            ) {
                Icon(Icons.Outlined.Share, contentDescription = shareCollectionLabel)
            }
            IconButton(onClick = { showRenameDialog = true }) {
                Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.cd_edit_collection))
            }
            IconButton(onClick = { showDeleteConfirm = true }) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_collection), tint = MaterialTheme.colorScheme.error)
            }
        }

        if (memberPlaces.isEmpty()) {
            EmptyStateView(
                icon = Icons.Outlined.Explore,
                title = stringResource(R.string.collection_empty_title),
                message = stringResource(R.string.collection_empty_msg),
                actionLabel = stringResource(R.string.collection_browse_places),
                onAction = onGoToDiscover,
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(memberPlaces, key = { it.id }) { place ->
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
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlaceArtworkBanner(
                                place = place,
                                userPhotoPath = placeState.primaryPhotoPath,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(place.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${place.category.localizedName()} · ${place.locationLabel()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            placeState.latestVisit?.personalScore?.let {
                                PersonalScoreBadge(score = it, tier = placeState.latestVisit.tier)
                            }
                            IconButton(onClick = { onRemoveFromCollection(collectionId, place.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_remove_from_collection))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        CollectionEditorDialog(
            initialTitle = collection.title,
            initialDescription = collection.description,
            dialogTitle = stringResource(R.string.collection_edit_title),
            confirmLabel = stringResource(R.string.action_save),
            onDismiss = { showRenameDialog = false },
            onConfirm = { newTitle, newDesc ->
                onRenameCollection(collection, newTitle, newDesc)
                showRenameDialog = false
            },
        )
    }

    if (showDeleteConfirm) {
        ConfirmDestructiveDialog(
            title = stringResource(R.string.collection_delete_title),
            message = stringResource(R.string.collection_delete_msg),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                showDeleteConfirm = false
                onDeleteCollection(collectionId)
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}

@Composable
private fun CollectionEditorDialog(
    initialTitle: String,
    initialDescription: String,
    dialogTitle: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var description by remember { mutableStateOf(initialDescription) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.collection_name_label)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.collection_desc_label)) },
                    minLines = 2,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onConfirm(title, description) },
                enabled = title.isNotBlank(),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
