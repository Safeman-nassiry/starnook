package com.starnook.app.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.starnook.app.R
import com.starnook.app.domain.model.AuthProvider
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.domain.model.RankingTier

@Composable
fun PlaceCategory.localizedName(): String = stringResource(
    when (this) {
        PlaceCategory.CAFE -> R.string.cat_cafe
        PlaceCategory.RESTAURANT -> R.string.cat_restaurant
        PlaceCategory.BAKERY -> R.string.cat_bakery
        PlaceCategory.DESSERT -> R.string.cat_dessert
        PlaceCategory.BRUNCH -> R.string.cat_brunch
        PlaceCategory.STREET_FOOD -> R.string.cat_street_food
        PlaceCategory.ROOFTOP -> R.string.cat_rooftop
    },
)

@Composable
fun PlaceCategory.localizedPluralName(): String = stringResource(
    when (this) {
        PlaceCategory.CAFE -> R.string.cat_cafe_plural
        PlaceCategory.RESTAURANT -> R.string.cat_restaurant_plural
        PlaceCategory.BAKERY -> R.string.cat_bakery_plural
        PlaceCategory.DESSERT -> R.string.cat_dessert_plural
        PlaceCategory.BRUNCH -> R.string.cat_brunch_plural
        PlaceCategory.STREET_FOOD -> R.string.cat_street_food_plural
        PlaceCategory.ROOFTOP -> R.string.cat_rooftop_plural
    },
)

@Composable
fun Place.localizedCategoryLabel(): String =
    allCategories().map { it.localizedName() }.joinToString(" · ")

@Composable
fun PriceTier.localizedLabel(): String = stringResource(
    when (this) {
        PriceTier.BUDGET -> R.string.price_budget
        PriceTier.MODERATE -> R.string.price_moderate
        PriceTier.UPSCALE -> R.string.price_upscale
        PriceTier.FINE_DINING -> R.string.price_fine_dining
    },
)

@Composable
fun RankingTier.localizedLabel(): String = stringResource(
    when (this) {
        RankingTier.LOVED -> R.string.tier_loved
        RankingTier.GOOD -> R.string.tier_good
        RankingTier.NOT_FOR_ME -> R.string.tier_not_for_me
    },
)

@Composable
fun RankingTier.localizedSubtitle(): String = stringResource(
    when (this) {
        RankingTier.LOVED -> R.string.tier_loved_sub
        RankingTier.GOOD -> R.string.tier_good_sub
        RankingTier.NOT_FOR_ME -> R.string.tier_not_for_me_sub
    },
)

@Composable
fun PlaceSource.localizedBadgeLabel(): String = stringResource(
    when (this) {
        PlaceSource.CURATED_OSM -> R.string.source_curated_badge
        PlaceSource.OPENSTREETMAP -> R.string.source_osm_badge
        PlaceSource.USER_ADDED -> R.string.source_user_badge
    },
)

@Composable
fun PlaceSource.localizedAttribution(): String = stringResource(
    when (this) {
        PlaceSource.CURATED_OSM -> R.string.source_curated_attr
        PlaceSource.OPENSTREETMAP -> R.string.source_osm_attr
        PlaceSource.USER_ADDED -> R.string.source_user_attr
    },
)

@Composable
fun AuthProvider.localizedDisplayName(): String = when (this) {
    AuthProvider.PHONE -> stringResource(R.string.provider_phone)
    AuthProvider.GUEST -> stringResource(R.string.provider_guest)
    AuthProvider.GOOGLE, AuthProvider.GMAIL, AuthProvider.FACEBOOK -> displayName
}
