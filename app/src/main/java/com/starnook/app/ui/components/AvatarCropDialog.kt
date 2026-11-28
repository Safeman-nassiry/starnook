package com.starnook.app.ui.components

import android.graphics.Bitmap
import android.net.Uri
import java.util.Locale
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.starnook.app.R
import kotlinx.coroutines.launch
import kotlin.math.min

@Composable
fun AvatarCropDialog(
    imageUri: Uri,
    onDecodeBitmap: suspend (Uri) -> Bitmap?,
    onCropAndSave: suspend (
        uri: Uri,
        zoom: Float,
        normOffsetX: Float,
        normOffsetY: Float,
        rotationDegrees: Float,
    ) -> String?,
    onResult: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var previewBitmap by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    var zoom by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var rotation by remember { mutableFloatStateOf(0f) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(imageUri) {
        previewBitmap = onDecodeBitmap(imageUri)
    }

    fun computeMaxPan(): Pair<Float, Float> {
        val bmp = previewBitmap ?: return 0f to 0f
        if (boxSize.width <= 0 || boxSize.height <= 0) return 0f to 0f
        val rotated90 = ((rotation.toInt() % 180) != 0)
        val srcW = (if (rotated90) bmp.height else bmp.width).toFloat()
        val srcH = (if (rotated90) bmp.width else bmp.height).toFloat()
        val side = boxSize.width.toFloat()
        val minSrc = min(srcW, srcH)
        val scale = (side / minSrc) * zoom
        val drawnW = srcW * scale
        val drawnH = srcH * scale
        return ((drawnW - side) / 2f).coerceAtLeast(0f) to ((drawnH - side) / 2f).coerceAtLeast(0f)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.avatar_adjust_title), style = MaterialTheme.typography.titleLarge)
                Text(
                    text = stringResource(R.string.avatar_adjust_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black)
                        .onSizeChanged { boxSize = it }
                        .pointerInput(previewBitmap, rotation) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                val nextZoom = (zoom * gestureZoom).coerceIn(1f, 4f)
                                zoom = nextZoom
                                val (maxX, maxY) = computeMaxPan()
                                offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
                                offsetY = (offsetY + pan.y).coerceIn(-maxY, maxY)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = previewBitmap
                    if (bmp == null) {
                        CircularProgressIndicator()
                    } else {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = stringResource(R.string.avatar_crop_preview_cd),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoom
                                    scaleY = zoom
                                    translationX = offsetX
                                    translationY = offsetY
                                    rotationZ = rotation
                                },
                        )

                        // Circular Instagram-style crop overlay scrim
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val holePath = Path().apply {
                                addOval(Rect(Offset.Zero, size))
                            }
                            val outerPath = Path().apply {
                                addRect(Rect(Offset.Zero, size))
                            }
                            val overlay = Path.combine(PathOperation.Difference, outerPath, holePath)
                            drawPath(overlay, color = Color.Black.copy(alpha = 0.58f))
                            drawCircle(
                                color = Color(0xFFE6FBF6),
                                style = Stroke(width = 2.dp.toPx()),
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.avatar_zoom_label, String.format(Locale.getDefault(), "%.1f", zoom)),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.width(66.dp),
                    )
                    Slider(
                        value = zoom,
                        onValueChange = { next ->
                            zoom = next
                            val (maxX, maxY) = computeMaxPan()
                            offsetX = offsetX.coerceIn(-maxX, maxX)
                            offsetY = offsetY.coerceIn(-maxY, maxY)
                        },
                        valueRange = 1f..4f,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            rotation = (rotation + 90f) % 360f
                            offsetX = 0f
                            offsetY = 0f
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Rotate90DegreesCw, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.avatar_rotate))
                    }
                    OutlinedButton(
                        onClick = {
                            zoom = 1f
                            offsetX = 0f
                            offsetY = 0f
                            rotation = 0f
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.avatar_reset))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss, enabled = !isSaving) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = previewBitmap != null && !isSaving,
                        onClick = {
                            isSaving = true
                            scope.launch {
                                val (maxX, maxY) = computeMaxPan()
                                val normX = if (maxX > 1f) (offsetX / maxX).coerceIn(-1f, 1f) else 0f
                                val normY = if (maxY > 1f) (offsetY / maxY).coerceIn(-1f, 1f) else 0f
                                val savedPath = onCropAndSave(imageUri, zoom, normX, normY, rotation)
                                isSaving = false
                                onResult(savedPath)
                            }
                        },
                    ) {
                        Text(if (isSaving) stringResource(R.string.avatar_saving) else stringResource(R.string.avatar_save_photo))
                    }
                }
            }
        }
    }
}
