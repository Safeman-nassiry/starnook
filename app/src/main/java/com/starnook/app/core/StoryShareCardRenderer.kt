package com.starnook.app.core

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.starnook.app.domain.model.Place
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Generates crisp 1080×1920 PNG Story cards (Instagram Stories, WhatsApp Status, Messages)
 * for places and personal Taste Profiles, stored in `cacheDir/exports/` via FileProvider.
 */
object StoryShareCardRenderer {

    const val STORY_WIDTH = 1080
    const val STORY_HEIGHT = 1920

    private val BG_DARK_TOP = Color.parseColor("#051310")
    private val BG_EMERALD_MID = Color.parseColor("#0C4137")
    private val BG_DARK_BOTTOM = Color.parseColor("#090F0E")
    private val ACCENT_MINT = Color.parseColor("#06D6A0")
    private val ACCENT_GOLD = Color.parseColor("#F59E0B")
    private val CARD_FILL = Color.parseColor("#11211E")
    private val CARD_STROKE = Color.parseColor("#24594E")
    private val TEXT_PRIMARY = Color.parseColor("#F8FAFC")
    private val TEXT_MUTED = Color.parseColor("#A7F3D0")
    private val TEXT_SECONDARY = Color.parseColor("#CBD5E1")

    fun renderPlaceStoryCard(
        context: Context,
        place: Place,
        categoryLabel: String,
        personalScore: Double?,
        highlightDishes: List<String> = emptyList(),
        localPhotoPath: String? = null,
    ): File = renderPlaceStoryCard(
        exportsDir = File(context.cacheDir, "exports"),
        place = place,
        categoryLabel = categoryLabel,
        personalScore = personalScore,
        highlightDishes = highlightDishes,
        localPhotoPath = localPhotoPath,
    )

    fun renderPlaceStoryCard(
        exportsDir: File,
        place: Place,
        categoryLabel: String,
        personalScore: Double?,
        highlightDishes: List<String> = emptyList(),
        localPhotoPath: String? = null,
    ): File {
        val bitmap = Bitmap.createBitmap(STORY_WIDTH, STORY_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        drawStoryBackdrop(canvas)
        drawBrandHeader(canvas, pillLabel = categoryLabel.uppercase(Locale.getDefault()))

        val cardRect = RectF(72f, 250f, STORY_WIDTH - 72f, STORY_HEIGHT - 230f)
        drawRoundedPanel(canvas, cardRect, 44f, CARD_FILL, CARD_STROKE)

        val heroRect = RectF(cardRect.left + 32f, cardRect.top + 32f, cardRect.right - 32f, cardRect.top + 700f)
        val decodedHero = decodeLocalBitmap(localPhotoPath, heroRect.width().toInt(), heroRect.height().toInt())
        if (decodedHero != null) {
            drawCenterCroppedBitmap(canvas, decodedHero, heroRect, 32f)
            decodedHero.recycle()
        } else {
            drawGeometricHero(canvas, heroRect, place.city, categoryLabel)
        }

        // Score pill overlapping bottom-right of hero image
        val scoreText = when {
            personalScore != null -> "${String.format(Locale.US, "%.1f", personalScore)} / 10"
            place.communityRating != null -> "★ ${String.format(Locale.US, "%.1f", place.communityRating)}"
            else -> "STARNOOK PICK"
        }
        val scoreBg = if (personalScore != null) ACCENT_MINT else ACCENT_GOLD
        val scoreFg = Color.parseColor("#05201A")
        drawPill(canvas, scoreText, heroRect.left + 28f, heroRect.bottom - 94f, scoreBg, scoreFg, 40f, 36f)

        // Place title with StaticLayout (supports Arabic RTL & multi-line wrapping)
        val titleTop = heroRect.bottom + 54f
        val contentWidth = (cardRect.width() - 88f).toInt()
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_PRIMARY
            textSize = 62f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titleLayout = StaticLayout.Builder
            .obtain(place.name, 0, place.name.length, titlePaint, contentWidth)
            .setMaxLines(2)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .build()
        canvas.save()
        canvas.translate(cardRect.left + 44f, titleTop)
        titleLayout.draw(canvas)
        canvas.restore()

        val locTop = titleTop + titleLayout.height + 24f
        val locationLabel = place.locationLabel().ifBlank { place.city }
        val locPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val subLine = "$categoryLabel · $locationLabel"
        val locLayout = StaticLayout.Builder
            .obtain(subLine, 0, subLine.length, locPaint, contentWidth)
            .setMaxLines(2)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .build()
        canvas.save()
        canvas.translate(cardRect.left + 44f, locTop)
        locLayout.draw(canvas)
        canvas.restore()

        // Optional snippet
        val snippetText = place.description.trim().replace(Regex("\\s+"), " ").take(140)
        var nextY = locTop + locLayout.height + 34f
        if (snippetText.isNotBlank()) {
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_SECONDARY
                textSize = 32f
            }
            val bodyLayout = StaticLayout.Builder
                .obtain(snippetText, 0, snippetText.length, bodyPaint, contentWidth)
                .setMaxLines(3)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
            canvas.save()
            canvas.translate(cardRect.left + 44f, nextY)
            bodyLayout.draw(canvas)
            canvas.restore()
            nextY += bodyLayout.height + 40f
        }

        // Up to 3 dish or tag chips
        val chips = (highlightDishes + place.tags)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(3)
        var chipX = cardRect.left + 44f
        val chipBg = Color.parseColor("#183831")
        for (chip in chips) {
            val chipLabel = if (chip.length > 20) "${chip.take(19)}…" else chip
            val chipWidth = measurePillWidth(chipLabel, 28f, 28f)
            if (chipX + chipWidth > cardRect.right - 44f) break
            drawPill(canvas, chipLabel, chipX, nextY, chipBg, TEXT_MUTED, 28f, 22f)
            chipX += chipWidth + 16f
        }

        drawBrandFooter(canvas, "starnook · Global Café & Dining")
        return savePng(exportsDir, "starnook_place_story_${System.currentTimeMillis()}.png", bitmap)
    }

