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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.starnook.app.domain.model.PlaceCollection
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.components.ConfirmDestructiveDialog
import com.starnook.app.ui.components.EmptyStateView
import com.starnook.app.ui.components.PersonalScoreBadge
import com.starnook.app.ui.components.PlaceArtworkBanner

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
                Text("Your Lists", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(10.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val tabs = listOf(
                        "Visited (${state.rankedVisits.size})",
                        "Want to Try (${wantToTryPlaces.size})",
                        "Collections (${state.collections.size})",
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
                            title = "No ranked visits yet",
                            message = "Log places you've been and compare them head-to-head to build your personal leaderboard.",
                            actionLabel = "Explore places",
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
                                                text = "${place.category.displayName} · ${place.city}",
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
                                                        contentDescription = "Move up",
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { onMoveRankedVisit(visit.id, false) },
                                                    modifier = Modifier.size(36.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Outlined.ArrowDownward,
                                                        contentDescription = "Move down",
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
                            title = "Your Want to Try list is empty",
                            message = "Bookmark cafés, bakeries, and restaurants you hear about so you never forget them.",
                            actionLabel = "Discover spots",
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
                                                "${place.category.displayName} · ${place.locationLabel()}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(
                                                    onClick = { onLogVisit(place.id) },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                ) {
                                                    Text("Mark Visited", style = MaterialTheme.typography.labelMedium)
                                                }
                                                TextButton(onClick = { onToggleWantToTry(place.id) }) {
                                                    Text("Remove", style = MaterialTheme.typography.labelMedium)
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
                            title = "Create your first collection",
                            message = "Group spots by vibe, neighborhood, or trip—like \"Casablanca Espresso\" or \"Weekend Brunch\".",
                            actionLabel = "New Collection",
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
                                                "$memberCount place(s)",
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
                Icon(Icons.Outlined.Add, contentDescription = "Create collection")
            }
        }
    }

    if (showCreateDialog) {
        CollectionEditorDialog(
            initialTitle = "",
            initialDescription = "",
            dialogTitle = "New Collection",
            confirmLabel = "Create",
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
            title = "Collection not found",
            message = "This collection may have been deleted.",
            actionLabel = "Go back",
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
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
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
            IconButton(
                onClick = {
                    val lines = memberPlaces.mapIndexed { idx, p ->
                        "${idx + 1}. ${p.name} (${p.neighborhood}, ${p.city})"
                    }.joinToString("\n")
                    val text = "${collection.title}\n${collection.description}\n\n$lines\n\nCurated on StarNook"
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share collection"))
                },
            ) {
                Icon(Icons.Outlined.Share, contentDescription = "Share collection")
            }
            IconButton(onClick = { showRenameDialog = true }) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit collection")
            }
            IconButton(onClick = { showDeleteConfirm = true }) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete collection", tint = MaterialTheme.colorScheme.error)
            }
        }

        if (memberPlaces.isEmpty()) {
            EmptyStateView(
                icon = Icons.Outlined.Explore,
                title = "No places in this collection yet",
                message = "Open any place and tap \"Add to Collection\" to build this list.",
                actionLabel = "Browse places",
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
                                    "${place.category.displayName} · ${place.locationLabel()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            placeState.latestVisit?.personalScore?.let {
                                PersonalScoreBadge(score = it, tier = placeState.latestVisit.tier)
                            }
                            IconButton(onClick = { onRemoveFromCollection(collectionId, place.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove from collection")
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
            dialogTitle = "Edit Collection",
            confirmLabel = "Save",
            onDismiss = { showRenameDialog = false },
            onConfirm = { newTitle, newDesc ->
                onRenameCollection(collection, newTitle, newDesc)
                showRenameDialog = false
            },
        )
    }

    if (showDeleteConfirm) {
        ConfirmDestructiveDialog(
            title = "Delete collection?",
            message = "Places themselves remain in your tracker, only this collection list is removed.",
            confirmLabel = "Delete",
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
                    label = { Text("Collection name") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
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
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
