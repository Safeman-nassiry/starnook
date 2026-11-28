package com.starnook.app.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.starnook.app.R
import com.starnook.app.data.seed.SeedDataLoader
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.UserPreferences
import com.starnook.app.ui.theme.BrandEmerald
import java.io.File

/**
 * Instagram-inspired one-time profile completion prompt shown right after a user's
 * first account sign-in — lets them add a profile photo, refine their name/username,
 * and write a short bio, or skip for later.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileSetupPromptSheet(
    preferences: UserPreferences,
    onDecodeAvatarPreview: suspend (Uri) -> Bitmap?,
    onCropAndSaveAvatar: suspend (Uri, Float, Float, Float, Float) -> String?,
    onSaveProfile: (
        displayName: String,
        handle: String,
        bio: String,
        homeCity: String,
        categories: Set<PlaceCategory>,
        avatarPath: String?,
    ) -> Unit,
    onSkip: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var displayName by remember(preferences.displayName) { mutableStateOf(preferences.displayName) }
    var handle by remember(preferences.handle) { mutableStateOf(preferences.handle.removePrefix("@")) }
    var bio by remember(preferences.bio) { mutableStateOf("") }
    var homeCity by remember(preferences.homeCity) { mutableStateOf(preferences.homeCity) }
    var avatarPath by remember(preferences.avatarPath) { mutableStateOf(preferences.avatarPath) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) pendingCropUri = uri
    }

    ModalBottomSheet(
        onDismissRequest = onSkip,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.profile_setup_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                TextButton(onClick = onSkip) {
                    Text(
                        text = stringResource(R.string.profile_setup_not_now),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.profile_setup_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(20.dp))

            // Instagram-style centered circular avatar picker with camera badge
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clickable {
                        avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(2.dp, BrandEmerald, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!avatarPath.isNullOrBlank() && File(avatarPath!!).exists()) {
                        AsyncImage(
                            model = File(avatarPath!!),
                            contentDescription = stringResource(R.string.auth_selected_avatar_cd),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(42.dp),
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = BrandEmerald,
                    modifier = Modifier
                        .size(30.dp)
                        .align(Alignment.BottomEnd),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.CameraAlt,
                            contentDescription = stringResource(R.string.profile_setup_add_photo),
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = if (avatarPath == null) {
                    stringResource(R.string.profile_setup_add_photo)
                } else {
                    stringResource(R.string.auth_change_photo)
                },
                style = MaterialTheme.typography.labelLarge,
                color = BrandEmerald,
                textAlign = TextAlign.Center,
                modifier = Modifier.clickable {
                    avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
            )

            Spacer(Modifier.height(20.dp))

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text(stringResource(R.string.profile_field_name)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = handle,
                onValueChange = { handle = it.lowercase().replace(Regex("[^a-z0-9._]"), "").take(24) },
                label = { Text(stringResource(R.string.auth_username_label)) },
                prefix = { Text("@") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(160) },
                label = { Text(stringResource(R.string.profile_field_bio)) },
                placeholder = { Text(stringResource(R.string.profile_setup_bio_hint)) },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.onboarding_home_city),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SeedDataLoader.moroccoCities.forEach { city ->
                    FilterChip(
                        selected = homeCity.equals(city.name, ignoreCase = true),
                        onClick = { homeCity = city.name },
                        label = { Text(city.name) },
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            Button(
                onClick = {
                    val cats = preferences.preferredCategories.ifEmpty {
                        setOf(PlaceCategory.CAFE, PlaceCategory.RESTAURANT)
                    }
                    onSaveProfile(
                        displayName.trim().ifEmpty { preferences.displayName },
                        "@${handle.trim().ifEmpty { preferences.handle.removePrefix("@") }}",
                        bio.trim().ifEmpty { preferences.bio },
                        homeCity,
                        cats,
                        avatarPath,
                    )
                },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.background,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(
                    text = stringResource(R.string.profile_setup_save_btn),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }

    pendingCropUri?.let { uri ->
        AvatarCropDialog(
            imageUri = uri,
            onDecodeBitmap = onDecodeAvatarPreview,
            onCropAndSave = onCropAndSaveAvatar,
            onResult = { cropped ->
                pendingCropUri = null
                if (!cropped.isNullOrBlank()) {
                    avatarPath = cropped
                }
            },
            onDismiss = { pendingCropUri = null },
        )
    }
}
