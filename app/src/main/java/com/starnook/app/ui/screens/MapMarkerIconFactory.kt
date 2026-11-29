package com.starnook.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.starnook.app.domain.model.PlaceCategory
import org.maplibre.android.maps.Style

/**
 * Generates crisp, high-DPI modern teardrop map pin bitmaps with bespoke category glyphs,
 * distinct golden bookmark overlays for Saved places, and highlighted selected states.
 */
object MapMarkerIconFactory {

    private data class PinPalette(
        val topHex: Int,
        val bottomHex: Int,
    )

    private fun paletteFor(category: PlaceCategory): PinPalette = when (category) {
        PlaceCategory.CAFE -> PinPalette(0xFF6F4732.toInt(), 0xFF472B1C.toInt())       // Warm Espresso
        PlaceCategory.RESTAURANT -> PinPalette(0xFF14725B.toInt(), 0xFF0A4336.toInt()) // Deep Emerald
        PlaceCategory.BAKERY -> PinPalette(0xFFE08C24.toInt(), 0xFFB0620E.toInt())     // Golden Crust
        PlaceCategory.DESSERT -> PinPalette(0xFFD64B7B.toInt(), 0xFF9C2952.toInt())    // Berry Rose
        PlaceCategory.ROOFTOP -> PinPalette(0xFF3A5FA0.toInt(), 0xFF1E3769.toInt())    // Twilight Indigo
        PlaceCategory.STREET_FOOD -> PinPalette(0xFFE55934.toInt(), 0xFFB33818.toInt())// Terracotta Spice
        PlaceCategory.BRUNCH -> PinPalette(0xFF5D8A58.toInt(), 0xFF395C36.toInt())     // Sage Olive
    }

    fun iconIdFor(
        category: PlaceCategory,
        isSaved: Boolean,
        isVisited: Boolean,
        isSelected: Boolean,
    ): String {
        val state = when {
            isSelected -> "sel"
            isSaved -> "saved"
            isVisited -> "visited"
            else -> "std"
        }
        return "pin_${category.name.lowercase()}_$state"
    }

    fun ensureRegistered(style: Style, density: Float) {
        val sampleId = iconIdFor(PlaceCategory.CAFE, isSaved = false, isVisited = false, isSelected = false)
        if (style.getImage(sampleId) != null) return

        val scale = density.coerceIn(1.5f, 3.5f)
        for (category in PlaceCategory.entries) {
            style.addImage(
                iconIdFor(category, isSaved = false, isVisited = false, isSelected = false),
                createPinBitmap(category, isSaved = false, isVisited = false, isSelected = false, scale = scale),
            )
            style.addImage(
                iconIdFor(category, isSaved = true, isVisited = false, isSelected = false),
                createPinBitmap(category, isSaved = true, isVisited = false, isSelected = false, scale = scale),
            )
            style.addImage(
                iconIdFor(category, isSaved = false, isVisited = true, isSelected = false),
                createPinBitmap(category, isSaved = false, isVisited = true, isSelected = false, scale = scale),
            )
            style.addImage(
                iconIdFor(category, isSaved = false, isVisited = false, isSelected = true),
                createPinBitmap(category, isSaved = false, isVisited = false, isSelected = true, scale = scale),
            )
        }
    }

    private fun createPinBitmap(
        category: PlaceCategory,
        isSaved: Boolean,
        isVisited: Boolean,
        isSelected: Boolean,
        scale: Float,
    ): Bitmap {
        val baseW = if (isSelected) 46f else if (isSaved) 42f else 36f
        val baseH = if (isSelected) 56f else if (isSaved) 51f else 44f
        val w = (baseW * scale).toInt()
        val h = (baseH * scale).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val cx = w / 2f
        val radius = (if (isSelected) 17.5f else if (isSaved) 15.8f else 13.8f) * scale
        val cy = (if (isSelected) 21.5f else if (isSaved) 19.8f else 17.5f) * scale
        val tipY = h - 3.0f * scale

        // 1. Soft ground shadow ellipse
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(65, 0, 0, 0)
            style = Paint.Style.FILL
        }
        canvas.drawOval(
            RectF(cx - radius * 0.55f, tipY - 2.2f * scale, cx + radius * 0.55f, tipY + 2.0f * scale),
            shadowPaint,
        )