    fun renderTasteProfileStoryCard(
        context: Context,
        displayName: String,
        handle: String,
        visitedCount: Int,
        favoritesCount: Int,
        topCity: String?,
        topRankedSpots: List<Triple<String, String, Double>>,
    ): File = renderTasteProfileStoryCard(
        exportsDir = File(context.cacheDir, "exports"),
        displayName = displayName,
        handle = handle,
        visitedCount = visitedCount,
        favoritesCount = favoritesCount,
        topCity = topCity,
        topRankedSpots = topRankedSpots,
    )

    fun renderTasteProfileStoryCard(
        exportsDir: File,
        displayName: String,
        handle: String,
        visitedCount: Int,
        favoritesCount: Int,
        topCity: String?,
        topRankedSpots: List<Triple<String, String, Double>>,
    ): File {
        val bitmap = Bitmap.createBitmap(STORY_WIDTH, STORY_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        drawStoryBackdrop(canvas)
        drawBrandHeader(canvas, pillLabel = "TASTE CARD")

        val cardRect = RectF(72f, 250f, STORY_WIDTH - 72f, STORY_HEIGHT - 230f)
        drawRoundedPanel(canvas, cardRect, 44f, CARD_FILL, CARD_STROKE)

        val contentWidth = (cardRect.width() - 88f).toInt()
        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_PRIMARY
            textSize = 62f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cleanName = displayName.ifBlank { "StarNook Explorer" }
        val nameLayout = StaticLayout.Builder
            .obtain(cleanName, 0, cleanName.length, namePaint, contentWidth)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(cardRect.left + 44f, cardRect.top + 54f)
        nameLayout.draw(canvas)
        canvas.restore()

        val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ACCENT_MINT
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val handleY = cardRect.top + 54f + nameLayout.height + 44f
        canvas.drawText(handle.ifBlank { "@starnook" }, cardRect.left + 44f, handleY, handlePaint)

        // 3 stat boxes
        val statsTop = handleY + 46f
        val boxGap = 20f
        val boxWidth = (cardRect.width() - 88f - boxGap * 2f) / 3f
        val statBoxHeight = 148f
        val stats = listOf(
            visitedCount.toString() to "VISITED",
            favoritesCount.toString() to "FAVORITES",
            (topCity?.take(12)?.ifBlank { "GLOBAL" } ?: "GLOBAL") to "TOP CITY",
        )
        stats.forEachIndexed { idx, (value, label) ->
            val left = cardRect.left + 44f + idx * (boxWidth + boxGap)
            val rect = RectF(left, statsTop, left + boxWidth, statsTop + statBoxHeight)
            drawRoundedPanel(canvas, rect, 24f, Color.parseColor("#0B2A23"), Color.parseColor("#1D4D42"))
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (idx == 2) ACCENT_GOLD else ACCENT_MINT
                textSize = if (value.length > 6) 36f else 48f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_SECONDARY
                textSize = 24f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(value, rect.centerX(), rect.top + 74f, valPaint)
            canvas.drawText(label, rect.centerX(), rect.top + 118f, lblPaint)
        }

        // Top Ranked list
        val sectionY = statsTop + statBoxHeight + 70f
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("TOP RANKED SPOTS", cardRect.left + 44f, sectionY, sectionPaint)

        var rowTop = sectionY + 34f
        val rowHeight = 136f
        val spots = topRankedSpots.take(5)
        if (spots.isEmpty()) {
            val emptyRect = RectF(cardRect.left + 44f, rowTop, cardRect.right - 44f, rowTop + 170f)
            drawRoundedPanel(canvas, emptyRect, 24f, Color.parseColor("#0B2A23"), CARD_STROKE)
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_SECONDARY
                textSize = 34f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Building my personal café & dining list", emptyRect.centerX(), emptyRect.centerY() + 12f, emptyPaint)
        } else {
            spots.forEachIndexed { idx, (spotName, spotCity, score) ->
                val rowRect = RectF(cardRect.left + 44f, rowTop, cardRect.right - 44f, rowTop + rowHeight)
                drawRoundedPanel(canvas, rowRect, 24f, Color.parseColor("#0B2A23"), Color.parseColor("#1A433A"))

                val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ACCENT_GOLD
                    textSize = 40f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                canvas.drawText("#${idx + 1}", rowRect.left + 28f, rowRect.centerY() + 14f, rankPaint)

                val spotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = TEXT_PRIMARY
                    textSize = 34f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val cityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = TEXT_SECONDARY
                    textSize = 26f
                }
                val cleanSpot = if (spotName.length > 24) "${spotName.take(23)}…" else spotName
                val cleanCity = if (spotCity.length > 26) "${spotCity.take(25)}…" else spotCity
                canvas.drawText(cleanSpot, rowRect.left + 108f, rowRect.top + 56f, spotPaint)
                canvas.drawText(cleanCity, rowRect.left + 108f, rowRect.top + 100f, cityPaint)

                val scoreLabel = String.format(Locale.US, "%.1f", score)
                val pillW = measurePillWidth(scoreLabel, 32f, 24f)
                drawPill(
                    canvas = canvas,
                    text = scoreLabel,
                    x = rowRect.right - pillW - 24f,
                    y = rowRect.centerY() - 32f,
                    bgColor = ACCENT_MINT,
                    fgColor = Color.parseColor("#05201A"),
                    textSize = 32f,
                    padX = 24f,
                )
                rowTop += rowHeight + 20f
            }
        }

        drawBrandFooter(canvas, "starnook · My Taste Profile")
        return savePng(exportsDir, "starnook_taste_story_${System.currentTimeMillis()}.png", bitmap)
    }

