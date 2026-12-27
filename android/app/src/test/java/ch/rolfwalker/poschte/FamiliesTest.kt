package ch.rolfwalker.poschte

import ch.rolfwalker.poschte.core.Catalog
import ch.rolfwalker.poschte.core.Family
import ch.rolfwalker.poschte.core.Item
import ch.rolfwalker.poschte.core.Progress
import ch.rolfwalker.poschte.core.ViewMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FamiliesTest {
    private fun item(category: String, price: Int = 0) = Item(id = category + price, listId = "l", name = "x", category = category, price = price)

    @Test fun everyCatalogCategoryHasAFamilyExceptOther() {
        Catalog.categories.filter { it != "Andere" }.forEach { assertEquals(it, true, Family.of(it) != null) }
        assertNull(Family.of("Andere"))
        assertNull(Family.of(""))
    }

    @Test fun mapsCategoriesToTheAgreedFamilies() {
        assertEquals(Family.GREEN, Family.of("Werkzeug und Garten"))
        assertEquals(Family.BLUE, Family.of("Tiefkühlprodukte"))
        assertEquals(Family.YELLOW, Family.of("Süsses und Snacks"))
        assertEquals(Family.PINK, Family.of("Baby und Tier"))
        assertEquals(Family.VIOLET, Family.of("Elektronik und Technik"))
        assertEquals(Family.TEAL, Family.of("Geschirr und Küche"))
        assertEquals(0xFFDDEFD0, Family.GREEN.bg)
        assertEquals(0xFF2C4A22, Family.GREEN.darkBg)
    }

    @Test fun estimateOnlyWithAPrice() {
        assertNull(Progress.estimate(listOf(item("Vorrat"), item("Hygiene"))))
        assertEquals("CHF 6.30", Progress.estimate(listOf(item("Vorrat", 240), item("Hygiene", 390), item("Vorrat"))))
        assertEquals("CHF 1\u2019234.50", Progress.estimate(listOf(item("Vorrat", 123450))))
    }

    @Test fun segmentsCountDoneShare() {
        val segments = Progress.segments(
            open = listOf(item("Vorrat", 1), item("Brot und Backwaren"), item("Getränke")),
            bought = listOf(item("Vorrat", 2), item("Andere")),
        )
        val yellow = segments.first { it.family == Family.YELLOW }
        assertEquals(3, yellow.total)
        assertEquals(1, yellow.done)
        assertEquals(5, segments.sumOf { it.total })
        assertEquals(1, segments.first { it.family == null }.done)
    }

    @Test fun viewModeKeepsTheOldChoice() {
        assertEquals(ViewMode.TILES, ViewMode.resolve(null, null))
        assertEquals(ViewMode.TILES, ViewMode.resolve(null, true))
        assertEquals(ViewMode.NOTE, ViewMode.resolve(null, false))
        assertEquals(ViewMode.LIST, ViewMode.resolve("liste", false))
        assertEquals(ViewMode.TILES, ViewMode.resolve("unbekannt", null))
    }
}
