package ch.cluf.armarium.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoriesTest {

    @Test
    fun `category wires match the fixed taxonomy in order`() {
        assertEquals(
            listOf(
                "tshirt", "shirt", "sweater", "hoodie", "pants", "jeans", "shorts", "skirt",
                "dress", "jacket", "coat", "suit", "underwear", "socks", "pajamas", "sport",
                "swimsuit", "shoes", "boots", "sneakers", "sandals", "bag", "belt", "scarf",
                "hat", "gloves", "jewelry", "watch", "glasses", "other",
            ),
            Category.entries.map { it.wire },
        )
        assertEquals(30, Category.entries.size)
        assertEquals(Category.entries.size, Category.entries.map { it.wire }.toSet().size)
    }

    @Test
    fun `families and size kinds are mapped per category`() {
        assertEquals(CategoryFamily.TOPS, Category.T_SHIRT.family)
        assertEquals(SizeKind.LETTER, Category.T_SHIRT.sizeKind)
        assertEquals(CategoryFamily.BOTTOMS, Category.PANTS.family)
        assertEquals(SizeKind.WAIST_LENGTH, Category.PANTS.sizeKind)
        assertEquals(CategoryFamily.BOTTOMS, Category.SKIRT.family)
        assertEquals(SizeKind.LETTER, Category.SKIRT.sizeKind)
        assertEquals(CategoryFamily.DRESSES, Category.DRESS.family)
        assertEquals(CategoryFamily.OUTERWEAR, Category.COAT.family)
        assertEquals(CategoryFamily.UNDERWEAR_SOCKS, Category.SOCKS.family)
        assertEquals(SizeKind.ONE_SIZE, Category.SOCKS.sizeKind)
        assertEquals(CategoryFamily.SLEEP, Category.PAJAMAS.family)
        assertEquals(CategoryFamily.SPORT, Category.SWIMSUIT.family)
        assertEquals(CategoryFamily.SHOES, Category.BOOTS.family)
        assertEquals(SizeKind.SHOE_EU, Category.BOOTS.sizeKind)
        assertEquals(CategoryFamily.ACCESSORIES, Category.BAG.family)
        assertEquals(SizeKind.ONE_SIZE, Category.BAG.sizeKind)
        assertEquals(SizeKind.WAIST_LENGTH, Category.BELT.sizeKind)
        assertEquals(CategoryFamily.OTHER, Category.OTHER.family)
        assertEquals(SizeKind.ONE_SIZE, Category.OTHER.sizeKind)
    }

    @Test
    fun `every family is represented by at least one category`() {
        val families = CategoryFamily.entries.toSet()
        assertEquals(families, Category.entries.map { it.family }.toSet())
    }

    @Test
    fun `fromWire matches exact wire values and requireWire rejects unknown ones`() {
        assertEquals(Category.SWEATER, Category.fromWire("sweater"))
        assertEquals(Category.OTHER, Category.fromWire("other"))
        assertNull(Category.fromWire("Sweater"))
        assertNull(Category.fromWire("pull"))
        assertNull(Category.fromWire(null))
        assertEquals(Category.JEANS, Category.requireWire("jeans"))
        val error = assertThrows(ValidationException::class.java) { Category.requireWire("unknown") }
        assertTrue(error.message!!.contains("unknown"))
    }

    @Test
    fun `all list mirrors entries`() {
        assertEquals(Category.entries.toList(), Category.ALL)
    }

    @Test
    fun `every category has a non-blank wire and family`() {
        for (category in Category.entries) {
            assertTrue(category.wire.isNotBlank())
            assertNotNull(category.family)
            assertNotNull(category.sizeKind)
            assertFalse(category.wire.contains(' '))
        }
    }
}