    fun shareStoryCard(
        context: Context,
        imageFile: File?,
        shareText: String,
        chooserTitle: String,
    ) {
        val intent = if (imageFile != null && imageFile.exists()) {
            runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imageFile)
                Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, shareText)
                    clipData = ClipData.newRawUri("StarNook Story Card", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }.getOrElse {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    private fun drawStoryBackdrop(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                STORY_WIDTH.toFloat(),
                STORY_HEIGHT.toFloat(),
                intArrayOf(BG_DARK_TOP, BG_EMERALD_MID, BG_DARK_BOTTOM),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, STORY_WIDTH.toFloat(), STORY_HEIGHT.toFloat(), paint)
    }

    private fun drawBrandHeader(canvas: Canvas, pillLabel: String) {
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ACCENT_MINT }
        canvas.drawCircle(104f, 140f, 22f, badgePaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_PRIMARY
            textSize = 52f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("starnook", 142f, 158f, brandPaint)

        val pillW = measurePillWidth(pillLabel, 26f, 26f)
        drawPill(
            canvas = canvas,
            text = pillLabel,
            x = STORY_WIDTH - 72f - pillW,
            y = 108f,
            bgColor = Color.parseColor("#164A3E"),
            fgColor = TEXT_MUTED,
            textSize = 26f,
            padX = 26f,
        )
    }

