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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.starnook.app.R
import com.starnook.app.domain.model.RankingTier
import com.starnook.app.domain.ranking.RankingEngine
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.components.PlaceArtworkBanner
import com.starnook.app.ui.i18n.localizedLabel
import com.starnook.app.ui.i18n.localizedName
import com.starnook.app.ui.i18n.localizedSubtitle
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
        listOf(
            "Cozy" to R.string.tag_cozy,
            "Great Coffee" to R.string.tag_great_coffee,
            "Good for Work" to R.string.tag_good_for_work,
            "Date Night" to R.string.tag_date_night,
            "Great Value" to R.string.tag_great_value,
            "Fast Service" to R.string.tag_fast_service,
            "Quiet" to R.string.tag_quiet,
            "Must Order" to R.string.tag_must_order,
        )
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
                        Text(stringResource(R.string.action_back))
                    }
                    Text(
                        text = pluralStringResource(
                            R.plurals.visit_steps_left,
                            activeSession.remainingEstimatedSteps,
                            activeSession.tier.localizedLabel(),
                            activeSession.remainingEstimatedSteps,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.visit_rank_question),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.visit_rank_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ComparisonChoiceCard(
                    title = place.name,
                    subtitle = "${place.category.localizedName()} · ${place.city}",
                    badge = stringResource(R.string.visit_new_badge),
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
                    subtitle = "${candidatePlace.category.localizedName()} · ${candidatePlace.city}",
                    badge = candidateVisit.personalScore?.let { "$it/10" } ?: stringResource(R.string.visit_ranked_badge),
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
                    Text(stringResource(R.string.visit_too_close))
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
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
            Column {
                Text(
                    text = if (existingVisit == null) stringResource(R.string.visit_log_title) else stringResource(R.string.visit_edit_title),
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
            Text(stringResource(R.string.visit_how_was_it), style = MaterialTheme.typography.titleMedium)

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
                                text = tier.localizedLabel(),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = tier.localizedSubtitle(),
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
                    label = { Text(stringResource(R.string.visit_skip_ranking)) },
                )
            }

            OutlinedTextField(
                value = dishesText,
                onValueChange = { dishesText = it },
                label = { Text(stringResource(R.string.visit_dishes_label)) },
                placeholder = { Text(stringResource(R.string.visit_dishes_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )

            Column {
                Text(stringResource(R.string.visit_tags_label), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    quickTags.forEach { (tag, labelRes) ->
                        FilterChip(
                            selected = tag in selectedTags,
                            onClick = {
                                selectedTags = if (tag in selectedTags) selectedTags - tag else selectedTags + tag
                            },
                            label = { Text(stringResource(labelRes)) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = privateNote,
                onValueChange = { privateNote = it },
                label = { Text(stringResource(R.string.visit_private_note_label)) },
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
                    Text(stringResource(R.string.visit_photos_count, photoPaths.size), style = MaterialTheme.typography.titleSmall)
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
                        Text(stringResource(R.string.visit_add_photo))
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
                                        contentDescription = stringResource(R.string.cd_visit_photo),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    IconButton(
                                        onClick = { photoPaths = photoPaths - path },
                                        modifier = Modifier.align(Alignment.TopEnd),
                                    ) {
                                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_remove_photo))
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
