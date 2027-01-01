package ch.cluf.armarium.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeasonsTest {

    @Test
    fun `bit constants follow the spring summer autumn winter order`() {
        assertEquals(1, Seasons.SPRING)
        assertEquals(2, Seasons.SUMMER)
        assertEquals(4, Seasons.AUTUMN)
        assertEquals(8, Seasons.WINTER)
        assertEquals(15, Seasons.ALL)
        assertEquals(listOf(1, 2, 4, 8), Seasons.BITS)
    }

    @Test
    fun `mask combines the selected seasons`() {
        assertEquals(0, Seasons.mask(false, false, false, false))
        assertEquals(1, Seasons.mask(true, false, false, false))
        assertEquals(6, Seasons.mask(false, true, true, false))
        assertEquals(15, Seasons.mask(true, true, true, true))
        assertEquals(9, Seasons.mask(true, false, false, true))
    }

    @Test
    fun `isValid limits masks to zero through fifteen`() {
        assertTrue(Seasons.isValid(0))
        assertTrue(Seasons.isValid(15))
        assertTrue(Seasons.isValid(Seasons.mask(true, false, true, false)))
        assertFalse(Seasons.isValid(-1))
        assertFalse(Seasons.isValid(16))
        assertFalse(Seasons.isValid(31))
    }

    @Test
    fun `includes tests bits and ALL includes every season`() {
        assertTrue(Seasons.includes(Seasons.ALL, Seasons.SPRING))
        assertTrue(Seasons.includes(Seasons.ALL, Seasons.WINTER))
        val springOnly = Seasons.mask(true, false, false, false)
        assertTrue(Seasons.includes(springOnly, Seasons.SPRING))
        assertFalse(Seasons.includes(springOnly, Seasons.SUMMER))
        assertFalse(Seasons.includes(0, Seasons.SPRING))
    }

    @Test
    fun `isAll only matches the full mask`() {
        assertTrue(Seasons.isAll(15))
        assertFalse(Seasons.isAll(14))
        assertFalse(Seasons.isAll(0))
    }
}
