package ch.cluf.armarium.ui.format

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ch.cluf.armarium.R
import ch.cluf.armarium.core.Category
import ch.cluf.armarium.core.CategoryFamily
import ch.cluf.armarium.core.ItemSort
import ch.cluf.armarium.core.Seasons
import ch.cluf.armarium.core.SizeKind
import ch.cluf.armarium.data.model.CompartmentKind
import ch.cluf.armarium.data.model.ItemCondition
import ch.cluf.armarium.data.model.ItemStatus
import ch.cluf.armarium.settings.ThemeMode

@StringRes
fun categoryLabelRes(category: Category): Int = when (category) {
    Category.T_SHIRT -> R.string.cat_tshirt
    Category.SHIRT -> R.string.cat_shirt
    Category.SWEATER -> R.string.cat_sweater
    Category.HOODIE -> R.string.cat_hoodie
    Category.PANTS -> R.string.cat_pants
    Category.JEANS -> R.string.cat_jeans
    Category.SHORTS -> R.string.cat_shorts
    Category.SKIRT -> R.string.cat_skirt
    Category.DRESS -> R.string.cat_dress
    Category.JACKET -> R.string.cat_jacket
    Category.COAT -> R.string.cat_coat
    Category.SUIT -> R.string.cat_suit
    Category.UNDERWEAR -> R.string.cat_underwear
    Category.SOCKS -> R.string.cat_socks
    Category.PAJAMAS -> R.string.cat_pajamas
    Category.SPORT -> R.string.cat_sport
    Category.SWIMSUIT -> R.string.cat_swimsuit
    Category.SHOES -> R.string.cat_shoes
    Category.BOOTS -> R.string.cat_boots
    Category.SNEAKERS -> R.string.cat_sneakers
    Category.SANDALS -> R.string.cat_sandals
    Category.BAG -> R.string.cat_bag
    Category.BELT -> R.string.cat_belt
    Category.SCARF -> R.string.cat_scarf
    Category.HAT -> R.string.cat_hat
    Category.GLOVES -> R.string.cat_gloves
    Category.JEWELRY -> R.string.cat_jewelry
    Category.WATCH -> R.string.cat_watch
    Category.GLASSES -> R.string.cat_glasses
    Category.OTHER -> R.string.cat_other
}

@Composable
fun categoryLabel(category: Category): String = stringResource(categoryLabelRes(category))

@Composable
fun categoryFamilyLabel(family: CategoryFamily): String = stringResource(
    when (family) {
        CategoryFamily.TOPS -> R.string.family_tops
        CategoryFamily.BOTTOMS -> R.string.family_bottoms
        CategoryFamily.DRESSES -> R.string.family_dresses
        CategoryFamily.OUTERWEAR -> R.string.family_outerwear
        CategoryFamily.UNDERWEAR_SOCKS -> R.string.family_underwear_socks
        CategoryFamily.SLEEP -> R.string.family_sleep
        CategoryFamily.SPORT -> R.string.family_sport
        CategoryFamily.SHOES -> R.string.family_shoes
        CategoryFamily.ACCESSORIES -> R.string.family_accessories
        CategoryFamily.OTHER -> R.string.family_other
    },
)

@StringRes
fun conditionLabelRes(condition: ItemCondition): Int = when (condition) {
    ItemCondition.NEW -> R.string.condition_new
    ItemCondition.GREAT -> R.string.condition_great
    ItemCondition.GOOD -> R.string.condition_good
    ItemCondition.FAIR -> R.string.condition_fair
    ItemCondition.TO_REPAIR -> R.string.condition_to_repair
}

@Composable
fun conditionLabel(condition: ItemCondition): String = stringResource(conditionLabelRes(condition))

@Composable
fun itemStatusLabel(status: ItemStatus): String = stringResource(
    when (status) {
        ItemStatus.OWNED -> R.string.status_owned
        ItemStatus.FOR_SALE -> R.string.status_for_sale
        ItemStatus.SOLD -> R.string.status_sold
        ItemStatus.GIFTED -> R.string.status_gifted
        ItemStatus.LOST -> R.string.status_lost
        ItemStatus.DISCARDED -> R.string.status_discarded
    },
)

@Composable
fun compartmentKindLabel(kind: CompartmentKind): String = stringResource(
    when (kind) {
        CompartmentKind.HANGING -> R.string.kind_hanging
        CompartmentKind.SHELF -> R.string.kind_shelf
        CompartmentKind.DRAWER -> R.string.kind_drawer
        CompartmentKind.BOX -> R.string.kind_box
        CompartmentKind.OTHER -> R.string.kind_other
    },
)

@Composable
fun seasonLabel(bit: Int): String = stringResource(
    when (bit) {
        Seasons.SPRING -> R.string.season_spring
        Seasons.SUMMER -> R.string.season_summer
        Seasons.AUTUMN -> R.string.season_autumn
        else -> R.string.season_winter
    },
)

@Composable
fun seasonsLabel(mask: Int): String {
    if (mask == 0) return stringResource(R.string.season_none)
    if (Seasons.isAll(mask)) return stringResource(R.string.season_all)
    val parts = mutableListOf<String>()
    if (Seasons.includes(mask, Seasons.SPRING)) parts += seasonLabel(Seasons.SPRING)
    if (Seasons.includes(mask, Seasons.SUMMER)) parts += seasonLabel(Seasons.SUMMER)
    if (Seasons.includes(mask, Seasons.AUTUMN)) parts += seasonLabel(Seasons.AUTUMN)
    if (Seasons.includes(mask, Seasons.WINTER)) parts += seasonLabel(Seasons.WINTER)
    return parts.joinToString(", ")
}

@Composable
fun itemSortLabel(sort: ItemSort): String = stringResource(
    when (sort) {
        ItemSort.NAME -> R.string.sort_name
        ItemSort.RECENT -> R.string.sort_recent
        ItemSort.PURCHASE_PRICE_DESC -> R.string.sort_purchase_price_desc
        ItemSort.ASKING_PRICE_DESC -> R.string.sort_asking_price_desc
        ItemSort.WORN_LEAST -> R.string.sort_worn_least
        ItemSort.WORN_MOST -> R.string.sort_worn_most
    },
)

@Composable
fun themeModeLabel(mode: ThemeMode): String = stringResource(
    when (mode) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    },
)

/** Localized size suggestions for a category's size kind. */
@Composable
fun sizeSuggestions(sizeKind: SizeKind): List<String> = when (sizeKind) {
    SizeKind.LETTER -> listOf("XS", "S", "M", "L", "XL", "XXL")
    SizeKind.SHOE_EU -> (36..48).map { it.toString() }
    SizeKind.WAIST_LENGTH -> (28..44 step 2).map { it.toString() }
    SizeKind.ONE_SIZE -> listOf(stringResource(R.string.size_one_size))
}
