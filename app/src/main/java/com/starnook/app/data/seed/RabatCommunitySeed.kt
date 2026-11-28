package com.starnook.app.data.seed

import com.starnook.app.domain.model.PlaceComment

/**
 * Initial curated review highlights for Rabat cafés and restaurants derived from
 * public city & dining guides so new users immediately discover helpful context
 * around dishes, ambiance, and seating before local community reviews grow.
 */
object RabatCommunitySeed {
    const val CURRENT_SEED_VERSION = 1

    fun initialRabatComments(): List<PlaceComment> = listOf(
        PlaceComment(
            id = "seed-rabat-cmt-1",
            placeId = "osm-node-2872956210",
            authorName = "Rabat City Guide",
            authorHandle = "@rabat.guides",
            body = "Best visited late afternoon for panoramic Bouregreg river views from the blue-and-white tiled terrace. Serves mint tea and almond pastries (no full meals).",
            createdAtEpochMs = 1763500000000L,
        ),
        PlaceComment(
            id = "seed-rabat-cmt-2",
            placeId = "osm-node-820325892",
            authorName = "Hassan Foodies",
            authorHandle = "@hassan.table",
            body = "Rated 4.9/5 by locals — the garden courtyard behind the French Institute is peaceful and the Brittany buckwheat galettes & salted caramel crêpes are standout.",
            createdAtEpochMs = 1763495000000L,
        ),
        PlaceComment(
            id = "seed-rabat-cmt-3",
            placeId = "osm-node-1153033252",
            authorName = "Medina Explorer",
            authorHandle = "@medina.notes",
            body = "Generous family-style tagines and Friday couscous near Bab El Had. Evening oud & darbuka music plus theatrical high-poured mint tea.",
            createdAtEpochMs = 1763490000000L,
        ),
        PlaceComment(
            id = "seed-rabat-cmt-4",
            placeId = "osm-node-3980689783",
            authorName = "Marina Walks",
            authorHandle = "@bouregreg.sunset",
            body = "Unique wooden boat setting right below the Oudayas. Great for sunset views over the water and Sunday brunch; arrive early on weekends for riverfront tables.",
            createdAtEpochMs = 1763485000000L,
        ),
        PlaceComment(
            id = "seed-rabat-cmt-5",
            placeId = "rabat-curated-the-jeff-cafe",
            authorName = "Hay Riad Coffee",
            authorHandle = "@hayriad.daily",
            body = "One of the highest-rated spots in Rabat (4.8/5 across 1.3k+ reviews) — crisp espresso, comfortable seating for laptops, and attentive service.",
            createdAtEpochMs = 1763480000000L,
        ),
        PlaceComment(
            id = "seed-rabat-cmt-6",
            placeId = "rabat-curated-dinarjat",
            authorName = "Heritage Dining",
            authorHandle = "@rabat.evening",
            body = "Set inside a restored 1908 Arab-Andalusian residence. Candlelit ambiance with live classical oud and sophisticated Fassi pigeon pastilla.",
            createdAtEpochMs = 1763475000000L,
        ),
        PlaceComment(
            id = "seed-rabat-cmt-7",
            placeId = "rabat-curated-dar-zaki",
            authorName = "Medina Explorer",
            authorHandle = "@medina.notes",
            body = "Hidden riad courtyard tucked off a quiet medina lane. Warm, home-cooked Moroccan tagines with romantic evening lighting.",
            createdAtEpochMs = 1763470000000L,
        ),
        PlaceComment(
            id = "seed-rabat-cmt-8",
            placeId = "rabat-curated-yamal-acham",
            authorName = "Agdal Eats",
            authorHandle = "@agdal.bites",
            body = "Always lively on Avenue Fal Ould Oumeir — fast service, flavorful Syrian chicken shawarma, creamy hummus, and fresh falafel.",
            createdAtEpochMs = 1763465000000L,
        ),
        PlaceComment(
            id = "seed-rabat-cmt-9",
            placeId = "osm-node-3945689600",
            authorName = "Quartier Admin Table",
            authorHandle = "@rabat.pasta",
            body = "Widely praised Italian trattoria with a colorful terrace, fresh handmade pasta, and crispy thin-crust pizzas.",
            createdAtEpochMs = 1763460000000L,
        ),
        PlaceComment(
            id = "seed-rabat-cmt-10",
            placeId = "osm-node-2122740204",
            authorName = "Rabat Nights",
            authorHandle = "@hassan.jazz",
            body = "Cozy plant-filled terrace and live jazz evenings in Hassan. Beef skewers with Roquefort sauce and tarte Tatin are local favorites.",
            createdAtEpochMs = 1763455000000L,
        ),
        PlaceComment(
            id = "seed-rabat-cmt-11",
            placeId = "osm-node-3413975982",
            authorName = "Av. Mohammed V",
            authorHandle = "@centreville.cafes",
            body = "Historic Art Deco balcony inside Cinéma Renaissance — inspiring spot for morning coffee overlooking the green pedestrian boulevard.",
            createdAtEpochMs = 1763450000000L,
        ),
        PlaceComment(
            id = "seed-rabat-cmt-12",
            placeId = "rabat-curated-villa-mandarine",
            authorName = "Souissi Mornings",
            authorHandle = "@souissi.gardens",
            body = "Serene breakfast and afternoon tea surrounded by private orange groves away from the city buzz.",
            createdAtEpochMs = 1763445000000L,
        ),
    )
}
