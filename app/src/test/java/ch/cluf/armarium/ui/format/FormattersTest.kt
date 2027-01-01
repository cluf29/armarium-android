package ch.cluf.armarium.ui.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class FormattersTest {

    @Test
    fun `formatPrice uses two decimals and the currency code`() {
        assertEquals("25.00 CHF", Formatters.formatPrice(25.0, "CHF"))
        assertEquals("12.50 EUR", Formatters.formatPrice(12.5, "EUR"))
        assertEquals("0.00 USD", Formatters.formatPrice(0.0, "USD"))
        assertEquals("25.00", Formatters.formatPrice(25.0, null))
        assertEquals("25.00", Formatters.formatPrice(25.0, "  "))
        assertNull(Formatters.formatPrice(null, "CHF"))
    }

    @Test
    fun `formatPriceGrouped inserts space thousands separators`() {
        assertEquals("1 234.00 CHF", Formatters.formatPriceGrouped(1234.0, "CHF"))
        assertEquals("25.00 CHF", Formatters.formatPriceGrouped(25.0, "CHF"))
        assertEquals("1 234 567.50 EUR", Formatters.formatPriceGrouped(1234567.5, "EUR"))
        assertEquals("0.00 USD", Formatters.formatPriceGrouped(0.0, "USD"))
        assertEquals("1 234.00", Formatters.formatPriceGrouped(1234.0, null))
        assertNull(Formatters.formatPriceGrouped(null, "CHF"))
    }

    @Test
    fun `formatSharePrice omits decimals for whole amounts`() {
        assertEquals("25 CHF", Formatters.formatSharePrice(25.0, "CHF"))
        assertEquals("25.50 CHF", Formatters.formatSharePrice(25.5, "CHF"))
        assertEquals("19.99 EUR", Formatters.formatSharePrice(19.99, "EUR"))
        assertEquals("25", Formatters.formatSharePrice(25.0, null))
        assertEquals("25", Formatters.formatSharePrice(25.0, " "))
    }

    @Test
    fun `formatPriceInput trims trailing zeros`() {
        assertEquals("", Formatters.formatPriceInput(null))
        assertEquals("25", Formatters.formatPriceInput(25.0))
        assertEquals("25.5", Formatters.formatPriceInput(25.5))
        assertEquals("25.75", Formatters.formatPriceInput(25.75))
    }

    @Test
    fun `parseDecimal accepts dot and comma and rejects garbage`() {
        assertEquals(12.5, Formatters.parseDecimal("12.5")!!, 0.0)
        assertEquals(12.5, Formatters.parseDecimal(" 12,5 ")!!, 0.0)
        assertEquals(0.0, Formatters.parseDecimal("0")!!, 0.0)
        assertNull(Formatters.parseDecimal(""))
        assertNull(Formatters.parseDecimal("   "))
        assertNull(Formatters.parseDecimal("abc"))
        assertNull(Formatters.parseDecimal("1e999"))
    }

    @Test
    fun `parseDate parses strict business dates`() {
        assertEquals(LocalDate.of(2027, 1, 15), Formatters.parseDate("2027-01-15"))
        assertNull(Formatters.parseDate("2027-02-30"))
        assertNull(Formatters.parseDate("15.01.2027"))
        assertNull(Formatters.parseDate(""))
        assertNull(Formatters.parseDate(null))
    }

    @Test
    fun `formatDate returns localized medium dates and falls back gracefully`() {
        val date = LocalDate.of(2027, 1, 15)
        assertEquals(Formatters.formatLocalDate(date), Formatters.formatDate("2027-01-15"))
        assertEquals(Formatters.NO_VALUE, Formatters.formatDate(null))
        assertEquals(Formatters.NO_VALUE, Formatters.formatDate("  "))
        assertEquals("not-a-date", Formatters.formatDate("not-a-date"))
        assertEquals(
            "timestamps should fall back to the local date",
            Formatters.formatLocalDate(LocalDate.of(2027, 2, 3)),
            Formatters.formatDate("2027-02-03T10:00:00+00:00", zone = ZoneId.of("UTC")),
        )
    }
}
