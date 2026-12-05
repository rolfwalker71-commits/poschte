package ch.rolfwalker.poschte

import ch.rolfwalker.poschte.core.Aisle
import ch.rolfwalker.poschte.core.Api
import ch.rolfwalker.poschte.core.Cache
import ch.rolfwalker.poschte.core.Catalog
import ch.rolfwalker.poschte.core.Frequent
import ch.rolfwalker.poschte.core.Item
import ch.rolfwalker.poschte.core.JoinLink
import ch.rolfwalker.poschte.core.Op
import ch.rolfwalker.poschte.core.Person
import ch.rolfwalker.poschte.core.ShopList
import ch.rolfwalker.poschte.core.Snapshot
import ch.rolfwalker.poschte.core.parseRelease
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LogicTest {
    private val code = "AbCdEf012345-_xyz"

    @Test fun readsInvitations() {
        assertEquals("https://poschte.example.ch", JoinLink.parse("https://poschte.example.ch/join#$code", false)?.server)
        assertEquals(code, JoinLink.parse(" poschte://join?server=https://poschte.example.ch#$code ", false)?.code)
        assertEquals("http://10.0.2.2:5299", JoinLink.parse("http://10.0.2.2:5299/join#$code", true)?.server)
    }

    @Test fun refusesDoubtfulInvitations() {
        assertNull(JoinLink.parse("http://poschte.example.ch/join#$code", false))
        assertNull(JoinLink.parse("https://poschte.example.ch@evil.example/join#$code", false))
        assertNull(JoinLink.parse("https://poschte.example.ch/anders#$code", false))
        assertNull(JoinLink.parse("https://poschte.example.ch/join", false))
        assertNull(JoinLink.parse("irgendwas", false))
    }

    @Test fun waitingChangesLieOnTopOfTheServerState() {
        val server = Snapshot(lists = listOf(ShopList("l", "Einkauf", "g")))
        val item = Item("i", "l", "Milch", addedAt = "2026-12-05T10:00:00Z")
        val cache = Cache(server, listOf(Op.Put(item), Op.Bought("i", true, "anna", "2026-12-05T10:05:00Z")))
        assertTrue(cache.view.open("l").isEmpty())
        assertEquals("anna", cache.view.bought("l").single().boughtBy)
        // Survives being stored.
        assertEquals(cache, Api.json.decodeFromString<Cache>(Api.json.encodeToString(cache)))
        // A change for a list that is gone is dropped from view.
        assertTrue(Cache(Snapshot(), listOf(Op.Put(item))).view.items.isEmpty())
    }

    @Test fun findsSwissWords() {
        assertEquals("Rüebli", Catalog.search("ruebli").first().name)
        assertEquals("Härdöpfel", Catalog.search("härd").first().name)
        assertTrue(Catalog.entries.size >= 250)
        assertEquals(Catalog.entries.size, Catalog.entries.map { it.category to it.name }.toSet().size)
    }

    @Test fun everyCatalogItemHasAPicture() {
        val missing = Catalog.entries.filter { !File("src/main/assets/artikel/${it.image}.webp").exists() }
        assertEquals(emptyList<String>(), missing.map { it.name })
    }

    @Test fun everyAvatarHasAPicture() {
        assertEquals(20, Person.avatars.size)
        assertTrue(Person.avatars.all { File("src/main/assets/avatare/$it.webp").exists() })
    }

    @Test fun findsTheApkOfARelease() {
        val json = """{"assets":[{"name":"icon.png","browser_download_url":"https://github.com/x/icon.png"},
            {"name":"poschte-0.2.0-2026120601.apk","browser_download_url":"https://github.com/x/a.apk","size":5}]}"""
        assertEquals(2026120601L, parseRelease(json)?.code)
        assertNull(parseRelease("""{"assets":[]}"""))
    }

    @Test fun oftenNeededCountsPurchasesAndFillsUp() {
        fun item(id: String, name: String, boughtAt: String?) =
            Item(id = id, listId = "l", name = name, boughtAt = boughtAt)
        val data = Snapshot(
            items = listOf(
                item("1", "Hefe", "2026-12-01T10:00:00Z"),
                item("2", "Zwetschgen", "2026-12-01T10:00:00Z"),
                item("3", "zwetschgen", "2026-12-02T10:00:00Z"),
                item("4", "Milch", null),
            ),
        )
        val often = Frequent.of(data, "l", 4)
        assertEquals(listOf("zwetschgen", "Hefe", "Milch", "Brot"), often.map { it.entry.name })
        assertEquals(listOf(false, false, true, false), often.map { it.onList })
    }

    @Test fun everyBasicIsInTheCatalog() {
        assertEquals(emptyList<String>(), Frequent.basics.filter { Catalog.exact(it) == null })
    }

    @Test fun everyCategoryHasItsColourAndPicture() {
        assertEquals(Catalog.categories.dropLast(1), Aisle.all.map { it.category })
        assertEquals(emptyList<String>(), Aisle.all.map { it.image }.filterNot { File("src/main/assets/artikel/$it.webp").exists() })
    }
}
