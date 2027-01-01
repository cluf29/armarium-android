package ch.cluf.armarium.core

/** Category groups used to organize the taxonomy and statistics. */
enum class CategoryFamily {
    TOPS,
    BOTTOMS,
    DRESSES,
    OUTERWEAR,
    UNDERWEAR_SOCKS,
    SLEEP,
    SPORT,
    SHOES,
    ACCESSORIES,
    OTHER,
}

/** Which kind of size suggestions apply to a category. */
enum class SizeKind {
    LETTER,
    SHOE_EU,
    WAIST_LENGTH,
    ONE_SIZE,
}

/**
 * Fixed clothing taxonomy. [wire] is the stable storage/backup identifier;
 * localized labels live in the UI layer.
 */
enum class Category(val wire: String, val family: CategoryFamily, val sizeKind: SizeKind) {
    T_SHIRT("tshirt", CategoryFamily.TOPS, SizeKind.LETTER),
    SHIRT("shirt", CategoryFamily.TOPS, SizeKind.LETTER),
    SWEATER("sweater", CategoryFamily.TOPS, SizeKind.LETTER),
    HOODIE("hoodie", CategoryFamily.TOPS, SizeKind.LETTER),
    PANTS("pants", CategoryFamily.BOTTOMS, SizeKind.WAIST_LENGTH),
    JEANS("jeans", CategoryFamily.BOTTOMS, SizeKind.WAIST_LENGTH),
    SHORTS("shorts", CategoryFamily.BOTTOMS, SizeKind.WAIST_LENGTH),
    SKIRT("skirt", CategoryFamily.BOTTOMS, SizeKind.LETTER),
    DRESS("dress", CategoryFamily.DRESSES, SizeKind.LETTER),
    JACKET("jacket", CategoryFamily.OUTERWEAR, SizeKind.LETTER),
    COAT("coat", CategoryFamily.OUTERWEAR, SizeKind.LETTER),
    SUIT("suit", CategoryFamily.OUTERWEAR, SizeKind.LETTER),
    UNDERWEAR("underwear", CategoryFamily.UNDERWEAR_SOCKS, SizeKind.LETTER),
    SOCKS("socks", CategoryFamily.UNDERWEAR_SOCKS, SizeKind.ONE_SIZE),
    PAJAMAS("pajamas", CategoryFamily.SLEEP, SizeKind.LETTER),
    SPORT("sport", CategoryFamily.SPORT, SizeKind.LETTER),
    SWIMSUIT("swimsuit", CategoryFamily.SPORT, SizeKind.LETTER),
    SHOES("shoes", CategoryFamily.SHOES, SizeKind.SHOE_EU),
    BOOTS("boots", CategoryFamily.SHOES, SizeKind.SHOE_EU),
    SNEAKERS("sneakers", CategoryFamily.SHOES, SizeKind.SHOE_EU),
    SANDALS("sandals", CategoryFamily.SHOES, SizeKind.SHOE_EU),
    BAG("bag", CategoryFamily.ACCESSORIES, SizeKind.ONE_SIZE),
    BELT("belt", CategoryFamily.ACCESSORIES, SizeKind.WAIST_LENGTH),
    SCARF("scarf", CategoryFamily.ACCESSORIES, SizeKind.ONE_SIZE),
    HAT("hat", CategoryFamily.ACCESSORIES, SizeKind.ONE_SIZE),
    GLOVES("gloves", CategoryFamily.ACCESSORIES, SizeKind.ONE_SIZE),
    JEWELRY("jewelry", CategoryFamily.ACCESSORIES, SizeKind.ONE_SIZE),
    WATCH("watch", CategoryFamily.ACCESSORIES, SizeKind.ONE_SIZE),
    GLASSES("glasses", CategoryFamily.ACCESSORIES, SizeKind.ONE_SIZE),
    OTHER("other", CategoryFamily.OTHER, SizeKind.ONE_SIZE);

    companion object {
        val ALL: List<Category> = entries.toList()

        fun fromWire(value: String?): Category? = entries.firstOrNull { it.wire == value }

        /** Resolves a stored/imported wire value or throws [ValidationException]. */
        fun requireWire(value: String): Category =
            fromWire(value) ?: throw ValidationException("Unknown category '$value'")
    }
}
