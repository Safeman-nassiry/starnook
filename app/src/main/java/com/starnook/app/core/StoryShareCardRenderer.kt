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
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.starnook.app.domain.model.Place
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Editorial Instagram-worthy Story Card themes inspired by top cafés & restaurants on social media.
 */
enum class StoryCardTheme(
    val displayTitle: String,
    val previewBgHex: Long,
    val previewAccentHex: Long,
    val previewInkHex: Long,
) {
    NOCTURNE("Nocturne", 0xFF1A1410, 0xFFE6C89C, 0xFFFAF6EE),
    SUNLIT("Sunlit", 0xFFD9CBB8, 0xFFFFFFFF, 0xFF2B241E),
    ATELIER("Atelier", 0xFF1D3324, 0xFFEAF4EC, 0xFFFFFFFF),
    DAYLIGHT("Daylight", 0xFFE7ECE6, 0xFF1D4D2F, 0xFF163A24),
    BOTANICAL("Botanical", 0xFF222A1E, 0xFFF7F0DC, 0xFFFAF4E4),
    POLAROID("Polaroid", 0xFFF4EFE6, 0xFF0C4137, 0xFF171A18),
}

/**
 * Generates crisp 1080×1920 editorial PNG Story cards (Instagram Stories, WhatsApp Status, Messages)
 * for places and personal Taste Profiles, supporting 6 modern themes and local, gallery-URI,
 * or remote HTTPS venue photos.
 */
object StoryShareCardRenderer {

    const val STORY_WIDTH = 1080
    const val STORY_HEIGHT = 1920

    private val remoteImageClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /**
     * Renders a live scaled preview Bitmap (540×960 by default) for the interactive Story Studio sheet.
     */
    fun renderPlaceStoryPreviewBitmap(
        context: Context,
        place: Place,
        categoryLabel: String,
        personalScore: Double?,
        highlightDishes: List<String> = emptyList(),
        photoSource: String? = null,
        theme: StoryCardTheme = StoryCardTheme.NOCTURNE,
        authorHandle: String? = null,
        previewWidth: Int = 540,
        previewHeight: Int = 960,
    ): Bitmap {
        val full = renderPlaceStoryBitmapInternal(
            context = context,
            place = place,
            categoryLabel = categoryLabel,
            personalScore = personalScore,
            highlightDishes = highlightDishes,
            photoSource = photoSource,
            theme = theme,
            authorHandle = authorHandle,
        )
        if (previewWidth == STORY_WIDTH && previewHeight == STORY_HEIGHT) return full
        val scaled = Bitmap.createScaledBitmap(full, previewWidth, previewHeight, true)
        if (scaled !== full) full.recycle()
        return scaled
    }

    fun renderPlaceStoryCard(
        context: Context,
        place: Place,
        categoryLabel: String,
        personalScore: Double?,
        highlightDishes: List<String> = emptyList(),
        localPhotoPath: String? = null,
        theme: StoryCardTheme = StoryCardTheme.NOCTURNE,
        authorHandle: String? = null,
    ): File {
        val bitmap = renderPlaceStoryBitmapInternal(
            context = context,
            place = place,
            categoryLabel = categoryLabel,
            personalScore = personalScore,
            highlightDishes = highlightDishes,
            photoSource = localPhotoPath,
            theme = theme,
            authorHandle = authorHandle,
        )
        return savePng(File(context.cacheDir, "exports"), "starnook_place_story_${System.currentTimeMillis()}.png", bitmap)
    }

    fun renderPlaceStoryCard(
        exportsDir: File,
        place: Place,
        categoryLabel: String,
        personalScore: Double?,
        highlightDishes: List<String> = emptyList(),
        localPhotoPath: String? = null,
        theme: StoryCardTheme = StoryCardTheme.NOCTURNE,
        authorHandle: String? = null,
    ): File {
        val bitmap = renderPlaceStoryBitmapInternal(
            context = null,
            place = place,
            categoryLabel = categoryLabel,
            personalScore = personalScore,
            highlightDishes = highlightDishes,
            photoSource = localPhotoPath,
            theme = theme,
            authorHandle = authorHandle,
        )
        return savePng(exportsDir, "starnook_place_story_${System.currentTimeMillis()}.png", bitmap)
    }

    fun renderTasteProfilePreviewBitmap(
        context: Context,
        displayName: String,
        handle: String,
        visitedCount: Int,
        favoritesCount: Int,
        topCity: String?,
        topRankedSpots: List<Triple<String, String, Double>>,
        theme: StoryCardTheme = StoryCardTheme.ATELIER,
        backgroundPhotoSource: String? = null,
        previewWidth: Int = 540,
        previewHeight: Int = 960,
    ): Bitmap {
        val full = renderTasteProfileBitmapInternal(
            context = context,
            displayName = displayName,
            handle = handle,
            visitedCount = visitedCount,
            favoritesCount = favoritesCount,
            topCity = topCity,
            topRankedSpots = topRankedSpots,
            theme = theme,
            backgroundPhotoSource = backgroundPhotoSource,
        )
        if (previewWidth == STORY_WIDTH && previewHeight == STORY_HEIGHT) return full
        val scaled = Bitmap.createScaledBitmap(full, previewWidth, previewHeight, true)
        if (scaled !== full) full.recycle()
        return scaled
    }

    fun renderTasteProfileStoryCard(
        context: Context,
        displayName: String,
        handle: String,
        visitedCount: Int,
        favoritesCount: Int,
        topCity: String?,
        topRankedSpots: List<Triple<String, String, Double>>,
        theme: StoryCardTheme = StoryCardTheme.ATELIER,
        backgroundPhotoSource: String? = null,
    ): File {
        val bitmap = renderTasteProfileBitmapInternal(
            context = context,
            displayName = displayName,
            handle = handle,
            visitedCount = visitedCount,
            favoritesCount = favoritesCount,
            topCity = topCity,
            topRankedSpots = topRankedSpots,
            theme = theme,
            backgroundPhotoSource = backgroundPhotoSource,
        )
        return savePng(File(context.cacheDir, "exports"), "starnook_taste_story_${System.currentTimeMillis()}.png", bitmap)
    }

