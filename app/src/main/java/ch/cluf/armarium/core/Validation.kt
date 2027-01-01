package ch.cluf.armarium.core

import ch.cluf.armarium.data.model.CompartmentInput
import ch.cluf.armarium.data.model.CompartmentKind
import ch.cluf.armarium.data.model.ItemCondition
import ch.cluf.armarium.data.model.ItemInput
import ch.cluf.armarium.data.model.ItemStatus
import ch.cluf.armarium.data.model.WardrobeInput

class ValidationException(message: String) : Exception(message)

class NotFoundException(message: String) : Exception(message)

/** Validated, trimmed wardrobe fields ready to be written. */
data class CleanWardrobe(
    val name: String,
    val location: String?,
)

/** Validated compartment fields; a null [name] means "use the localized default label". */
data class CleanCompartment(
    val name: String?,
    val kind: CompartmentKind,
)

/** Validated, trimmed clothing fields ready to be written. */
data class CleanItem(
    val name: String, val category: Category,
    val brand: String?, val size: String?, val color: String?, val material: String?,
    val condition: ItemCondition, val seasons: Int, val care: String?, val notes: String?,
    val quantity: Int, val compartmentId: Long?, val status: ItemStatus,
    val purchaseDate: String?, val purchasePrice: Double?, val purchaseCurrency: String?,
    val purchasePlace: String?,
    val askingPrice: Double?, val askingCurrency: String?,
    val saleDate: String?, val salePrice: Double?, val saleCurrency: String?, val saleChannel: String?,
)

/**
 * Field limits and business rules applied by the repository before any write.
 * Pure JVM logic, shared with the backup validator.
 */
object Validation {
    const val NAME_MAX = 200
    const val SHORT_TEXT_MAX = 100 // brand, color, material, purchase place, sale channel, wardrobe/zone name
    const val SIZE_MAX = 50
    const val CARE_MAX = 2_000
    const val NOTES_MAX = 10_000

    const val QUANTITY_MIN = 1
    const val QUANTITY_MAX = 999

    const val MAX_WARDROBES = 100
    const val MAX_COMPARTMENTS_PER_WARDROBE = 50
    const val MAX_PHOTOS_PER_ITEM = 10

    fun trimmedOrNull(value: String?): String? {
        val trimmed = value?.trim().orEmpty()
        return trimmed.ifEmpty { null }
    }

    fun requireName(value: String, field: String = "name", max: Int = NAME_MAX): String {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) throw ValidationException("$field is required")
        checkLength(trimmed, field, max)
        return trimmed
    }

    fun checkLength(value: String?, field: String, max: Int) {
        if (value != null && value.length > max) {
            throw ValidationException("$field must be at most $max characters")
        }
    }

    /** Trims [value], maps blank to null and enforces [max] characters. */
    fun optionalText(value: String?, field: String, max: Int): String? {
        val trimmed = trimmedOrNull(value) ?: return null
        checkLength(trimmed, field, max)
        return trimmed
    }

    fun checkQuantity(quantity: Int) {
        if (quantity < QUANTITY_MIN || quantity > QUANTITY_MAX) {
            throw ValidationException("quantity must be between $QUANTITY_MIN and $QUANTITY_MAX")
        }
    }

    fun checkSeasons(seasons: Int) {
        if (!Seasons.isValid(seasons)) {
            throw ValidationException("seasons must be between 0 and ${Seasons.ALL}")
        }
    }

    /** Prices are null or a finite number greater than or equal to zero. */
    fun checkPrice(price: Double?, field: String) {
        if (price == null) return
        if (price.isNaN() || price.isInfinite() || price < 0.0) {
            throw ValidationException("$field must be a non-negative number")
        }
    }

    /**
     * Currency stored alongside a price: null when the price is absent,
     * otherwise the explicit code (validated; an invalid non-blank code is
     * rejected) or [defaultCurrency] (e.g. `prefs.defaultCurrency`, sanitized).
     */
    fun resolveCurrency(price: Double?, currency: String?, defaultCurrency: String): String? {
        if (price == null) return null
        val explicit = Currencies.normalize(currency)
        if (explicit != null) return Currencies.requireValid(explicit)
        return Currencies.sanitize(defaultCurrency)
    }

    /** Blank becomes null; any other value must be a valid `YYYY-MM-DD` date. */
    fun checkDate(value: String?, field: String): String? = Dates.requireDateOrNull(value, field)

    /** A wear date must be a valid `YYYY-MM-DD` date not after [today]. */
    fun checkWornOn(date: String, today: String = Dates.today()): String {
        val trimmed = date.trim()
        if (!Dates.isValidDate(trimmed)) {
            throw ValidationException("wornOn must be a YYYY-MM-DD date")
        }
        if (!Dates.isNotFutureDate(trimmed, today)) {
            throw ValidationException("wornOn cannot be in the future")
        }
        return trimmed
    }

    fun cleanWardrobe(input: WardrobeInput): CleanWardrobe {
        val name = requireName(input.name, "name", SHORT_TEXT_MAX)
        val location = optionalText(input.location, "location", SHORT_TEXT_MAX)
        return CleanWardrobe(name = name, location = location)
    }

    fun cleanCompartment(input: CompartmentInput): CleanCompartment {
        val name = optionalText(input.name, "name", SHORT_TEXT_MAX)
        return CleanCompartment(name = name, kind = input.kind)
    }

    fun cleanItem(input: ItemInput, defaultCurrency: String): CleanItem {
        val name = requireName(input.name, "name", NAME_MAX)
        checkQuantity(input.quantity)
        checkSeasons(input.seasons)
        checkPrice(input.purchasePrice, "purchasePrice")
        checkPrice(input.askingPrice, "askingPrice")
        checkPrice(input.salePrice, "salePrice")
        val brand = optionalText(input.brand, "brand", SHORT_TEXT_MAX)
        val size = optionalText(input.size, "size", SIZE_MAX)
        val color = optionalText(input.color, "color", SHORT_TEXT_MAX)
        val material = optionalText(input.material, "material", SHORT_TEXT_MAX)
        val care = optionalText(input.care, "care", CARE_MAX)
        val notes = optionalText(input.notes, "notes", NOTES_MAX)
        val purchasePlace = optionalText(input.purchasePlace, "purchasePlace", SHORT_TEXT_MAX)
        val saleChannel = optionalText(input.saleChannel, "saleChannel", SHORT_TEXT_MAX)
        val purchaseDate = checkDate(input.purchaseDate, "purchaseDate")
        val saleDate = checkDate(input.saleDate, "saleDate")
        val purchaseCurrency = resolveCurrency(input.purchasePrice, input.purchaseCurrency, defaultCurrency)
        val askingCurrency = resolveCurrency(input.askingPrice, input.askingCurrency, defaultCurrency)
        val saleCurrency = resolveCurrency(input.salePrice, input.saleCurrency, defaultCurrency)
        return CleanItem(
            name = name,
            category = input.category,
            brand = brand,
            size = size,
            color = color,
            material = material,
            condition = input.condition,
            seasons = input.seasons,
            care = care,
            notes = notes,
            quantity = input.quantity,
            compartmentId = input.compartmentId,
            status = input.status,
            purchaseDate = purchaseDate,
            purchasePrice = input.purchasePrice,
            purchaseCurrency = purchaseCurrency,
            purchasePlace = purchasePlace,
            askingPrice = input.askingPrice,
            askingCurrency = askingCurrency,
            saleDate = saleDate,
            salePrice = input.salePrice,
            saleCurrency = saleCurrency,
            saleChannel = saleChannel,
        )
    }
}
