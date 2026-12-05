package ch.rolfwalker.poschte

import ch.rolfwalker.poschte.core.Aisle
import ch.rolfwalker.poschte.core.Api
import ch.rolfwalker.poschte.core.Cache
import ch.rolfwalker.poschte.core.Catalog
import ch.rolfwalker.poschte.core.Format
import ch.rolfwalker.poschte.core.Frequent
import ch.rolfwalker.poschte.core.History
import ch.rolfwalker.poschte.core.Plan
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
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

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

    @Test fun notFoundStaysOnTheListUntilBought() {
        val server = Snapshot(lists = listOf(ShopList("l", "Einkauf", "g")), items = listOf(Item("i", "l", "Milch")))
        val missing = Cache(server, listOf(Op.Missing("i", true, "anna", "2026-12-05T10:00:00Z")))
        assertEquals("anna", missing.view.open("l").single().missingBy)
        // Editing keeps the mark, buying removes it.
        val edited = missing.copy(pending = missing.pending + Op.Put(Item("i", "l", "Milch", quantity = "2 l")))
        assertEquals("anna", edited.view.items.single().missingBy)
        val bought = edited.copy(pending = edited.pending + Op.Bought("i", true, "ben", "2026-12-05T10:05:00Z"))
        assertNull(bought.view.items.single().missingAt)
        assertEquals(bought, Api.json.decodeFromString<Cache>(Api.json.encodeToString(bought)))
    }

    @Test fun announcementsEndAnHourAfterTheirTime() {
        val data = Snapshot(plans = listOf(Plan("anna", "l", "2026-12-05T16:30:00Z")))
        assertEquals(1, data.plans("l", Instant.parse("2026-12-05T17:29:00Z")).size)
        assertEquals(0, data.plans("l", Instant.parse("2026-12-05T17:31:00Z")).size)
    }

    @Test fun aPassedTimeMeansTomorrow() {
        val now = ZonedDateTime.of(2026, 12, 5, 18, 0, 0, 0, ZoneId.systemDefault()).toInstant()
        assertEquals("19:15", Format.planned(Format.next(19, 15, now).toString(), now))
        assertEquals("morgen 08:00", Format.planned(Format.next(8, 0, now).toString(), now))
    }

    @Test fun historyGroupsByDayAndFindsUmlauts() {
        val items = listOf(
            Item("1", "l", "Rüebli", boughtAt = "2026-12-01T12:00:00Z"),
            Item("2", "l", "Milch", boughtAt = "2026-12-03T12:00:00Z"),
            Item("3", "l", "Brot"),
        )
        assertEquals(listOf("03.12.2026", "01.12.2026"), History.days(items, "").map { it.first })
        assertEquals("Rüebli", History.days(items, "ruebli").single().second.single().name)
    }
}