    fun renderTasteProfileStoryCard(
        exportsDir: File,
        displayName: String,
        handle: String,
        visitedCount: Int,
        favoritesCount: Int,
        topCity: String?,
        topRankedSpots: List<Triple<String, String, Double>>,
        theme: StoryCardTheme = StoryCardTheme.ATELIER,
        backgroundPhotoSource: String? = null,
    ): File {
        val bitmap = renderTasteProfileBitmapInternal(
            context = null,
            displayName = displayName,
            handle = handle,
            visitedCount = visitedCount,
            favoritesCount = favoritesCount,
            topCity = topCity,
            topRankedSpots = topRankedSpots,
            theme = theme,
            backgroundPhotoSource = backgroundPhotoSource,
        )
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

    // ───────────────────────────────────────────────────────────────────────────
    // Place Editorial Themes (6 signature styles)
    // ───────────────────────────────────────────────────────────────────────────

    private fun renderPlaceStoryBitmapInternal(
        context: Context?,
        place: Place,
        categoryLabel: String,
        personalScore: Double?,
        highlightDishes: List<String>,
        photoSource: String?,
        theme: StoryCardTheme,
        authorHandle: String?,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(STORY_WIDTH, STORY_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val decodedPhoto = decodePhotoBitmap(context, photoSource, STORY_WIDTH, STORY_HEIGHT)

        val scoreText = when {
            personalScore != null -> "${String.format(Locale.US, "%.1f", personalScore)} / 10"
            place.communityRating != null -> "★ ${String.format(Locale.US, "%.1f", place.communityRating)}"
            else -> "CURATED PICK"
        }
        val locationLine = place.locationLabel().ifBlank { place.city }
        val handleText = authorHandle?.takeIf { it.isNotBlank() && it != "@explorer" } ?: "@starnook"
        val noteText = buildEditorialNote(place, highlightDishes, categoryLabel)

        try {
            when (theme) {
                StoryCardTheme.NOCTURNE -> drawNocturneTheme(
                    canvas, decodedPhoto, place, categoryLabel, scoreText, locationLine, noteText, handleText,
                )
                StoryCardTheme.SUNLIT -> drawSunlitTheme(
                    canvas, decodedPhoto, place, categoryLabel, scoreText, locationLine, noteText, handleText,
                )
                StoryCardTheme.ATELIER -> drawAtelierTheme(
                    canvas, decodedPhoto, place, categoryLabel, scoreText, locationLine, noteText, handleText,
                )
                StoryCardTheme.DAYLIGHT -> drawDaylightTheme(
                    canvas, decodedPhoto, place, categoryLabel, scoreText, locationLine, noteText, handleText,
                )
                StoryCardTheme.BOTANICAL -> drawBotanicalTheme(
                    canvas, decodedPhoto, place, categoryLabel, scoreText, locationLine, noteText, handleText,
                )
                StoryCardTheme.POLAROID -> drawPolaroidTheme(
                    canvas, decodedPhoto, place, categoryLabel, scoreText, locationLine, noteText, handleText,
                )
            }
        } finally {
            decodedPhoto?.recycle()
        }
        return bitmap
    }

    /**
     * Theme 1 — NOCTURNE: Moody espresso coffee-bar aesthetic (spaced uppercase serif title,
     * atmospheric vignette, right-aligned editorial caption & hours/rating, crisp bottom address).
     */
    private fun drawNocturneTheme(
        canvas: Canvas,
        photo: Bitmap?,
        place: Place,
        categoryLabel: String,
        scoreText: String,
        locationLine: String,
        noteText: String,
        handleText: String,
    ) {
        drawFullBleedPhotoOrGradient(
            canvas = canvas,
            photo = photo,
            topColor = Color.parseColor("#241913"),
            midColor = Color.parseColor("#140E0B"),
            bottomColor = Color.parseColor("#0B0806"),
        )
        // Moody warm film tint + soft top & bottom vignettes
        canvas.drawColor(Color.argb(56, 22, 14, 10))
        drawVerticalGradientScrim(
            canvas,
            0f,
            780f,
            Color.argb(175, 14, 10, 8),
            Color.TRANSPARENT,
        )
        drawVerticalGradientScrim(
            canvas,
            1040f,
            STORY_HEIGHT.toFloat(),
            Color.TRANSPARENT,
            Color.argb(225, 10, 8, 6),
        )

        val cream = Color.parseColor("#FAF6EE")
        val warmGold = Color.parseColor("#E6C89C")

        // Subtle brand emblem centered top
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cream
            textSize = 42f
            letterSpacing = 0.24f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            textAlign = Paint.Align.CENTER
            setShadowLayer(12f, 0f, 3f, Color.argb(140, 0, 0, 0))
        }
        canvas.drawText("starnook", STORY_WIDTH / 2f, 195f, brandPaint)

        val subBrandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = warmGold
            textSize = 22f
            letterSpacing = 0.32f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(categoryLabel.uppercase(Locale.getDefault()), STORY_WIDTH / 2f, 236f, subBrandPaint)

        // Spaced uppercase Serif venue title in upper-center
        val titleText = place.name.uppercase(Locale.getDefault())
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cream
            textSize = if (titleText.length > 22) 60f else 74f
            letterSpacing = 0.22f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            setShadowLayer(18f, 0f, 4f, Color.argb(170, 0, 0, 0))
        }
        val titleLayout = StaticLayout.Builder
            .obtain(titleText, 0, titleText.length, titlePaint, STORY_WIDTH - 160)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(14f, 1.0f)
            .setMaxLines(3)
            .build()
        canvas.save()
        canvas.translate(80f, 430f)
        titleLayout.draw(canvas)
        canvas.restore()

        // Lower-right editorial caption block (signature magazine look)
        val rightEdge = STORY_WIDTH - 86f
        val blockWidth = 540
        val kickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = warmGold
            textSize = 30f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(scoreText, rightEdge, 1340f, kickerPaint)

        val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cream
            textSize = 30f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            setShadowLayer(10f, 0f, 2f, Color.argb(150, 0, 0, 0))
        }
        val noteLayout = StaticLayout.Builder
            .obtain(noteText, 0, noteText.length, notePaint, blockWidth)
            .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
            .setLineSpacing(8f, 1.0f)
            .setMaxLines(3)
            .build()
        canvas.save()
        canvas.translate(rightEdge - blockWidth, 1368f)
        noteLayout.draw(canvas)
        canvas.restore()

