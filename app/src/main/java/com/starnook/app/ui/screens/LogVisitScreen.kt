package com.starnook.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.starnook.app.domain.model.RankingTier
import com.starnook.app.domain.ranking.RankingEngine
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.components.PlaceArtworkBanner
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogVisitScreen(
    placeId: String,
    existingVisitId: String?,
    state: StarNookUiState,
    onImportPhoto: suspend (android.net.Uri) -> String?,
    onSave: (
        existingVisitId: String?,
        placeId: String,
        visitedAtEpochMs: Long,
        tier: RankingTier?,
        insertionIndexInTier: Int?,
        favoriteDishes: List<String>,
        tags: List<String>,
        privateNote: String,
        photoPaths: List<String>,
        companions: String,
    ) -> Unit,
    onBack: () -> Unit,
) {
    val place = state.placesById[placeId] ?: return
    val existingVisit = existingVisitId?.let { id -> state.visits.firstOrNull { it.id == id } }
    val scope = rememberCoroutineScope()

    var selectedTier by remember { mutableStateOf(existingVisit?.tier) }
    var skipRanking by remember { mutableStateOf(existingVisit != null && existingVisit.tier == null) }
    var dishesText by remember { mutableStateOf(existingVisit?.favoriteDishes?.joinToString(", ") ?: "") }
    var selectedTags by remember { mutableStateOf(existingVisit?.tags?.toSet() ?: emptySet()) }
    var privateNote by remember { mutableStateOf(existingVisit?.privateNote ?: "") }
    var companions by remember { mutableStateOf(existingVisit?.companions ?: "") }
    var photoPaths by remember { mutableStateOf(existingVisit?.photoPaths ?: emptyList()) }
    var comparisonSession by remember { mutableStateOf<RankingEngine.ComparisonSession?>(null) }

    val quickTags = remember {
        listOf("Cozy", "Great Coffee", "Good for Work", "Date Night", "Great Value", "Fast Service", "Quiet", "Must Order")
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val compressedPath = onImportPhoto(uri)
                if (compressedPath != null) {
                    photoPaths = (photoPaths + compressedPath).take(5)
                }
            }
        }
    }

    // Step 2: Head-to-head comparative ranking modal flow
    val activeSession = comparisonSession
    if (activeSession != null && !activeSession.isComplete) {
        val candidateVisit = state.visits.firstOrNull { it.id == activeSession.currentCandidateVisitId }
        val candidatePlace = candidateVisit?.let { state.placesById[it.placeId] }

        if (candidatePlace == null) {
            androidx.compose.runtime.LaunchedEffect(activeSession) {
                val next = RankingEngine.applyChoice(
                    activeSession,
                    RankingEngine.ComparisonChoice.PREFER_NEW,
                )
                if (next.isComplete) {
                    onSave(
                        existingVisitId,
                        placeId,
                        existingVisit?.visitedAtEpochMs ?: System.currentTimeMillis(),
                        activeSession.tier,
                        next.insertionIndex,
                        dishesText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                        selectedTags.toList(),
                        privateNote,
                        photoPaths,
                        companions,
                    )
                } else {
                    comparisonSession = next
                }
            }
            return
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { comparisonSession = null }) {
                        Text("Back")
                    }
                    Text(
                        text = "${activeSession.tier.label} · ~${activeSession.remainingEstimatedSteps} step(s) left",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Which did you enjoy more?",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Comparing with places you already ranked builds your honest 0–10 Personal Score.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ComparisonChoiceCard(
                    title = place.name,
                    subtitle = "${place.category.displayName} · ${place.city}",
                    badge = "New",
                    accentHex = place.accentColorHex,
                    onClick = {
                        val next = RankingEngine.applyChoice(
                            activeSession,
                            RankingEngine.ComparisonChoice.PREFER_NEW,
                        )
                        if (next.isComplete) {
                            onSave(
                                existingVisitId,
                                placeId,
                                existingVisit?.visitedAtEpochMs ?: System.currentTimeMillis(),
                                activeSession.tier,
                                next.insertionIndex,
                                dishesText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                selectedTags.toList(),
                                privateNote,
                                photoPaths,
                                companions,
                            )
                        } else {
                            comparisonSession = next
                        }
                    },
                )

                ComparisonChoiceCard(
                    title = candidatePlace.name,
                    subtitle = "${candidatePlace.category.displayName} · ${candidatePlace.city}",
                    badge = candidateVisit.personalScore?.let { "$it/10" } ?: "Ranked",
                    accentHex = candidatePlace.accentColorHex,
                    onClick = {
                        val next = RankingEngine.applyChoice(
                            activeSession,
                            RankingEngine.ComparisonChoice.PREFER_EXISTING,
                        )
                        if (next.isComplete) {
                            onSave(
                                existingVisitId,
                                placeId,
                                existingVisit?.visitedAtEpochMs ?: System.currentTimeMillis(),
                                activeSession.tier,
                                next.insertionIndex,
                                dishesText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                selectedTags.toList(),
                                privateNote,
                                photoPaths,
                                companions,
                            )
                        } else {
                            comparisonSession = next
                        }
                    },
                )

                OutlinedButton(
                    onClick = {
                        val next = RankingEngine.applyChoice(
                            activeSession,
                            RankingEngine.ComparisonChoice.ABOUT_THE_SAME,
                        )
                        onSave(
                            existingVisitId,
                            placeId,
                            existingVisit?.visitedAtEpochMs ?: System.currentTimeMillis(),
                            activeSession.tier,
                            next.insertionIndex,
                            dishesText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                            selectedTags.toList(),
                            privateNote,
                            photoPaths,
                            companions,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Too close to call")
                }
            }

            Spacer(Modifier.height(12.dp))
        }
        return
    }

    // Step 1: Visit details + Sentiment tier selection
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
            Column {
                Text(
                    text = if (existingVisit == null) "Log Visit" else "Edit Visit",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("How was it?", style = MaterialTheme.typography.titleMedium)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RankingTier.entries.forEach { tier ->
                    val selected = !skipRanking && selectedTier == tier
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                skipRanking = false
                                selectedTier = tier
                            },
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = tier.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = tier.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                FilterChip(
                    selected = skipRanking,
                    onClick = {
                        skipRanking = !skipRanking
                        if (skipRanking) selectedTier = null
                    },
                    label = { Text("Just log visit without ranking") },
                )
            }

            OutlinedTextField(
                value = dishesText,
                onValueChange = { dishesText = it },
                label = { Text("Favorite dishes or drinks (comma-separated)") },
                placeholder = { Text("e.g., Cortado, Pistachio Croissant") },
                modifier = Modifier.fillMaxWidth(),
            )

            Column {
                Text("Tags", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    quickTags.forEach { tag ->
                        FilterChip(
                            selected = tag in selectedTags,
                            onClick = {
                                selectedTags = if (tag in selectedTags) selectedTags - tag else selectedTags + tag
                            },
                            label = { Text(tag) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = privateNote,
                onValueChange = { privateNote = it },
                label = { Text("Private note (stays only on this device)") },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Photos (${photoPaths.size}/5)", style = MaterialTheme.typography.titleSmall)
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        enabled = photoPaths.size < 5,
                    ) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add photo")
                    }
                }
                if (photoPaths.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(photoPaths) { path ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(84.dp),
                            ) {
                                androidx.compose.foundation.layout.Box {
                                    AsyncImage(
                                        model = File(path),
                                        contentDescription = "Selected visit photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    IconButton(
                                        onClick = { photoPaths = photoPaths - path },
                                        modifier = Modifier.align(Alignment.TopEnd),
                                    ) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Remove photo")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = {
                val dishes = dishesText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val tier = if (skipRanking) null else (selectedTier ?: RankingTier.GOOD)
                if (tier == null) {
                    onSave(
                        existingVisitId,
                        placeId,
                        existingVisit?.visitedAtEpochMs ?: System.currentTimeMillis(),
                        null,
                        null,
                        dishes,
                        selectedTags.toList(),
                        privateNote,
                        photoPaths,
                        companions,
                    )
                } else {
                    val session = RankingEngine.startSession(
                        tier = tier,
                        existingVisitsInTier = state.visits.filter { it.placeId in state.placesById },
                        excludingVisitId = existingVisitId,
                    )
                    if (session.isComplete) {
                        onSave(
                            existingVisitId,
                            placeId,
                            existingVisit?.visitedAtEpochMs ?: System.currentTimeMillis(),
                            tier,
                            session.insertionIndex,
                            dishes,
                            selectedTags.toList(),
                            privateNote,
                            photoPaths,
                            companions,
                        )
                    } else {
                        comparisonSession = session
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text(
                if (skipRanking) "Save Visit" else "Continue to Rank",
            )
        }
    }
}

@Composable
private fun ComparisonChoiceCard(
    title: String,
    subtitle: String,
    badge: String,
    accentHex: Long,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = androidx.compose.ui.graphics.Color(accentHex.toInt()),
                modifier = Modifier.size(56.dp),
            ) {}
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}
