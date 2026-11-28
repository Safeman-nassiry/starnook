package com.starnook.app.ui.feed

import androidx.annotation.DrawableRes
import com.starnook.app.R
import com.starnook.app.domain.model.Place

data class FeaturedPostHighlight(
    val placeId: String,
    val authorName: String,
    val authorHandle: String,
    val authorInitials: String,
    val caption: String,
    val highlightDish: String,
    @DrawableRes val drawableRes: Int,
    val baseApplauseCount: Int,
    val timeAgoLabel: String,
)

object FeaturedExperienceFeed {

    val highlights: List<FeaturedPostHighlight> = listOf(
        FeaturedPostHighlight(
            placeId = "osm-node-2872956210", // Café des Oudayas (Café Maure), Rabat
            authorName = "Rabat City Guide",
            authorHandle = "@rabat.guides",
            authorInitials = "RG",
            caption = "Cliffside blue-and-white tables inside Kasbah des Oudayas overlooking the Bouregreg river. Classic mint tea & warm almond pastries in the Atlantic breeze.",
            highlightDish = "Mint Tea & Kaab El Ghazal · ★ 4.1",
            drawableRes = R.drawable.post_rooftop_tangier,
            baseApplauseCount = 412,
            timeAgoLabel = "Rabat · Kasbah des Oudayas",
        ),
        FeaturedPostHighlight(
            placeId = "osm-node-820325892", // Ty Potes, Rabat
            authorName = "Salma Benali",
            authorHandle = "@salma.tastes",
            authorInitials = "SB",
            caption = "Leafy 1930s courtyard garden in Hassan behind the French Institute. Crisp Brittany buckwheat galettes & salted caramel crêpes.",
            highlightDish = "Buckwheat Galette & Crêpe · ★ 4.9",
            drawableRes = R.drawable.post_brunch_rabat,
            baseApplauseCount = 328,
            timeAgoLabel = "Rabat · Hassan",
        ),
        FeaturedPostHighlight(
            placeId = "rabat-curated-the-jeff-cafe", // The Jeff Café, Hay Riad
            authorName = "Karim Tazi",
            authorHandle = "@rabat.mornings",
            authorInitials = "KT",
            caption = "Hay Riad's busiest specialty coffee & brunch spot — velvety iced lattes, poached egg avocado toast, and warm laptop-friendly seating.",
            highlightDish = "Avocado Toast & Iced Latte · ★ 4.8",
            drawableRes = R.drawable.post_cafe_marrakech,
            baseApplauseCount = 294,
            timeAgoLabel = "Rabat · Hay Riad",
        ),
        FeaturedPostHighlight(
            placeId = "osm-node-1153033252", // Dar Naji, Rabat
            authorName = "Medina Explorer",
            authorHandle = "@medina.notes",
            authorInitials = "ME",
            caption = "Right by Bab El Had: slow-cooked lamb tagine with prunes, Friday couscous, and theatrical high-poured mint tea with evening oud music.",
            highlightDish = "Prune & Almond Lamb Tagine · ★ 4.5",
            drawableRes = R.drawable.post_fes_riad,
            baseApplauseCount = 365,
            timeAgoLabel = "Rabat · Bab El Had",
        ),
        FeaturedPostHighlight(
            placeId = "osm-node-3980689783", // Le Dhow, Rabat
            authorName = "Nadia Chraibi",
            authorHandle = "@bouregreg.sunset",
            authorInitials = "NC",
            caption = "Golden hour aboard the wooden dhow docked below the Oudayas. River breeze, grilled Atlantic sea bass, and Sunday brunch on deck.",
            highlightDish = "Grilled Sea Bass & River Views · ★ 4.3",
            drawableRes = R.drawable.post_rooftop_tangier,
            baseApplauseCount = 241,
            timeAgoLabel = "Rabat · Marina Bouregreg",
        ),
        FeaturedPostHighlight(
            placeId = "osm-node-516618742", // La Sqala, Casablanca
            authorName = "Youssef El Amrani",
            authorHandle = "@casa.table",
            authorInitials = "YE",
            caption = "Morning light hitting marble tables with warm almond croissants & flat white. Still one of the most iconic stops in Casablanca.",
            highlightDish = "Almond Croissant & Flat White",
            drawableRes = R.drawable.post_bakery_casablanca,
            baseApplauseCount = 312,
            timeAgoLabel = "Trending in Casablanca · 4h",
        ),
        FeaturedPostHighlight(
            placeId = "osm-node-660578084", // Zwin Zwin café, Marrakech
            authorName = "Lina Berrada",
            authorHandle = "@marrakech.nook",
            authorInitials = "LB",
            caption = "Golden hour inside Marrakech medina — emerald zellige courtyard, banana leaves overhead, and iced matcha that actually tastes crisp.",
            highlightDish = "Iced Matcha & Double Espresso",
            drawableRes = R.drawable.post_cafe_marrakech,
            baseApplauseCount = 248,
            timeAgoLabel = "Trending in Marrakech · 2h",
        ),
        FeaturedPostHighlight(
            placeId = "osm-node-1054617734", // Yacout, Agadir
            authorName = "Omar Mansouri",
            authorHandle = "@agadir.sun",
            authorInitials = "OM",
            caption = "Roasted pistachio & fresh fig gelato drizzled with raw honeycomb by the Agadir coast after an ocean walk.",
            highlightDish = "Pistachio & Fig Honeycomb Gelato",
            drawableRes = R.drawable.post_dessert_agadir,
            baseApplauseCount = 142,
            timeAgoLabel = "Trending in Agadir · 1d",
        ),
    )

    private val byPlaceId: Map<String, FeaturedPostHighlight> = highlights.associateBy { it.placeId }

    fun highlightFor(placeId: String): FeaturedPostHighlight? = byPlaceId[placeId]

    /**
     * Fallback visual drawable so every discovery post renders crisp imagery if desired,
     * prioritizing exact featured post photos first.
     */
    @DrawableRes
    fun fallbackDrawableFor(place: Place): Int? = byPlaceId[place.id]?.drawableRes
}
