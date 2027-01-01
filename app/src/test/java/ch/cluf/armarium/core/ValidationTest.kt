package ch.cluf.armarium.core

import ch.cluf.armarium.data.model.CompartmentInput
import ch.cluf.armarium.data.model.CompartmentKind
import ch.cluf.armarium.data.model.ItemCondition
import ch.cluf.armarium.data.model.ItemInput
import ch.cluf.armarium.data.model.ItemStatus
import ch.cluf.armarium.data.model.WardrobeInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ValidationTest {

    @Test
    fun `trimmedOrNull trims and maps blank to null`() {
        assertEquals("Pull", Validation.trimmedOrNull("  Pull  "))
        assertNull(Validation.trimmedOrNull(""))
        assertNull(Validation.trimmedOrNull("   "))
        assertNull(Validation.trimmedOrNull(null))
    }

    @Test
    fun `requireName trims and rejects blank or oversized names`() {
        assertEquals("Pull gris", Validation.requireName("  Pull gris  "))
        assertThrows(ValidationException::class.java) { Validation.requireName("   ") }
        assertThrows(ValidationException::class.java) { Validation.requireName("x".repeat(201)) }
        assertEquals(200, Validation.requireName("x".repeat(200)).length)
    }

    @Test
    fun `optionalText trims, blanks to null and enforces max length`() {
        assertEquals("Zara", Validation.optionalText(" Zara ", "brand", 100))
        assertNull(Validation.optionalText("   ", "brand", 100))
        assertNull(Validation.optionalText(null, "brand", 100))
        assertThrows(ValidationException::class.java) {
            Validation.optionalText("x".repeat(101), "brand", 100)
        }
    }

    @Test
    fun `cleanWardrobe trims name and location with label limits`() {
        val clean = Validation.cleanWardrobe(WardrobeInput(name = "  Ma garde-robe ", location = "  Chambre "))
        assertEquals("Ma garde-robe", clean.name)
        assertEquals("Chambre", clean.location)
        assertNull(Validation.cleanWardrobe(WardrobeInput(name = "Dressing", location = "  ")).location)
        assertThrows(ValidationException::class.java) { Validation.cleanWardrobe(WardrobeInput(name = " ")) }
        assertThrows(ValidationException::class.java) {
            Validation.cleanWardrobe(WardrobeInput(name = "x".repeat(101)))
        }
        assertThrows(ValidationException::class.java) {
            Validation.cleanWardrobe(WardrobeInput(name = "Dressing", location = "x".repeat(101)))
        }
    }

    @Test
    fun `cleanCompartment keeps blank name as null for default labels`() {
        val blank = Validation.cleanCompartment(CompartmentInput(name = "  ", kind = CompartmentKind.DRAWER))
        assertNull(blank.name)
        assertEquals(CompartmentKind.DRAWER, blank.kind)
        val named = Validation.cleanCompartment(
            CompartmentInput(name = "  Tiroir à pulls ", kind = CompartmentKind.DRAWER),
        )
        assertEquals("Tiroir à pulls", named.name)
        assertNull(Validation.cleanCompartment(CompartmentInput(name = null)).name)
        assertEquals(CompartmentKind.SHELF, Validation.cleanCompartment(CompartmentInput()).kind)
        assertThrows(ValidationException::class.java) {
            Validation.cleanCompartment(CompartmentInput(name = "x".repeat(101)))
        }
    }

    @Test
    fun `cleanItem normalizes text fields and applies defaults`() {
        val clean = Validation.cleanItem(
            ItemInput(
                name = "  Pull gris ",
                category = Category.SWEATER,
                brand = "  Zara ",
                size = " M ",
                color = "  ",
                material = null,
                care = " Lavage 30 ",
                notes = "  Note  ",
                purchasePlace = " Genève ",
                saleChannel = " Vinted ",
            ),
            defaultCurrency = "CHF",
        )
        assertEquals("Pull gris", clean.name)
        assertEquals(Category.SWEATER, clean.category)
        assertEquals("Zara", clean.brand)
        assertEquals("M", clean.size)
        assertNull(clean.color)
        assertNull(clean.material)
        assertEquals("Lavage 30", clean.care)
        assertEquals("Note", clean.notes)
        assertEquals("Genève", clean.purchasePlace)
        assertEquals("Vinted", clean.saleChannel)
        assertEquals(1, clean.quantity)
        assertEquals(Seasons.ALL, clean.seasons)
        assertEquals(ItemCondition.GOOD, clean.condition)
        assertEquals(ItemStatus.OWNED, clean.status)
        assertNull(clean.compartmentId)
        assertNull(clean.purchaseDate)
        assertNull(clean.purchasePrice)
        assertNull(clean.purchaseCurrency)
        assertNull(clean.askingPrice)
        assertNull(clean.askingCurrency)
        assertNull(clean.saleDate)
        assertNull(clean.salePrice)
        assertNull(clean.saleCurrency)
    }

    @Test
    fun `cleanItem enforces every text length limit`() {
        val base = ItemInput(name = "Pull", category = Category.SWEATER)
        fun clean(input: ItemInput = base) = Validation.cleanItem(input, "CHF")
        assertThrows(ValidationException::class.java) { clean(base.copy(name = "   ")) }
        assertThrows(ValidationException::class.java) { clean(base.copy(name = "x".repeat(201))) }
        assertEquals(200, clean(base.copy(name = "x".repeat(200))).name.length)
        assertThrows(ValidationException::class.java) { clean(base.copy(brand = "x".repeat(101))) }
        assertEquals(100, clean(base.copy(brand = "x".repeat(100))).brand!!.length)
        assertThrows(ValidationException::class.java) { clean(base.copy(color = "x".repeat(101))) }
        assertThrows(ValidationException::class.java) { clean(base.copy(material = "x".repeat(101))) }
        assertThrows(ValidationException::class.java) { clean(base.copy(size = "x".repeat(51))) }
        assertEquals(50, clean(base.copy(size = "x".repeat(50))).size!!.length)
        assertThrows(ValidationException::class.java) { clean(base.copy(care = "x".repeat(2001))) }
        assertEquals(2000, clean(base.copy(care = "x".repeat(2000))).care!!.length)
        assertThrows(ValidationException::class.java) { clean(base.copy(notes = "x".repeat(10001))) }
        assertEquals(10000, clean(base.copy(notes = "x".repeat(10000))).notes!!.length)
        assertThrows(ValidationException::class.java) { clean(base.copy(purchasePlace = "x".repeat(101))) }
        assertThrows(ValidationException::class.java) { clean(base.copy(saleChannel = "x".repeat(101))) }
    }

    @Test
    fun `cleanItem checks quantity bounds`() {
        val base = ItemInput(name = "Chaussettes", category = Category.SOCKS)
        assertEquals(1, Validation.cleanItem(base, "CHF").quantity)
        assertEquals(999, Validation.cleanItem(base.copy(quantity = 999), "CHF").quantity)
        assertThrows(ValidationException::class.java) { Validation.cleanItem(base.copy(quantity = 0), "CHF") }
        assertThrows(ValidationException::class.java) { Validation.cleanItem(base.copy(quantity = 1000), "CHF") }
        assertThrows(ValidationException::class.java) { Validation.cleanItem(base.copy(quantity = -2), "CHF") }
    }

    @Test
    fun `cleanItem checks seasons bitmask bounds`() {
        val base = ItemInput(name = "Pull", category = Category.SWEATER)
        assertEquals(0, Validation.cleanItem(base.copy(seasons = 0), "CHF").seasons)
        assertEquals(Seasons.ALL, Validation.cleanItem(base.copy(seasons = 15), "CHF").seasons)
        assertThrows(ValidationException::class.java) { Validation.cleanItem(base.copy(seasons = 16), "CHF") }
        assertThrows(ValidationException::class.java) { Validation.cleanItem(base.copy(seasons = -1), "CHF") }
    }

    @Test
    fun `prices must be absent or finite non-negative numbers`() {
        val base = ItemInput(name = "Pull", category = Category.SWEATER)
        assertEquals(0.0, Validation.cleanItem(base.copy(purchasePrice = 0.0), "CHF").purchasePrice!!, 0.0)
        assertThrows(ValidationException::class.java) {
            Validation.cleanItem(base.copy(purchasePrice = -0.01), "CHF")
        }
        assertThrows(ValidationException::class.java) {
            Validation.cleanItem(base.copy(purchasePrice = Double.NaN), "CHF")
        }
        assertThrows(ValidationException::class.java) {
            Validation.cleanItem(base.copy(purchasePrice = Double.POSITIVE_INFINITY), "CHF")
        }
        assertThrows(ValidationException::class.java) {
            Validation.cleanItem(base.copy(askingPrice = -1.0), "CHF")
        }
        assertThrows(ValidationException::class.java) {
            Validation.cleanItem(base.copy(askingPrice = Double.NEGATIVE_INFINITY), "CHF")
        }
        assertThrows(ValidationException::class.java) {
            Validation.cleanItem(base.copy(salePrice = Double.NaN), "CHF")
        }
        assertThrows(ValidationException::class.java) {
            Validation.cleanItem(base.copy(salePrice = -5.0), "CHF")
        }
    }

    @Test
    fun `currency resolution uses explicit code then default preference`() {
        val base = ItemInput(name = "Pull", category = Category.SWEATER, purchasePrice = 40.0)
        assertEquals("EUR", Validation.cleanItem(base, "EUR").purchaseCurrency)
        assertEquals("EUR", Validation.cleanItem(base.copy(purchaseCurrency = "  "), "EUR").purchaseCurrency)
        assertEquals("CHF", Validation.cleanItem(base.copy(purchaseCurrency = "chf"), "EUR").purchaseCurrency)
        assertEquals("USD", Validation.cleanItem(base.copy(purchaseCurrency = "USD"), "EUR").purchaseCurrency)
        assertThrows(ValidationException::class.java) {
            Validation.cleanItem(base.copy(purchaseCurrency = "EURO"), "EUR")
        }
        // Without a price the stored currency is always null.
        val noPrice = Validation.cleanItem(
            ItemInput(
                name = "Pull",
                category = Category.SWEATER,
                purchaseCurrency = "EUR",
                askingCurrency = "USD",
                saleCurrency = "GBP",
            ),
            "CHF",
        )
        assertNull(noPrice.purchaseCurrency)
        assertNull(noPrice.askingCurrency)
        assertNull(noPrice.saleCurrency)
        // An invalid preferred default falls back to Currencies.DEFAULT.
        assertEquals("CHF", Validation.cleanItem(base, "not-a-code").purchaseCurrency)
    }

    @Test
    fun `cleanItem validates business dates and sold status needs no price`() {
        val base = ItemInput(name = "Pull", category = Category.SWEATER)
        assertNull(Validation.cleanItem(base.copy(purchaseDate = "  "), "CHF").purchaseDate)
        assertEquals(
            "2026-11-20",
            Validation.cleanItem(base.copy(purchaseDate = " 2026-11-20 "), "CHF").purchaseDate,
        )
        assertThrows(ValidationException::class.java) {
            Validation.cleanItem(base.copy(purchaseDate = "2027-02-30"), "CHF")
        }
        assertThrows(ValidationException::class.java) {
            Validation.cleanItem(base.copy(purchaseDate = "20.11.2026"), "CHF")
        }
        assertThrows(ValidationException::class.java) {
            Validation.cleanItem(base.copy(saleDate = "2026-13-01"), "CHF")
        }
        val sold = Validation.cleanItem(
            base.copy(status = ItemStatus.SOLD, saleDate = "2026-12-15", saleChannel = " Vinted ", salePrice = null),
            "CHF",
        )
        assertEquals(ItemStatus.SOLD, sold.status)
        assertEquals("2026-12-15", sold.saleDate)
        assertEquals("Vinted", sold.saleChannel)
        assertNull(sold.salePrice)
        assertNull(sold.saleCurrency)
    }

    @Test
    fun `checkWornOn accepts past and today but rejects future and invalid dates`() {
        val today = "2027-01-01"
        assertEquals("2026-12-31", Validation.checkWornOn("2026-12-31", today))
        assertEquals("2027-01-01", Validation.checkWornOn("2027-01-01", today))
        assertThrows(ValidationException::class.java) { Validation.checkWornOn("2027-01-02", today) }
        assertThrows(ValidationException::class.java) { Validation.checkWornOn("2027-02-30", today) }
        assertThrows(ValidationException::class.java) { Validation.checkWornOn("", today) }
        assertThrows(ValidationException::class.java) { Validation.checkWornOn("01.01.2027", today) }
    }

    @Test
    fun `direct helpers mirror the repository rules`() {
        assertNull(Validation.checkDate("  ", "purchaseDate"))
        assertEquals("2027-01-01", Validation.checkDate(" 2027-01-01 ", "purchaseDate"))
        assertThrows(ValidationException::class.java) { Validation.checkDate("2027-02-30", "purchaseDate") }
        Validation.checkPrice(null, "price")
        Validation.checkPrice(0.0, "price")
        Validation.checkPrice(12.5, "price")
        assertThrows(ValidationException::class.java) { Validation.checkPrice(-0.1, "price") }
        assertThrows(ValidationException::class.java) { Validation.checkPrice(Double.NaN, "price") }
        Validation.checkQuantity(1)
        Validation.checkQuantity(999)
        assertThrows(ValidationException::class.java) { Validation.checkQuantity(0) }
        Validation.checkSeasons(0)
        Validation.checkSeasons(15)
        assertThrows(ValidationException::class.java) { Validation.checkSeasons(16) }
    }
}
