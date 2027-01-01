package ch.cluf.armarium.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class DatesTest {

    @Test
    fun `formatTimestamp emits UTC ISO-8601 with offset seconds precision`() {
        val instant = Instant.parse("2027-01-01T15:00:00.789Z")
        assertEquals("2027-01-01T15:00:00+00:00", Dates.formatTimestamp(instant))
    }

    @Test
    fun `nowTimestamp always uses plus zero offset not Z`() {
        val now = Dates.nowTimestamp()
        assertTrue(now.endsWith("+00:00"))
        assertFalse(now.endsWith("Z"))
        assertTrue(Dates.isTimestamp(now))
        assertEquals(25, now.length)
    }

    @Test
    fun `today uses provided zone and clock`() {
        val instant = Instant.parse("2026-12-31T23:30:00Z")
        assertEquals("2026-12-31", Dates.today(ZoneOffset.UTC, instant))
        assertEquals("2027-01-01", Dates.today(ZoneId.of("Europe/Zurich"), instant))
    }

    @Test
    fun `isValidDate validates strict YYYY-MM-DD real dates`() {
        assertTrue(Dates.isValidDate("2027-01-01"))
        assertTrue(Dates.isValidDate("2024-02-29"))
        assertFalse(Dates.isValidDate("2027-02-30"))
        assertFalse(Dates.isValidDate("2025-02-29"))
        assertFalse(Dates.isValidDate("2027-2-3"))
        assertFalse(Dates.isValidDate("31.12.2026"))
        assertFalse(Dates.isValidDate(""))
        assertFalse(Dates.isValidDate(" 2027-01-01 "))
    }

    @Test
    fun `requireDateOrNull maps blank to null and validates other values`() {
        assertNull(Dates.requireDateOrNull(null))
        assertNull(Dates.requireDateOrNull(""))
        assertNull(Dates.requireDateOrNull("   "))
        assertEquals("2027-01-01", Dates.requireDateOrNull(" 2027-01-01 "))
        assertThrows(ValidationException::class.java) { Dates.requireDateOrNull("2027-02-30") }
        assertThrows(ValidationException::class.java) { Dates.requireDateOrNull("01.01.2027") }
    }

    @Test
    fun `minusMonths computes the cutoff twelve months earlier`() {
        val today = LocalDate.of(2027, 1, 1)
        assertEquals(LocalDate.of(2026, 1, 1), Dates.minusMonths(today, 12))
        assertEquals(LocalDate.of(2026, 2, 28), Dates.minusMonths(LocalDate.of(2027, 2, 28), 12))
        assertEquals("2026-01-01", Dates.minusMonths(today, 12).toString())
    }

    @Test
    fun `parseTimestamp handles Z and explicit offsets`() {
        val a = Dates.parseTimestamp("2027-01-01T15:00:00+00:00")
        val b = Dates.parseTimestamp("2027-01-01T16:00:00+01:00")
        val c = Dates.parseTimestamp("2027-01-01T15:00:00Z")
        assertNotNull(a)
        assertEquals(a, b)
        assertEquals(a, c)
        assertNull(Dates.parseTimestamp("2027-01-01"))
        assertTrue(Dates.isTimestamp("2027-01-01T15:00:00+00:00"))
        assertFalse(Dates.isTimestamp("2027-01-01"))
    }

    @Test
    fun `isNotFutureDate compares against today inclusively`() {
        assertTrue(Dates.isNotFutureDate("2026-12-31", "2027-01-01"))
        assertTrue(Dates.isNotFutureDate("2027-01-01", "2027-01-01"))
        assertFalse(Dates.isNotFutureDate("2027-01-02", "2027-01-01"))
        assertTrue(Dates.isNotFutureDate("2020-01-01"))
    }
}