    private fun drawBrandFooter(canvas: Canvas, label: String) {
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(label, STORY_WIDTH / 2f, STORY_HEIGHT - 110f, footerPaint)
    }

    private fun drawRoundedPanel(
        canvas: Canvas,
        rect: RectF,
        radius: Float,
        fillColor: Int,
        strokeColor: Int,
    ) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = strokeColor
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        canvas.drawRoundRect(rect, radius, radius, strokePaint)
    }

    private fun drawGeometricHero(canvas: Canvas, rect: RectF, city: String, categoryLabel: String) {
        val grad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left,
                rect.top,
                rect.right,
                rect.bottom,
                intArrayOf(Color.parseColor("#115E4E"), Color.parseColor("#082922")),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(rect, 32f, 32f, grad)

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(42, 6, 214, 160)
        }
        canvas.drawCircle(rect.right - 140f, rect.top + 170f, 150f, glowPaint)

        val goldGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(38, 245, 158, 11)
        }
        canvas.drawCircle(rect.left + 160f, rect.bottom - 140f, 120f, goldGlow)

        val cityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_PRIMARY
            textSize = 68f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val catPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 36f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(city.ifBlank { "StarNook" }, rect.centerX(), rect.centerY(), cityPaint)
        canvas.drawText(categoryLabel, rect.centerX(), rect.centerY() + 60f, catPaint)
    }

    private fun drawCenterCroppedBitmap(canvas: Canvas, src: Bitmap, dst: RectF, cornerRadius: Float) {
        val path = Path().apply { addRoundRect(dst, cornerRadius, cornerRadius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(path)

        val scale = maxOf(dst.width() / src.width, dst.height() / src.height)
        val scaledW = src.width * scale
        val scaledH = src.height * scale
        val left = dst.left + (dst.width() - scaledW) / 2f
        val top = dst.top + (dst.height() - scaledH) / 2f
        val destDraw = RectF(left, top, left + scaledW, top + scaledH)
        canvas.drawBitmap(src, Rect(0, 0, src.width, src.height), destDraw, Paint(Paint.FILTER_BITMAP_FLAG))

        val scrim = Paint().apply {
            shader = LinearGradient(
                0f,
                dst.bottom - 220f,
                0f,
                dst.bottom,
                Color.TRANSPARENT,
                Color.argb(190, 5, 19, 16),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(dst.left, dst.bottom - 220f, dst.right, dst.bottom, scrim)
        canvas.restore()
    }

    private fun decodeLocalBitmap(path: String?, targetW: Int, targetH: Int): Bitmap? {
        if (path.isNullOrBlank() || path.startsWith("http://", true) || path.startsWith("https://", true)) {
            return null
        }
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            var sample = 1
            while (opts.outWidth / sample > targetW * 2 && opts.outHeight / sample > targetH * 2) {
                sample *= 2
            }
            BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample },
            )
        }.getOrNull()
    }

    private fun measurePillWidth(text: String, textSize: Float, padX: Float): Float {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        return p.measureText(text) + padX * 2f
    }

    private fun drawPill(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        bgColor: Int,
        fgColor: Int,
        textSize: Float,
        padX: Float,
    ) {
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor
            this.textSize = textSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val height = textSize + 28f
        val width = textPaint.measureText(text) + padX * 2f
        val rect = RectF(x, y, x + width, y + height)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        canvas.drawRoundRect(rect, height / 2f, height / 2f, bgPaint)
        val textY = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(text, x + padX, textY, textPaint)
    }

    private fun savePng(exportsDir: File, fileName: String, bitmap: Bitmap): File {
        exportsDir.mkdirs()
        // Keep cache clean by pruning older story exports beyond the latest 10
        exportsDir.listFiles()
            ?.filter { it.name.startsWith("starnook_") && it.name.endsWith(".png") }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(10)
            ?.forEach { it.delete() }

        val outFile = File(exportsDir, fileName)
        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
            stream.flush()
        }
        bitmap.recycle()
        return outFile
    }
}
