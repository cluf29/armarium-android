package ch.cluf.armarium.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrenciesTest {

    @Test
    fun `suggested codes include the four default choices and default is CHF`() {
        assertEquals(listOf("CHF", "EUR", "USD", "GBP"), Currencies.SUGGESTED)
        assertEquals("CHF", Currencies.DEFAULT)
    }

    @Test
    fun `normalize trims and uppercases, blank becomes null`() {
        assertEquals("CHF", Currencies.normalize(" chf "))
        assertEquals("EUR", Currencies.normalize("eur"))
        assertNull(Currencies.normalize("   "))
        assertNull(Currencies.normalize(null))
    }

    @Test
    fun `valid codes are three uppercase letters after normalization`() {
        assertTrue(Currencies.isValid("CHF"))
        assertTrue(Currencies.isValid(" eur "))
        assertFalse(Currencies.isValid("EURO"))
        assertFalse(Currencies.isValid("EU"))
        assertFalse(Currencies.isValid("E1R"))
        assertFalse(Currencies.isValid("   "))
        assertFalse(Currencies.isValid(null))
    }

    @Test
    fun `requireValid normalizes or rejects`() {
        assertEquals("GBP", Currencies.requireValid(" gbp "))
        val invalid = assertThrows(ValidationException::class.java) { Currencies.requireValid("pounds") }
        assertTrue(invalid.message!!.contains("currency"))
        assertThrows(ValidationException::class.java) { Currencies.requireValid(null) }
    }

    @Test
    fun `resolveOrDefault defaults blank to CHF and rejects invalid explicit code`() {
        assertEquals("CHF", Currencies.resolveOrDefault(null))
        assertEquals("CHF", Currencies.resolveOrDefault(" "))
        assertEquals("EUR", Currencies.resolveOrDefault("eur"))
        assertThrows(ValidationException::class.java) { Currencies.resolveOrDefault("EURO") }
    }

    @Test
    fun `sanitize tolerates missing or invalid values`() {
        assertEquals("CHF", Currencies.sanitize(null))
        assertEquals("CHF", Currencies.sanitize(""))
        assertEquals("CHF", Currencies.sanitize("EURO"))
        assertEquals("CHF", Currencies.sanitize(" chf "))
        assertEquals("USD", Currencies.sanitize("USD"))
    }
}