        // 2. Selected outer glow halo
        if (isSelected) {
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x5506D6A0
                style = Paint.Style.FILL
            }
            canvas.drawCircle(cx, cy, radius + 4.5f * scale, haloPaint)
        }

        // 3. Teardrop silhouette path
        val pinPath = Path().apply {
            val arcRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            addArc(arcRect, 145f, 250f)
            quadTo(cx + radius * 0.45f, cy + radius * 1.15f, cx, tipY)
            quadTo(cx - radius * 0.45f, cy + radius * 1.15f, cx - radius * 0.82f, cy + radius * 0.57f)
            close()
        }

        val palette = paletteFor(category)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                cx,
                cy - radius,
                cx,
                tipY,
                palette.topHex,
                palette.bottomHex,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(pinPath, fillPaint)

        // 4. Crisp border stroke (Gold for Saved, Bright Mint for Selected, White otherwise)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (if (isSelected || isSaved) 2.5f else 2.0f) * scale
            color = when {
                isSelected -> 0xFF06D6A0.toInt()
                isSaved -> 0xFFFFC94D.toInt()
                isVisited -> 0xFF52E5B7.toInt()
                else -> Color.WHITE
            }
        }
        canvas.drawPath(pinPath, strokePaint)

        // 5. Category vector glyph in center of circle
        val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 1.85f * scale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val glyphFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val r = radius * 0.48f
        drawCategoryGlyph(canvas, category, cx, cy, r, scale, glyphPaint, glyphFill)

        // 6. Distinct corner badge for Saved (Gold Bookmark) or Visited (Emerald Check)
        if (isSaved || isVisited) {
            val badgeR = 5.8f * scale
            val bx = cx + radius * 0.68f
            val by = cy - radius * 0.68f
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isSaved) 0xFFFFB703.toInt() else 0xFF06D6A0.toInt()
                style = Paint.Style.FILL
            }
            val badgeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 1.4f * scale
            }
            canvas.drawCircle(bx, by, badgeR, badgeBg)
            canvas.drawCircle(bx, by, badgeR, badgeBorder)

            if (isSaved) {
                // Crisp mini bookmark ribbon icon inside gold badge
                val bm = Path().apply {
                    val bw = 2.6f * scale
                    val bh = 3.4f * scale
                    moveTo(bx - bw, by - bh)
                    lineTo(bx + bw, by - bh)
                    lineTo(bx + bw, by + bh)
                    lineTo(bx, by + bh * 0.35f)
                    lineTo(bx - bw, by + bh)
                    close()
                }
                canvas.drawPath(bm, glyphFill)
            } else {
                // Crisp mini checkmark inside emerald badge
                val ck = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF073B30.toInt()
                    style = Paint.Style.STROKE
                    strokeWidth = 1.6f * scale
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                val p = Path().apply {
                    moveTo(bx - 2.4f * scale, by + 0.1f * scale)
                    lineTo(bx - 0.5f * scale, by + 2.0f * scale)
                    lineTo(bx + 2.7f * scale, by - 1.9f * scale)
                }
                canvas.drawPath(p, ck)
            }
        }

        return bmp
    }

    private fun drawCategoryGlyph(
        canvas: Canvas,
        category: PlaceCategory,
        cx: Float,
        cy: Float,
        r: Float,
        scale: Float,
        stroke: Paint,
        fill: Paint,
    ) {
        when (category) {
            PlaceCategory.CAFE -> {
                // Modern coffee cup + handle + saucer
                val cup = RectF(cx - r * 0.85f, cy - r * 0.45f, cx + r * 0.55f, cy + r * 0.75f)
                canvas.drawRoundRect(cup, 2.5f * scale, 2.5f * scale, fill)
                val handle = RectF(cx + r * 0.35f, cy - r * 0.25f, cx + r * 1.05f, cy + r * 0.42f)
                canvas.drawArc(handle, -90f, 180f, false, stroke)
                canvas.drawLine(cx - r * 0.95f, cy + r * 0.98f, cx + r * 0.75f, cy + r * 0.98f, stroke)
                // Steam wisps
                canvas.drawLine(cx - r * 0.32f, cy - r * 0.72f, cx - r * 0.20f, cy - r * 1.05f, stroke)
                canvas.drawLine(cx + r * 0.12f, cy - r * 0.72f, cx + r * 0.24f, cy - r * 1.05f, stroke)
            }

            PlaceCategory.RESTAURANT -> {
                // Fork (left) + Knife (right)
                val fx = cx - r * 0.42f
                canvas.drawLine(fx, cy - r * 0.95f, fx, cy + r * 0.95f, stroke)
                canvas.drawLine(fx - r * 0.32f, cy - r * 0.95f, fx - r * 0.32f, cy - r * 0.15f, stroke)
                canvas.drawLine(fx + r * 0.32f, cy - r * 0.95f, fx + r * 0.32f, cy - r * 0.15f, stroke)
                canvas.drawLine(fx - r * 0.32f, cy - r * 0.15f, fx + r * 0.32f, cy - r * 0.15f, stroke)

                val kx = cx + r * 0.45f
                canvas.drawLine(kx, cy - r * 0.95f, kx, cy + r * 0.95f, stroke)
                val blade = Path().apply {
                    moveTo(kx, cy - r * 0.98f)
                    quadTo(kx + r * 0.55f, cy - r * 0.55f, kx + r * 0.38f, cy + r * 0.08f)
                    lineTo(kx, cy + r * 0.08f)
                    close()
                }
                canvas.drawPath(blade, fill)
            }

            PlaceCategory.BAKERY -> {
                // Croissant crescent silhouette
                val body = Path().apply {
                    moveTo(cx - r * 1.05f, cy + r * 0.35f)
                    quadTo(cx, cy - r * 1.15f, cx + r * 1.05f, cy + r * 0.35f)
                    quadTo(cx + r * 0.55f, cy + r * 0.72f, cx, cy + r * 0.42f)
                    quadTo(cx - r * 0.55f, cy + r * 0.72f, cx - r * 1.05f, cy + r * 0.35f)
                    close()
                }
                canvas.drawPath(body, fill)
                val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFB0620E.toInt()
                    style = Paint.Style.STROKE
                    strokeWidth = 1.3f * scale
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawLine(cx - r * 0.36f, cy - r * 0.38f, cx - r * 0.22f, cy + r * 0.40f, cutPaint)
                canvas.drawLine(cx + r * 0.36f, cy - r * 0.38f, cx + r * 0.22f, cy + r * 0.40f, cutPaint)
            }

            PlaceCategory.DESSERT -> {
                // Ice cream cone + scoop
                canvas.drawCircle(cx, cy - r * 0.42f, r * 0.56f, fill)
                val cone = Path().apply {
                    moveTo(cx - r * 0.46f, cy - r * 0.02f)
                    lineTo(cx + r * 0.46f, cy - r * 0.02f)
                    lineTo(cx, cy + r * 1.05f)
                    close()
                }
                canvas.drawPath(cone, fill)
            }

            PlaceCategory.ROOFTOP -> {
                // 4-point twilight star / rooftop sparkle
                val star = Path().apply {
                    moveTo(cx, cy - r * 1.08f)
                    quadTo(cx + r * 0.14f, cy - r * 0.14f, cx + r * 1.08f, cy)
                    quadTo(cx + r * 0.14f, cy + r * 0.14f, cx, cy + r * 1.08f)
                    quadTo(cx - r * 0.14f, cy + r * 0.14f, cx - r * 1.08f, cy)
                    quadTo(cx - r * 0.14f, cy - r * 0.14f, cx, cy - r * 1.08f)
                    close()
                }
                canvas.drawPath(star, fill)
            }

            PlaceCategory.STREET_FOOD -> {
                // Stylized grill flame
                val flame = Path().apply {
                    moveTo(cx + r * 0.08f, cy - r * 1.05f)
                    quadTo(cx + r * 0.92f, cy - r * 0.18f, cx + r * 0.65f, cy + r * 0.55f)
                    quadTo(cx + r * 0.35f, cy + r * 1.02f, cx, cy + r * 1.02f)
                    quadTo(cx - r * 0.78f, cy + r * 0.95f, cx - r * 0.72f, cy + r * 0.20f)
                    quadTo(cx - r * 0.66f, cy - r * 0.40f, cx + r * 0.08f, cy - r * 1.05f)
                    close()
                }
                canvas.drawPath(flame, fill)
            }

            PlaceCategory.BRUNCH -> {
                // Sun over horizon / brunch plate
                canvas.drawCircle(cx, cy - r * 0.10f, r * 0.52f, fill)
                canvas.drawLine(cx - r * 0.95f, cy + r * 0.72f, cx + r * 0.95f, cy + r * 0.72f, stroke)
                canvas.drawLine(cx, cy - r * 1.02f, cx, cy - r * 0.80f, stroke)
                canvas.drawLine(cx - r * 0.78f, cy - r * 0.68f, cx - r * 0.58f, cy - r * 0.52f, stroke)
                canvas.drawLine(cx + r * 0.78f, cy - r * 0.68f, cx + r * 0.58f, cy - r * 0.52f, stroke)
            }
        }
    }
}
