package com.starnook.app.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.starnook.app.R
import com.starnook.app.core.StoryCardTheme
import com.starnook.app.core.StoryShareCardRenderer
import com.starnook.app.ui.theme.BrandEmerald
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Interactive Story Card Studio bottom sheet:
 * Lets users preview their 9:16 editorial Story card live, switch between 6 modern café/restaurant
 * themes (Nocturne, Sunlit, Atelier, Daylight, Botanical, Polaroid), choose any photo from the
 * venue's gallery or their own phone gallery (or Minimal gradient), and export crisp 1080×1920 PNGs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryShareCustomizerSheet(
    galleryPhotos: List<String>,
    initialTheme: StoryCardTheme = StoryCardTheme.NOCTURNE,
    shareText: String,
    chooserTitle: String,
    renderPreview: suspend (StoryCardTheme, String?) -> Bitmap?,
    renderFullCard: suspend (StoryCardTheme, String?) -> File?,
    onShared: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedTheme by remember { mutableStateOf(initialTheme) }
    var devicePhotoSources by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedPhoto by remember(galleryPhotos) {
        mutableStateOf(galleryPhotos.firstOrNull())
    }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRenderingPreview by remember { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }

    val allPhotos = remember(galleryPhotos, devicePhotoSources) {
        (devicePhotoSources + galleryPhotos).distinct()
    }

    val devicePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val uriString = uri.toString()
            if (uriString !in devicePhotoSources) {
                devicePhotoSources = listOf(uriString) + devicePhotoSources
            }
            selectedPhoto = uriString
        }
    }

    LaunchedEffect(selectedTheme, selectedPhoto) {
        isRenderingPreview = true
        val rendered = withContext(Dispatchers.IO) {
            runCatching { renderPreview(selectedTheme, selectedPhoto) }.getOrNull()
        }
        val old = previewBitmap
        previewBitmap = rendered
        if (old != null && old !== rendered && !old.isRecycled) {
            old.recycle()
        }
        isRenderingPreview = false
    }

    DisposableEffect(Unit) {
        onDispose {
            previewBitmap?.let { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
            previewBitmap = null
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 20.dp),
        ) {
            // Header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.story_studio_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.cd_close),
                    )
                }
            }

            // Live 9:16 Story Preview Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 10.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    color = Color(selectedTheme.previewBgHex),
                    modifier = Modifier
                        .height(340.dp)
                        .aspectRatio(9f / 16f),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        val bmp = previewBitmap
                        if (bmp != null && !bmp.isRecycled) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = stringResource(R.string.story_studio_title),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        if (isRenderingPreview) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(30.dp),
                                    strokeWidth = 2.5.dp,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // 1. Editorial Theme Selector
            Text(
                text = stringResource(R.string.story_studio_themes),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(StoryCardTheme.entries, key = { it.name }) { theme ->
                    val isSelected = theme == selectedTheme
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) {
                            BrandEmerald.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) BrandEmerald else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                        ),
                        modifier = Modifier.clickable { selectedTheme = theme },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(theme.previewBgHex))
                                    .border(1.5.dp, Color(theme.previewAccentHex), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = Color(theme.previewInkHex),
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                            Text(
                                text = theme.displayTitle,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // 2. Venue Gallery & Device Photo Picker
            Text(
                text = stringResource(R.string.story_studio_photos),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Pick from user's own device gallery
                item(key = "pick_device_photo") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .size(width = 72.dp, height = 84.dp)
                            .clickable {
                                devicePhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(6.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddPhotoAlternate,
                                contentDescription = stringResource(R.string.story_studio_pick_device),
                                tint = BrandEmerald,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.story_studio_pick_device),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Minimal (gradient backdrop only, no photo)
                item(key = "no_photo") {
                    val isMinimalSelected = selectedPhoto == null
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(selectedTheme.previewBgHex),
                        border = BorderStroke(
                            width = if (isMinimalSelected) 2.5.dp else 1.dp,
                            color = if (isMinimalSelected) BrandEmerald else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        ),
                        modifier = Modifier
                            .size(width = 72.dp, height = 84.dp)
                            .clickable { selectedPhoto = null },
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(6.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = stringResource(R.string.story_studio_no_photo),
                                tint = Color(selectedTheme.previewInkHex),
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.story_studio_no_photo),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(selectedTheme.previewInkHex),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Every venue gallery photo & user visit photo
                items(allPhotos, key = { it }) { photoPath ->
                    val isPhotoSelected = selectedPhoto == photoPath
                    val isRemoteOrContent = photoPath.startsWith("https://", ignoreCase = true) ||
                        photoPath.startsWith("http://", ignoreCase = true) ||
                        photoPath.startsWith("content://", ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(width = 72.dp, height = 84.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = if (isPhotoSelected) 2.5.dp else 1.dp,
                                color = if (isPhotoSelected) BrandEmerald else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable { selectedPhoto = photoPath },
                    ) {
                        AsyncImage(
                            model = if (isRemoteOrContent) photoPath else File(photoPath),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (isPhotoSelected) {
                            Surface(
                                shape = CircleShape,
                                color = BrandEmerald,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(5.dp)
                                    .size(20.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // 3. Action Buttons (Share HD 1080×1920 Story Card OR Text Link Only)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        StoryShareCardRenderer.shareStoryCard(
                            context = context,
                            imageFile = null,
                            shareText = shareText,
                            chooserTitle = chooserTitle,
                        )
                        onShared()
                        onDismiss()
                    },
                    enabled = !isExporting,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(50.dp),
                ) {
                    Text(stringResource(R.string.story_studio_share_text))
                }

                Button(
                    onClick = {
                        if (isExporting) return@Button
                        isExporting = true
                        scope.launch {
                            val file = withContext(Dispatchers.IO) {
                                runCatching { renderFullCard(selectedTheme, selectedPhoto) }.getOrNull()
                            }
                            isExporting = false
                            StoryShareCardRenderer.shareStoryCard(
                                context = context,
                                imageFile = file,
                                shareText = shareText,
                                chooserTitle = chooserTitle,
                            )
                            onShared()
                            onDismiss()
                        }
                    },
                    enabled = !isExporting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandEmerald,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.story_studio_share_card),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
