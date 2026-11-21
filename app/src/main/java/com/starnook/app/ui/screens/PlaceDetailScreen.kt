package com.starnook.app.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.starnook.app.domain.model.Place
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.components.ConfirmDestructiveDialog
import com.starnook.app.ui.components.EmptyStateView
import com.starnook.app.ui.components.PersonalScoreBadge
import com.starnook.app.ui.components.PlaceArtworkBanner
import com.starnook.app.ui.components.PlaceDiscoveryCard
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
    onAddComment: (placeId: String, body: String) -> Unit,
    onDeleteComment: (commentId: String) -> Unit,
    onOpenPlace: (String) -> Unit,
) {
    val place = state.placesById[placeId]
    if (place == null) {
        EmptyStateView(
            icon = Icons.Outlined.Place,
            title = "Place unavailable",
            message = "This place could not be found locally.",
            actionLabel = "Go back",
            onAction = onBack,
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    val context = LocalContext.current
    val placeState = state.stateFor(place)
    val visits = remember(state.visits, placeId) {
        state.visits.filter { it.placeId == placeId }.sortedByDescending { it.visitedAtEpochMs }
    }
    val placeComments = remember(state.comments, placeId) {
        state.comments.filter { it.placeId == placeId }
    }
    val related = remember(state.places, place) {
        state.places
            .filter { it.id != place.id && (it.city == place.city || it.category == place.category) }
            .take(6)
    }

    var showCollectionSheet by remember { mutableStateOf(false) }
    var visitPendingDelete by remember { mutableStateOf<String?>(null) }
    var commentPendingDelete by remember { mutableStateOf<String?>(null) }
    var commentDraft by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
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
                                contentDescription = "Back",
                                tint = Color.White,
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                    ) {
                        IconButton(
                            onClick = {
                                val scoreLine = placeState.latestVisit?.personalScore?.let {
                                    " — My Personal Score: $it/10"
                                }.orEmpty()
                                val shareText = "${place.name} (${place.category.displayName} in ${place.city})$scoreLine\nShared from StarNook"
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share place"))
                            },
                        ) {
                            Icon(
                                Icons.Outlined.Share,
                                contentDescription = "Share place",
                                tint = Color.White,
                            )
                        }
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
                            text = "${place.category.displayName} · ${place.locationLabel()} · ${place.priceTier.symbol}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
                        text = "${place.source.badgeLabel} · ${place.source.attributionText}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { onLogOrEditVisit(place.id, null) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (visits.isEmpty()) "Mark Visited & Rank" else "Log Another Visit")
                    }
                    OutlinedButton(
                        onClick = { onToggleWantToTry(place.id) },
                    ) {
                        Icon(
                            imageVector = if (placeState.isWantToTry) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = null,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (placeState.isWantToTry) "Saved" else "Want to Try")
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
                            "Add to Collection"
                        } else {
                            "In ${placeState.collectionIds.size} Collection(s)"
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
                    Text("Photos", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(place.photoPaths) { path ->
                            if (File(path).exists()) {
                                AsyncImage(
                                    model = File(path),
                                    contentDescription = place.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(110.dp)
                                        .clip(RoundedCornerShape(14.dp)),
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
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
                        text = "Your Visits (${visits.size})",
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
                                        text = "${visit.tier.label} · Personal Score",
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
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit visit")
                                }
                                IconButton(onClick = { visitPendingDelete = visit.id }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete visit",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }

                        if (visit.favoriteDishes.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Ordered: ${visit.favoriteDishes.joinToString(", ")}",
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
                                        contentDescription = "Private note",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Private note · only on this device",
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
                                            contentDescription = "Visit photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(96.dp)
                                                .clip(RoundedCornerShape(12.dp)),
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
                        text = "Comments (${placeComments.size})",
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Saved locally on this device",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = commentDraft,
                        onValueChange = { commentDraft = it },
                        placeholder = { Text("Add a comment or tip about this place...") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            if (commentDraft.isNotBlank()) {
                                onAddComment(place.id, commentDraft)
                                commentDraft = ""
                            }
                        },
                        enabled = commentDraft.isNotBlank(),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Post comment",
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

        items(placeComments, key = { it.id }) { comment ->
            val commentDate = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(Date(comment.createdAtEpochMs))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 5.dp),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = comment.authorName.take(1).uppercase(),
                                style = MaterialTheme.typography.titleSmall,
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
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = commentDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { commentPendingDelete = comment.id }) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete comment",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (related.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    Text(
                        text = "More around ${place.city}",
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

    if (showCollectionSheet) {
        ModalBottomSheet(onDismissRequest = { showCollectionSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text("Save to Collection", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                if (state.collections.isEmpty()) {
                    Text(
                        "No collections yet. Create your first one below.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            onCreateCollection("Favorites in ${place.city}", "Places worth revisiting", 0xFFC85A32)
                        },
                    ) {
                        Text("Create \"Favorites in ${place.city}\"")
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
                    Text("Done")
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    visitPendingDelete?.let { id ->
        ConfirmDestructiveDialog(
            title = "Delete visit?",
            message = "This removes your visit log, private note, and ranking for this spot.",
            confirmLabel = "Delete",
            onConfirm = {
                visitPendingDelete = null
                onDeleteVisit(id)
            },
            onDismiss = { visitPendingDelete = null },
        )
    }

    commentPendingDelete?.let { id ->
        ConfirmDestructiveDialog(
            title = "Delete comment?",
            message = "This permanently removes your comment from this place.",
            confirmLabel = "Delete",
            onConfirm = {
                commentPendingDelete = null
                onDeleteComment(id)
            },
            onDismiss = { commentPendingDelete = null },
        )
    }
}