        val ruleY = 1368f + noteLayout.height + 28f
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = warmGold
            strokeWidth = 3f
        }
        canvas.drawLine(rightEdge - 84f, ruleY, rightEdge, ruleY, rulePaint)

        val hoursOrTier = place.openingHours?.take(34)?.ifBlank { null }
            ?: "${place.priceTier.symbol} · ${place.city}"
        val metaRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 250, 246, 238)
            textSize = 26f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(hoursOrTier, rightEdge, ruleY + 46f, metaRightPaint)

        // Centered bottom location + handle footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cream
            textSize = 28f
            letterSpacing = 0.04f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("📍 $locationLine   ·   $handleText", STORY_WIDTH / 2f, STORY_HEIGHT - 135f, footerPaint)
    }

    /**
     * Theme 2 — SUNLIT: Warm sunlit editorial aesthetic with diagonal prism light-leak sheen
     * and mixed bold-italic + light serif floating typography.
     */
    private fun drawSunlitTheme(
        canvas: Canvas,
        photo: Bitmap?,
        place: Place,
        categoryLabel: String,
        scoreText: String,
        locationLine: String,
        noteText: String,
        handleText: String,
    ) {
        drawFullBleedPhotoOrGradient(
            canvas = canvas,
            photo = photo,
            topColor = Color.parseColor("#D6C6B2"),
            midColor = Color.parseColor("#9C8B76"),
            bottomColor = Color.parseColor("#4B3F33"),
        )
        // Soft sunlit tonal balance so white serif typography stays crisp on any photo
        canvas.drawColor(Color.argb(45, 38, 30, 22))
        drawVerticalGradientScrim(
            canvas,
            560f,
            1360f,
            Color.argb(25, 20, 16, 12),
            Color.argb(95, 20, 16, 12),
        )
        drawVerticalGradientScrim(
            canvas,
            1360f,
            STORY_HEIGHT.toFloat(),
            Color.argb(95, 20, 16, 12),
            Color.argb(185, 18, 14, 10),
        )

        // Signature diagonal prism light-leak streaks (inspired by sunlit café photography)
        drawSunlitLightLeaks(canvas)

        val white = Color.parseColor("#FFFDF9")
        val shadow = Color.argb(120, 22, 16, 10)

        // Mixed-weight editorial stack centered at mid-canvas
        val kickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = white
            textSize = 72f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.04f
            setShadowLayer(16f, 0f, 4f, shadow)
        }
        val kicker = categoryLabel.uppercase(Locale.getDefault()).take(18)
        canvas.drawText(kicker, STORY_WIDTH / 2f, 820f, kickerPaint)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = white
            textSize = if (place.name.length > 20) 76f else 94f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            setShadowLayer(20f, 0f, 5f, shadow)
        }
        val titleLayout = StaticLayout.Builder
            .obtain(place.name, 0, place.name.length, titlePaint, STORY_WIDTH - 140)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(6f, 1.0f)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(70f, 855f)
        titleLayout.draw(canvas)
        canvas.restore()

        val scoreLineY = 855f + titleLayout.height + 54f
        val scorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = white
            textSize = 44f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.06f
            setShadowLayer(12f, 0f, 3f, shadow)
        }
        canvas.drawText("$scoreText  ·  ${place.city}", STORY_WIDTH / 2f, scoreLineY, scorePaint)

        // Delicate italic editorial caption near bottom
        val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 255, 253, 249)
            textSize = 30f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            setShadowLayer(10f, 0f, 2f, shadow)
        }
        val quoteLayout = StaticLayout.Builder
            .obtain(noteText, 0, noteText.length, quotePaint, STORY_WIDTH - 220)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(8f, 1.0f)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(110f, STORY_HEIGHT - 300f)
        quoteLayout.draw(canvas)
        canvas.restore()

        val archivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 253, 249)
            textSize = 26f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("archive by $handleText · starnook · $locationLine", STORY_WIDTH / 2f, STORY_HEIGHT - 108f, archivePaint)
    }

    /**
     * Theme 3 — ATELIER: Architectural design-magazine poster with crisp white hairline grid frame,
     * 4 solid corner dots, clean modern sans headline, right-side editorial blurb, and bottom hairline.
     */
    private fun drawAtelierTheme(
        canvas: Canvas,
        photo: Bitmap?,
        place: Place,
        categoryLabel: String,
        scoreText: String,
        locationLine: String,
        noteText: String,
        handleText: String,
    ) {
        drawFullBleedPhotoOrGradient(
            canvas = canvas,
            photo = photo,
            topColor = Color.parseColor("#2A4230"),
            midColor = Color.parseColor("#1A2D20"),
            bottomColor = Color.parseColor("#111B15"),
        )
        // Crisp architectural upper & bottom shading
        drawVerticalGradientScrim(
            canvas,
            0f,
            1060f,
            Color.argb(185, 14, 24, 18),
            Color.argb(40, 14, 24, 18),
        )
        drawVerticalGradientScrim(
            canvas,
            1520f,
            STORY_HEIGHT.toFloat(),
            Color.TRANSPARENT,
            Color.argb(200, 10, 16, 12),
        )

        val pureWhite = Color.WHITE
        val softWhite = Color.argb(215, 255, 255, 255)

        // Top-right spaced editorial wordmark
        val wordmarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pureWhite
            textSize = 44f
            letterSpacing = 0.24f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("STARNOOK", STORY_WIDTH - 80f, 180f, wordmarkPaint)
        val subWordmarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = softWhite
            textSize = 22f
            letterSpacing = 0.28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(categoryLabel.uppercase(Locale.getDefault()), STORY_WIDTH - 80f, 222f, subWordmarkPaint)

        // Signature architectural hairline frame with extended crosshairs & 4 solid corner dots
        val frameLeft = 96f
        val frameTop = 360f
        val frameRight = 560f
        val frameBottom = 770f
        val ext = 48f

        val hairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            strokeWidth = 2.5f
            style = Paint.Style.STROKE
        }
        // Horizontal lines (bottom line extends cleanly across under the right blurb!)
        canvas.drawLine(frameLeft - ext, frameTop, frameRight + ext, frameTop, hairPaint)
        canvas.drawLine(frameLeft - ext, frameBottom, STORY_WIDTH - 80f, frameBottom, hairPaint)
        // Vertical lines
        canvas.drawLine(frameLeft, frameTop - ext, frameLeft, frameBottom + ext, hairPaint)
        canvas.drawLine(frameRight, frameTop - ext, frameRight, frameBottom + ext, hairPaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pureWhite
            style = Paint.Style.FILL
        }
        listOf(
            frameLeft to frameTop,
            frameRight to frameTop,
            frameLeft to frameBottom,
            frameRight to frameBottom,
        ).forEach { (dx, dy) ->
            canvas.drawCircle(dx, dy, 10f, dotPaint)
        }

        // Bold clean modern Sans title inside the architectural frame
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pureWhite
            textSize = if (place.name.length > 20) 56f else 68f
            letterSpacing = -0.02f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(12f, 0f, 3f, Color.argb(120, 0, 0, 0))
        }
        val titleLayout = StaticLayout.Builder
            .obtain(place.name, 0, place.name.length, titlePaint, (frameRight - frameLeft - 56f).toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 0.96f)
            .setMaxLines(4)
            .build()
        val titleOffsetY = frameTop + ((frameBottom - frameTop) - titleLayout.height) / 2f
        canvas.save()
        canvas.translate(frameLeft + 28f, titleOffsetY.coerceAtLeast(frameTop + 24f))
        titleLayout.draw(canvas)
        canvas.restore()

        // Right-side pill toggle accent + editorial blurb
        val pillRect = RectF(STORY_WIDTH - 245f, frameTop - 16f, STORY_WIDTH - 80f, frameTop + 34f)
        val pillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pureWhite
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRoundRect(pillRect, 25f, 25f, pillStroke)
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pureWhite
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val pillTextY = pillRect.centerY() - (pillTextPaint.descent() + pillTextPaint.ascent()) / 2f
        canvas.drawText(scoreText, pillRect.centerX(), pillTextY, pillTextPaint)

        val blurbPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = softWhite
            textSize = 29f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            setShadowLayer(8f, 0f, 2f, Color.argb(130, 0, 0, 0))
        }
        val blurbWidth = (STORY_WIDTH - 80f - (frameRight + 42f)).toInt()
        val blurbLayout = StaticLayout.Builder
            .obtain(noteText, 0, noteText.length, blurbPaint, blurbWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(8f, 1.0f)
            .setMaxLines(5)
            .build()
        canvas.save()
        canvas.translate(frameRight + 42f, frameTop + 86f)
        blurbLayout.draw(canvas)
        canvas.restore()

        // Bottom architectural hairline with dot + location/handle URL
        val bottomY = STORY_HEIGHT - 135f
        canvas.drawLine(0f, bottomY, 540f, bottomY, hairPaint)
        canvas.drawCircle(540f, bottomY, 10f, dotPaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pureWhite
            textSize = 27f
            letterSpacing = 0.03f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("$locationLine · $handleText", STORY_WIDTH - 80f, bottomY + 10f, footerPaint)
    }

    /**
     * Theme 4 — DAYLIGHT: Bright outdoor café daylight aesthetic with soft luminous upper mist,
     * botanical forest-green serif + italic contrast typography, leaving the bottom food photo unobstructed.
     */
    private fun drawDaylightTheme(
        canvas: Canvas,
        photo: Bitmap?,
        place: Place,
        categoryLabel: String,
        scoreText: String,
        locationLine: String,
        noteText: String,
        handleText: String,
    ) {
        drawFullBleedPhotoOrGradient(
            canvas = canvas,
            photo = photo,
            topColor = Color.parseColor("#E6ECE6"),
            midColor = Color.parseColor("#C7D5C9"),
            bottomColor = Color.parseColor("#6E8574"),
        )
        // Luminous airy mist across top 52% so deep botanical green typography pops cleanly on ANY photo
        val topMist = Paint().apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                1040f,
                intArrayOf(
                    Color.argb(235, 240, 244, 239),
                    Color.argb(215, 236, 241, 236),
                    Color.argb(140, 236, 241, 236),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.45f, 0.78f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, STORY_WIDTH.toFloat(), 1040f, topMist)

        val forestInk = Color.parseColor("#1D4325")
        val forestSoft = Color.parseColor("#2F5237")

        val microPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forestSoft
            textSize = 28f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Daily StarNook · $handleText", STORY_WIDTH / 2f, 245f, microPaint)

        // Large bold Serif venue headline
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forestInk
            textSize = if (place.name.length > 20) 76f else 94f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val titleLayout = StaticLayout.Builder
            .obtain(place.name, 0, place.name.length, titlePaint, STORY_WIDTH - 160)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(2f, 0.98f)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(80f, 285f)
        titleLayout.draw(canvas)
        canvas.restore()

        // Contrasting elegant italic accent line (score + category)
        val italicY = 285f + titleLayout.height + 64f
        val italicPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forestInk
            textSize = 62f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("$scoreText · $categoryLabel", STORY_WIDTH / 2f, italicY, italicPaint)

        // Concise centered editorial paragraph
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forestSoft
            textSize = 29f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val bodyLayout = StaticLayout.Builder
            .obtain(noteText, 0, noteText.length, bodyPaint, STORY_WIDTH - 240)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(8f, 1.0f)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(120f, italicY + 34f)
        bodyLayout.draw(canvas)
        canvas.restore()

        val locY = italicY + 34f + bodyLayout.height + 54f
        val locPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forestInk
            textSize = 31f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(locationLine, STORY_WIDTH / 2f, locY, locPaint)
    }

    /**
     * Theme 5 — BOTANICAL: Warm greenery café poster with hand-drawn double-loop oval emblems,
     * bold warm oat-cream display title, and oval rating/hours stamp.
     */
    private fun drawBotanicalTheme(
        canvas: Canvas,
        photo: Bitmap?,
        place: Place,
        categoryLabel: String,
        scoreText: String,
        locationLine: String,
        noteText: String,
        handleText: String,
    ) {
        drawFullBleedPhotoOrGradient(
            canvas = canvas,
            photo = photo,
            topColor = Color.parseColor("#213022"),
            midColor = Color.parseColor("#182117"),
            bottomColor = Color.parseColor("#10140E"),
        )
        canvas.drawColor(Color.argb(72, 16, 20, 14))
        drawVerticalGradientScrim(canvas, 0f, 520f, Color.argb(150, 12, 16, 11), Color.TRANSPARENT)
        drawVerticalGradientScrim(canvas, 1340f, STORY_HEIGHT.toFloat(), Color.TRANSPARENT, Color.argb(190, 12, 15, 10))

        val oatCream = Color.parseColor("#FAF4E6")

        // Top hand-drawn double-loop oval emblem
        val topOval = RectF(STORY_WIDTH / 2f - 175f, 130f, STORY_WIDTH / 2f + 175f, 250f)
        drawHandDrawnOval(canvas, topOval, oatCream, 4f)
        val emblemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = oatCream
            textSize = 27f
            letterSpacing = 0.18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("STARNOOK", topOval.centerX(), topOval.centerY() - 4f, emblemPaint)
        val emblemSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = oatCream
            textSize = 22f
            letterSpacing = 0.16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(place.city.uppercase(Locale.getDefault()).take(14), topOval.centerX(), topOval.centerY() + 28f, emblemSub)

        // Big bold warm oat-cream uppercase display title
        val upperTitle = place.name.uppercase(Locale.getDefault())
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = oatCream
            textSize = if (upperTitle.length > 18) 84f else 108f
            letterSpacing = 0.04f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(18f, 0f, 5f, Color.argb(145, 0, 0, 0))
        }
        val titleLayout = StaticLayout.Builder
            .obtain(upperTitle, 0, upperTitle.length, titlePaint, STORY_WIDTH - 140)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(6f, 0.96f)
            .setMaxLines(3)
            .build()
        canvas.save()
        canvas.translate(70f, 470f)
        titleLayout.draw(canvas)
        canvas.restore()

        val captionTop = 470f + titleLayout.height + 36f
        val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = oatCream
            textSize = 32f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            setShadowLayer(10f, 0f, 2f, Color.argb(150, 0, 0, 0))
        }
        val captionLayout = StaticLayout.Builder
            .obtain(noteText, 0, noteText.length, captionPaint, STORY_WIDTH - 220)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(8f, 1.0f)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(110f, captionTop)
        captionLayout.draw(canvas)
        canvas.restore()

        // Signature hand-drawn oval callout badge for rating + category/hours
        val badgeTop = captionTop + captionLayout.height + 64f
        val badgeRect = RectF(STORY_WIDTH / 2f - 285f, badgeTop, STORY_WIDTH / 2f + 285f, badgeTop + 190f)
        val badgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(100, 14, 18, 12) }
        canvas.drawOval(badgeRect, badgeFill)
        drawHandDrawnOval(canvas, badgeRect, oatCream, 5.5f)

        val badgeMainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = oatCream
            textSize = 44f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(scoreText, badgeRect.centerX(), badgeRect.centerY() - 8f, badgeMainPaint)
        val badgeSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = oatCream
            textSize = 30f
            letterSpacing = 0.12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val secondLine = place.openingHours?.take(22)?.uppercase(Locale.getDefault())
            ?: categoryLabel.uppercase(Locale.getDefault())
        canvas.drawText(secondLine, badgeRect.centerX(), badgeRect.centerY() + 44f, badgeSubPaint)

        // Minimal bottom uppercase footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = oatCream
            textSize = 26f
            letterSpacing = 0.22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("${locationLine.uppercase(Locale.getDefault())}  ·  $handleText", STORY_WIDTH / 2f, STORY_HEIGHT - 108f, footerPaint)
    }

    /**
     * Theme 6 — POLAROID: Warm gallery-print linen frame with crisp 4:5 photo window,
     * emerald score stamp, and museum-plaque editorial typography underneath.
     */
    private fun drawPolaroidTheme(
        canvas: Canvas,
        photo: Bitmap?,
        place: Place,
        categoryLabel: String,
        scoreText: String,
        locationLine: String,
        noteText: String,
        handleText: String,
    ) {
        val linenBg = Color.parseColor("#F4EFE6")
        val inkDark = Color.parseColor("#181D1A")
        val inkMuted = Color.parseColor("#54615A")
        val emerald = Color.parseColor("#0C4137")
        val mint = Color.parseColor("#06D6A0")

        canvas.drawColor(linenBg)

        // Top editorial header strip
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emerald
            textSize = 38f
            letterSpacing = 0.20f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        canvas.drawText("STARNOOK", 84f, 156f, brandPaint)

        val rightTag = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = 26f
            letterSpacing = 0.18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(categoryLabel.uppercase(Locale.getDefault()), STORY_WIDTH - 84f, 152f, rightTag)

        // Crisp framed photo matte card
        val frameOuter = RectF(76f, 206f, STORY_WIDTH - 76f, 1660f)
        val cardShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            setShadowLayer(28f, 0f, 12f, Color.argb(38, 12, 30, 22))
        }
        canvas.drawRoundRect(frameOuter, 26f, 26f, cardShadow)

        val photoRect = RectF(frameOuter.left + 32f, frameOuter.top + 32f, frameOuter.right - 32f, frameOuter.top + 1020f)
        if (photo != null) {
            drawCenterCroppedBitmap(canvas, photo, photoRect, 14f, addBottomScrim = false)
        } else {
            val grad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    photoRect.left, photoRect.top, photoRect.right, photoRect.bottom,
                    intArrayOf(Color.parseColor("#115E4E"), Color.parseColor("#0A2D25")),
                    null, Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRoundRect(photoRect, 14f, 14f, grad)
            val cityFallback = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FAF6EE")
                textSize = 64f
                typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(place.city.ifBlank { "StarNook" }, photoRect.centerX(), photoRect.centerY(), cityFallback)
        }

        // Emerald score pill pinned cleanly inside bottom-left of photo
        drawPill(
            canvas = canvas,
            text = scoreText,
            x = photoRect.left + 26f,
            y = photoRect.bottom - 88f,
            bgColor = emerald,
            fgColor = Color.WHITE,
            textSize = 32f,
            padX = 30f,
        )

        // Museum-plaque typography below the photo
        val textLeft = frameOuter.left + 44f
        val textWidth = (frameOuter.width() - 88f).toInt()
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDark
            textSize = if (place.name.length > 22) 54f else 64f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val titleLayout = StaticLayout.Builder
            .obtain(place.name, 0, place.name.length, titlePaint, textWidth)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(textLeft, photoRect.bottom + 42f)
        titleLayout.draw(canvas)
        canvas.restore()

        val locTop = photoRect.bottom + 42f + titleLayout.height + 16f
        val locPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emerald
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("📍 $locationLine", textLeft, locTop + 26f, locPaint)

        val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = 28f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        }
        val noteLayout = StaticLayout.Builder
            .obtain(noteText, 0, noteText.length, notePaint, textWidth)
            .setMaxLines(2)
            .setLineSpacing(6f, 1.0f)
            .build()
        canvas.save()
        canvas.translate(textLeft, locTop + 54f)
        noteLayout.draw(canvas)
        canvas.restore()

        // Bottom signature strip
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mint }
        canvas.drawCircle(104f, STORY_HEIGHT - 126f, 12f, dotPaint)
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDark
            textSize = 28f
            letterSpacing = 0.06f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("curated by $handleText  ·  starnook", 132f, STORY_HEIGHT - 116f, footerPaint)
    }

    // ───────────────────────────────────────────────────────────────────────────
    // Taste Profile Editorial Story Card (supports all 6 themes!)
    // ───────────────────────────────────────────────────────────────────────────

    private fun renderTasteProfileBitmapInternal(
        context: Context?,
        displayName: String,
        handle: String,
        visitedCount: Int,
        favoritesCount: Int,
        topCity: String?,
        topRankedSpots: List<Triple<String, String, Double>>,
        theme: StoryCardTheme,
        backgroundPhotoSource: String?,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(STORY_WIDTH, STORY_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bgPhoto = decodePhotoBitmap(context, backgroundPhotoSource, STORY_WIDTH, STORY_HEIGHT)

        val isLight = theme == StoryCardTheme.DAYLIGHT || theme == StoryCardTheme.POLAROID
        val primaryInk = if (isLight) Color.parseColor("#182B1E") else Color.parseColor("#FAF7F2")
        val secondaryInk = if (isLight) Color.parseColor("#4B5F52") else Color.parseColor("#D5DBD6")
        val accentColor = when (theme) {
            StoryCardTheme.NOCTURNE -> Color.parseColor("#E6C89C")
            StoryCardTheme.SUNLIT -> Color.parseColor("#FFF4DC")
            StoryCardTheme.ATELIER -> Color.parseColor("#06D6A0")
            StoryCardTheme.DAYLIGHT -> Color.parseColor("#1D4D2F")
            StoryCardTheme.BOTANICAL -> Color.parseColor("#F5E9CC")
            StoryCardTheme.POLAROID -> Color.parseColor("#0C4137")
        }
        val panelFill = when {
            isLight -> Color.argb(232, 255, 255, 255)
            else -> Color.argb(185, 14, 19, 16)
        }
        val panelStroke = if (isLight) Color.argb(60, 24, 43, 30) else Color.argb(90, 255, 255, 255)

        try {
            if (bgPhoto != null) {
                drawFullBleedPhotoOrGradient(
                    canvas, bgPhoto,
                    Color.parseColor("#14221B"), Color.parseColor("#0C1611"), Color.parseColor("#070D0A"),
                )
                canvas.drawColor(if (isLight) Color.argb(185, 242, 244, 239) else Color.argb(165, 10, 14, 12))
            } else {
                val (c1, c2, c3) = when (theme) {
                    StoryCardTheme.NOCTURNE -> Triple(Color.parseColor("#241913"), Color.parseColor("#140E0B"), Color.parseColor("#0A0705"))
                    StoryCardTheme.SUNLIT -> Triple(Color.parseColor("#CBB89D"), Color.parseColor("#7D6B57"), Color.parseColor("#3B3127"))
                    StoryCardTheme.ATELIER -> Triple(Color.parseColor("#1E3828"), Color.parseColor("#122419"), Color.parseColor("#0B140E"))
                    StoryCardTheme.DAYLIGHT -> Triple(Color.parseColor("#EDF2EC"), Color.parseColor("#DCE6DC"), Color.parseColor("#CAD8CB"))
                    StoryCardTheme.BOTANICAL -> Triple(Color.parseColor("#243322"), Color.parseColor("#182317"), Color.parseColor("#0F160E"))
                    StoryCardTheme.POLAROID -> Triple(Color.parseColor("#F4EFE6"), Color.parseColor("#EDE6D8"), Color.parseColor("#E6DEC9"))
                }
                drawFullBleedPhotoOrGradient(canvas, null, c1, c2, c3)
            }
            if (theme == StoryCardTheme.SUNLIT) {
                drawSunlitLightLeaks(canvas)
            }

            // Editorial top header
            val topLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryInk
                textSize = 42f
                letterSpacing = 0.24f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("STARNOOK", STORY_WIDTH / 2f, 155f, topLabel)
            val subLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryInk
                textSize = 24f
                letterSpacing = 0.30f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("TASTE ARCHIVE", STORY_WIDTH / 2f, 198f, subLabel)

            // Main frosted editorial frame
            val cardRect = RectF(72f, 248f, STORY_WIDTH - 72f, STORY_HEIGHT - 210f)
            drawRoundedPanel(canvas, cardRect, 36f, panelFill, panelStroke)

            val contentWidth = (cardRect.width() - 96f).toInt()
            val cleanName = displayName.ifBlank { "StarNook Explorer" }
            val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryInk
                textSize = 68f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val nameLayout = StaticLayout.Builder
                .obtain(cleanName, 0, cleanName.length, namePaint, contentWidth)
                .setMaxLines(2)
                .build()
            canvas.save()
            canvas.translate(cardRect.left + 48f, cardRect.top + 54f)
            nameLayout.draw(canvas)
            canvas.restore()

            val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = 34f
                typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            }
            val handleY = cardRect.top + 54f + nameLayout.height + 42f
            canvas.drawText(handle.ifBlank { "@starnook" }, cardRect.left + 48f, handleY, handlePaint)

            // 3 editorial stat blocks
            val statsTop = handleY + 42f
            val boxGap = 20f
            val boxWidth = (cardRect.width() - 96f - boxGap * 2f) / 3f
            val statBoxHeight = 148f
            val statFill = if (isLight) Color.parseColor("#F1F5F2") else Color.argb(120, 255, 255, 255)
            val statText = if (isLight) primaryInk else Color.parseColor("#111713")
            val statSub = if (isLight) secondaryInk else Color.parseColor("#2A352E")
            val stats = listOf(
                visitedCount.toString() to "VISITED",
                favoritesCount.toString() to "FAVORITES",
                (topCity?.take(11)?.ifBlank { "GLOBAL" } ?: "GLOBAL") to "TOP CITY",
            )
            stats.forEachIndexed { idx, (value, label) ->
                val left = cardRect.left + 48f + idx * (boxWidth + boxGap)
                val rect = RectF(left, statsTop, left + boxWidth, statsTop + statBoxHeight)
                drawRoundedPanel(canvas, rect, 22f, statFill, panelStroke)
                val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = statText
                    textSize = if (value.length > 6) 36f else 48f
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = statSub
                    textSize = 22f
                    letterSpacing = 0.12f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(value, rect.centerX(), rect.top + 74f, valPaint)
                canvas.drawText(label, rect.centerX(), rect.top + 118f, lblPaint)
            }

            // Ranked Top Spots list
            val sectionY = statsTop + statBoxHeight + 68f
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryInk
                textSize = 26f
                letterSpacing = 0.22f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("TOP RANKED SPOTS", cardRect.left + 48f, sectionY, sectionPaint)

            var rowTop = sectionY + 32f
            val rowHeight = 136f
            val rowFill = if (isLight) Color.parseColor("#F7F9F7") else Color.argb(55, 255, 255, 255)
            val spots = topRankedSpots.take(5)
            if (spots.isEmpty()) {
                val emptyRect = RectF(cardRect.left + 48f, rowTop, cardRect.right - 48f, rowTop + 170f)
                drawRoundedPanel(canvas, emptyRect, 24f, rowFill, panelStroke)
                val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = secondaryInk
                    textSize = 32f
                    typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("Curating my favorite cafés & dining spots", emptyRect.centerX(), emptyRect.centerY() + 10f, emptyPaint)
            } else {
                spots.forEachIndexed { idx, (spotName, spotCity, score) ->
                    val rowRect = RectF(cardRect.left + 48f, rowTop, cardRect.right - 48f, rowTop + rowHeight)
                    drawRoundedPanel(canvas, rowRect, 24f, rowFill, panelStroke)

                    val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = accentColor
                        textSize = 40f
                        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
                    }
                    canvas.drawText("0${idx + 1}", rowRect.left + 28f, rowRect.centerY() + 14f, rankPaint)

                    val spotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = primaryInk
                        textSize = 34f
                        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    }
                    val cityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = secondaryInk
                        textSize = 26f
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    }
                    val cleanSpot = if (spotName.length > 22) "${spotName.take(21)}…" else spotName
                    val cleanCity = if (spotCity.length > 24) "${spotCity.take(23)}…" else spotCity
                    canvas.drawText(cleanSpot, rowRect.left + 106f, rowRect.top + 56f, spotPaint)
                    canvas.drawText(cleanCity, rowRect.left + 106f, rowRect.top + 100f, cityPaint)

                    val scoreLabel = String.format(Locale.US, "%.1f", score)
                    val pillW = measurePillWidth(scoreLabel, 30f, 24f)
                    val pillBg = if (isLight) Color.parseColor("#0C4137") else accentColor
                    val pillFg = if (isLight) Color.WHITE else Color.parseColor("#111713")
                    drawPill(
                        canvas = canvas,
                        text = scoreLabel,
                        x = rowRect.right - pillW - 22f,
                        y = rowRect.centerY() - 30f,
                        bgColor = pillBg,
                        fgColor = pillFg,
                        textSize = 30f,
                        padX = 24f,
                    )
                    rowTop += rowHeight + 20f
                }
            }

            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryInk
                textSize = 28f
                letterSpacing = 0.16f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("STARNOOK  ·  GLOBAL CAFÉ & DINING", STORY_WIDTH / 2f, STORY_HEIGHT - 106f, footerPaint)
        } finally {
            bgPhoto?.recycle()
        }
        return bitmap
    }

    // ───────────────────────────────────────────────────────────────────────────
    // Shared Drawing & Media Decoding Utilities
    // ───────────────────────────────────────────────────────────────────────────

    private fun buildEditorialNote(
        place: Place,
        highlightDishes: List<String>,
        categoryLabel: String,
    ): String {
        val dishes = highlightDishes.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(3)
        if (dishes.isNotEmpty()) {
            return "Must try: ${dishes.joinToString(" · ")}"
        }
        val cleanDesc = place.description.trim().replace(Regex("\\s+"), " ")
        if (cleanDesc.length >= 16) {
            return if (cleanDesc.length > 110) "${cleanDesc.take(109).trimEnd()}…" else cleanDesc
        }
        val cuisines = place.cuisines.filter { it.isNotBlank() }.take(3)
        if (cuisines.isNotEmpty()) {
            return "${cuisines.joinToString(" · ")} in ${place.city}"
        }
        return "A curated $categoryLabel worth bookmarking in ${place.city}."
    }

    private fun drawFullBleedPhotoOrGradient(
        canvas: Canvas,
        photo: Bitmap?,
        topColor: Int,
        midColor: Int,
        bottomColor: Int,
    ) {
        val fullRect = RectF(0f, 0f, STORY_WIDTH.toFloat(), STORY_HEIGHT.toFloat())
        if (photo != null) {
            drawCenterCroppedBitmap(canvas, photo, fullRect, cornerRadius = 0f, addBottomScrim = false)
        } else {
            val grad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, STORY_WIDTH.toFloat(), STORY_HEIGHT.toFloat(),
                    intArrayOf(topColor, midColor, bottomColor),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(fullRect, grad)
            val warmGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    STORY_WIDTH * 0.72f, STORY_HEIGHT * 0.30f, 520f,
                    Color.argb(55, 255, 232, 198), Color.TRANSPARENT, Shader.TileMode.CLAMP,
                )
            }
            canvas.drawCircle(STORY_WIDTH * 0.72f, STORY_HEIGHT * 0.30f, 520f, warmGlow)
        }
    }

    private fun drawVerticalGradientScrim(
        canvas: Canvas,
        topY: Float,
        bottomY: Float,
        startColor: Int,
        endColor: Int,
    ) {
        val paint = Paint().apply {
            shader = LinearGradient(0f, topY, 0f, bottomY, startColor, endColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, topY, STORY_WIDTH.toFloat(), bottomY, paint)
    }

    private fun drawSunlitLightLeaks(canvas: Canvas) {
        // Subtle diagonal warm sunlight beams evoking sunlit café window refraction
        val ray1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 440f, 640f,
                intArrayOf(Color.argb(95, 255, 250, 240), Color.argb(30, 255, 242, 224), Color.TRANSPARENT),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        val path1 = Path().apply {
            moveTo(0f, 0f)
            lineTo(320f, 0f)
            lineTo(140f, 760f)
            lineTo(0f, 620f)
            close()
        }
        canvas.drawPath(path1, ray1)

        val ray2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                STORY_WIDTH.toFloat(), STORY_HEIGHT * 0.58f, 380f, STORY_HEIGHT.toFloat(),
                intArrayOf(Color.argb(90, 255, 249, 238), Color.argb(35, 255, 238, 215), Color.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        val path2 = Path().apply {
            moveTo(STORY_WIDTH.toFloat(), STORY_HEIGHT * 0.56f)
            lineTo(STORY_WIDTH.toFloat(), STORY_HEIGHT * 0.72f)
            lineTo(540f, STORY_HEIGHT.toFloat())
            lineTo(350f, STORY_HEIGHT.toFloat())
            close()
        }
        canvas.drawPath(path2, ray2)
    }

    private fun drawHandDrawnOval(canvas: Canvas, rect: RectF, strokeColor: Int, strokeWidth: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = strokeColor
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawOval(rect, paint)
        // Slight offset second loop creates the organic hand-drawn bistro chalk/pen look
        canvas.save()
        canvas.rotate(-2.4f, rect.centerX(), rect.centerY())
        val inner = RectF(rect.left + 8f, rect.top + 4f, rect.right - 4f, rect.bottom - 8f)
        paint.strokeWidth = strokeWidth * 0.78f
        paint.alpha = 215
        canvas.drawOval(inner, paint)
        canvas.restore()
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
            strokeWidth = 2.5f
        }
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        canvas.drawRoundRect(rect, radius, radius, strokePaint)
    }

    private fun drawCenterCroppedBitmap(
        canvas: Canvas,
        src: Bitmap,
        dst: RectF,
        cornerRadius: Float,
        addBottomScrim: Boolean = false,
    ) {
        canvas.save()
        if (cornerRadius > 0f) {
            val path = Path().apply { addRoundRect(dst, cornerRadius, cornerRadius, Path.Direction.CW) }
            canvas.clipPath(path)
        } else {
            canvas.clipRect(dst)
        }

        val scale = maxOf(dst.width() / src.width, dst.height() / src.height)
        val scaledW = src.width * scale
        val scaledH = src.height * scale
        val left = dst.left + (dst.width() - scaledW) / 2f
        val top = dst.top + (dst.height() - scaledH) / 2f
        val destDraw = RectF(left, top, left + scaledW, top + scaledH)
        canvas.drawBitmap(src, Rect(0, 0, src.width, src.height), destDraw, Paint(Paint.FILTER_BITMAP_FLAG))

        if (addBottomScrim) {
            val scrim = Paint().apply {
                shader = LinearGradient(
                    0f, dst.bottom - 240f, 0f, dst.bottom,
                    Color.TRANSPARENT, Color.argb(190, 5, 19, 16), Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(dst.left, dst.bottom - 240f, dst.right, dst.bottom, scrim)
        }
        canvas.restore()
    }

    /**
     * Loads a photo from ANY supported source:
     * 1. Remote `https://` / `http://` venue gallery URL (downloaded cleanly on IO thread)
     * 2. Android `content://` URI (user picked from device gallery)
     * 3. Local app-private file path
     */
    private fun decodePhotoBitmap(context: Context?, source: String?, targetW: Int, targetH: Int): Bitmap? {
        val raw = source?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return when {
            raw.startsWith("https://", ignoreCase = true) || raw.startsWith("http://", ignoreCase = true) -> {
                decodeRemoteBitmap(raw, targetW, targetH)
            }
            raw.startsWith("content://", ignoreCase = true) -> {
                if (context == null) return null
                decodeContentUriBitmap(context, Uri.parse(raw), targetW, targetH)
            }
            else -> decodeLocalBitmap(raw, targetW, targetH)
        }
    }

    private fun decodeRemoteBitmap(url: String, targetW: Int, targetH: Int): Bitmap? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "StarNook/1.1.2 (Android)")
                .header("Accept", "image/webp,image/jpeg,image/png,image/*;q=0.8")
                .get()
                .build()
            remoteImageClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val bytes = resp.body?.bytes() ?: return@use null
                if (bytes.isEmpty() || bytes.size > 12 * 1024 * 1024) return@use null
                decodeByteArraySampled(bytes, targetW, targetH)
            }
        }.getOrNull()
    }

    private fun decodeContentUriBitmap(context: Context, uri: Uri, targetW: Int, targetH: Int): Bitmap? {
        return runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
            if (bytes.isEmpty() || bytes.size > 16 * 1024 * 1024) return@runCatching null
            decodeByteArraySampled(bytes, targetW, targetH)
        }.getOrNull()
    }

    private fun decodeByteArraySampled(bytes: ByteArray, targetW: Int, targetH: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        var sample = 1
        while (opts.outWidth / sample > targetW * 2 && opts.outHeight / sample > targetH * 2) {
            sample *= 2
        }
        return BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample },
        )
    }

    private fun decodeLocalBitmap(path: String, targetW: Int, targetH: Int): Bitmap? {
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
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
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
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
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
