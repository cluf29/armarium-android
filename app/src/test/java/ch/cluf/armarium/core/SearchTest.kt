package ch.cluf.armarium.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {

    @Test
    fun `normalize lowercases strips accents and collapses spaces`() {
        assertEquals("pull gris ete", Search.normalize("  Pull   GRIS   Été "))
        assertEquals("etagere 1", Search.normalize("Étagère 1"))
        assertEquals("garde-robe", Search.normalize("Garde-Robe"))
    }

    @Test
    fun `tokenize splits on whitespace and normalizes each token`() {
        assertEquals(listOf("pull", "gris", "ete"), Search.tokenize("  Pull  GRIS   Été "))
        assertEquals(emptyList<String>(), Search.tokenize("   "))
        assertEquals(emptyList<String>(), Search.tokenize(""))
    }

    @Test
    fun `matchesAll requires every token across all fields`() {
        val haystack = listOf("Pull gris", "Zara", "Coton", null)
        assertTrue(Search.matchesAll(haystack, Search.tokenize("gris zara")))
        assertTrue(Search.matchesAll(haystack, Search.tokenize("coton")))
        assertFalse(Search.matchesAll(haystack, Search.tokenize("pull laine")))
        assertTrue(Search.matchesAll(haystack, emptyList()))
    }

    @Test
    fun `matchesAll tolerates accents, case and null fields`() {
        val haystack = listOf("Étagère 1", null, "Ma garde-robe")
        assertTrue(Search.matchesAll(haystack, Search.tokenize("etagere")))
        assertTrue(Search.matchesAll(haystack, Search.tokenize("GARDE")))
        assertFalse(Search.matchesAll(haystack, Search.tokenize("tiroir")))
    }

    @Test
    fun `matchesAll single string overload works`() {
        assertTrue(Search.matchesAll("Pull en laine", Search.tokenize("laine pull")))
        assertFalse(Search.matchesAll("Pull en laine", Search.tokenize("coton")))
        assertTrue(Search.matchesAll(null, emptyList()))
    }

    @Test
    fun `matchesText tokenizes the query`() {
        val haystack = listOf("Chemise blanche", "Vinted")
        assertTrue(Search.matchesText(haystack, "blanche vinted"))
        assertTrue(Search.matchesText(haystack, "   "))
        assertFalse(Search.matchesText(haystack, "chemise noire"))
    }
}
